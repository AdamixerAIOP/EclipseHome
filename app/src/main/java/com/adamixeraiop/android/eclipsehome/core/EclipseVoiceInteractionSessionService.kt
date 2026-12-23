package com.adamixeraiop.android.eclipsehome.core

import android.app.assist.AssistContent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log
import com.adamixeraiop.android.eclipsehome.AssistActivity
import java.lang.ref.WeakReference

class EclipseVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return EclipseVoiceInteractionSession(this)
    }
}

/**
 * Handles system Home button long-press / corner-swipe assist invocations on Android 10+
 * and launches the translucent [AssistActivity] floating overlay cleanly over any foreground app.
 */
class EclipseVoiceInteractionSession(
    private val serviceContext: Context
) : VoiceInteractionSession(serviceContext) {

    private var lastLaunchElapsedMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        // Prevent VoiceInteractionSession from attaching an empty window that blocks AssistActivity input.
        setUiEnabled(false)
        activeSessionRef = WeakReference(this)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        setUiEnabled(false)
        activeSessionRef = WeakReference(this)
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLaunchElapsedMs > 350L) {
            lastLaunchElapsedMs = now
            EclipseAssistContextHolder.clear()
            launchAssistOverlay()
        }
    }

    override fun onHide() {
        super.onHide()
        lastLaunchElapsedMs = 0L
        runCatching { finish() }
    }

    override fun onDestroy() {
        if (activeSessionRef?.get() === this) {
            activeSessionRef = null
        }
        lastLaunchElapsedMs = 0L
        super.onDestroy()
    }

    override fun onHandleAssist(state: AssistState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            super.onHandleAssist(state)
            val fallback = state.assistContent?.structuredData.orEmpty()
            val summary = EclipseAssistContextHolder.extractAssistSummary(
                structure = state.assistStructure,
                fallbackDescription = fallback
            )
            EclipseAssistContextHolder.updateFromAssistText(summary)
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onHandleAssist(
        data: Bundle?,
        structure: AssistStructure?,
        content: AssistContent?
    ) {
        super.onHandleAssist(data, structure, content)
        val summary = EclipseAssistContextHolder.extractAssistSummary(
            structure = structure,
            fallbackDescription = content?.structuredData.orEmpty()
        )
        EclipseAssistContextHolder.updateFromAssistText(summary)
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        super.onHandleScreenshot(screenshot)
        EclipseAssistContextHolder.updateScreenshot(screenshot)
    }

    private fun launchAssistOverlay() {
        val intent = Intent(serviceContext, AssistActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            putExtra(AssistActivity.EXTRA_LAUNCHED_FROM_VOICE_SESSION, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        val startedViaSession = runCatching {
            startAssistantActivity(intent)
        }.onFailure { err ->
            Log.w(TAG, "startAssistantActivity failed; falling back to startActivity", err)
        }.isSuccess

        if (!startedViaSession) {
            runCatching {
                serviceContext.startActivity(intent)
            }.onFailure { err ->
                Log.e(TAG, "Failed to launch AssistActivity fallback", err)
            }
        }
    }

    companion object {
        private const val TAG = "EclipseVoiceSession"

        @Volatile
        private var activeSessionRef: WeakReference<EclipseVoiceInteractionSession>? = null

        fun dismissActiveSession() {
            val session = activeSessionRef?.get() ?: return
            session.lastLaunchElapsedMs = 0L
            runCatching { session.hide() }
            runCatching { session.finish() }
        }
    }
}
