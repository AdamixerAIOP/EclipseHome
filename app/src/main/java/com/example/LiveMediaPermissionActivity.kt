package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.core.EclipseLiveCoordinator
import com.example.core.EclipseLiveScreenService
import com.example.core.LiveOverlayMode
import com.example.core.configureAppCheck

/**
 * Transparent trampoline Activity used by the cross-app AI Live overlay when
 * runtime Camera, Microphone, or MediaProjection Screen Share consent is needed.
 */
class LiveMediaPermissionActivity : ComponentActivity() {

    private var requestedAction: String = ACTION_REQUEST_SCREEN_SHARE

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        EclipseLiveCoordinator.setCameraEnabled(granted)
        if (!granted) {
            EclipseLiveCoordinator.setStatusBanner("Camera permission is required for live video.")
        }
        finishWithoutAnim()
    }

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            EclipseLiveCoordinator.setMicListening(true)
        } else {
            EclipseLiveCoordinator.setStatusBanner("Microphone permission is required for voice.")
        }
        finishWithoutAnim()
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            EclipseLiveScreenService.start(this, res.resultCode, res.data!!)
            EclipseLiveCoordinator.setStatusBanner("Live screen sharing active.")
            val showMode = intent?.getStringExtra(EXTRA_POST_SHARE_MODE)
            if (showMode == LiveOverlayMode.REDUCED_ORB.name && EclipseLiveCoordinator.canDrawOverlays(this)) {
                EclipseLiveCoordinator.collapseToReducedOrb(this)
            } else {
                EclipseLiveCoordinator.showFullOverlay(this)
            }
        } else {
            EclipseLiveCoordinator.setStatusBanner("Screen sharing canceled.")
        }
        finishWithoutAnim()
    }

    private val notifThenProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        launchScreenCapturePrompt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        requestedAction = intent?.getStringExtra(EXTRA_ACTION) ?: ACTION_REQUEST_SCREEN_SHARE

        when (requestedAction) {
            ACTION_REQUEST_CAMERA -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    EclipseLiveCoordinator.setCameraEnabled(true)
                    finishWithoutAnim()
                } else {
                    cameraLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            ACTION_REQUEST_MIC -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    EclipseLiveCoordinator.setMicListening(true)
                    finishWithoutAnim()
                } else {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            ACTION_REQUEST_SCREEN_SHARE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifThenProjectionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchScreenCapturePrompt()
                }
            }

            else -> finishWithoutAnim()
        }
    }

    private fun launchScreenCapturePrompt() {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    private fun finishWithoutAnim() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_ACTION = "extra_live_perm_action"
        const val EXTRA_POST_SHARE_MODE = "extra_post_share_mode"
        const val ACTION_REQUEST_CAMERA = "camera"
        const val ACTION_REQUEST_MIC = "mic"
        const val ACTION_REQUEST_SCREEN_SHARE = "screen_share"

        fun launch(
            context: Context,
            action: String,
            postShareMode: LiveOverlayMode? = null
        ) {
            val intent = Intent(context, LiveMediaPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_ACTION, action)
                if (postShareMode != null) {
                    putExtra(EXTRA_POST_SHARE_MODE, postShareMode.name)
                }
            }
            context.startActivity(intent)
        }
    }
}
