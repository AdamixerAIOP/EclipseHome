package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.adamixeraiop.android.eclipsehome.LiveMediaPermissionActivity
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveBottomDock
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveCaptionsPill
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveFloatingCameraPreview
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLivePlusMenuPopover
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveReducedOrb
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveTopRightCluster
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveTypePromptBar
import com.adamixeraiop.android.eclipsehome.ui.components.captureLiveCameraFrame
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Multi-window pass-through WindowManager overlay service for Eclipse AI Live.
 *
 * Matches the Gemini Live floating reference:
 * - Center of the screen stays 100% transparent and touchable so the home screen & apps work underneath.
 * - Independent floating windows for Top-Right [Captions, Speaker], Bottom Dock [+, Screen Share, Glowing Pill, Mic, X],
 *   and on-demand floating Captions Pill, Camera PiP, and focusable [+] Quick Menu / Type Prompt Bar.
 * - Automatically hides all overlay windows while Android system permission/MediaProjection/PhotoPicker dialogs are open.
 * - Continuous hands-free voice loop with tap-pill-to-pause and automatic TTS echo suppression.
 */
class EclipseLiveOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var lifecycleOwner: OverlayLifecycleOwner? = null

    // Persistent floating windows for FULL_LIVE
    private var topRightView: ComposeView? = null
    private var bottomDockView: ComposeView? = null
    // On-demand floating windows
    private var captionsView: ComposeView? = null
    private var cameraView: ComposeView? = null
    private var interactivePopoverView: ComposeView? = null
    // Optional reduced orb window
    private var reducedOrbView: ComposeView? = null
    private var reducedOrbParams: WindowManager.LayoutParams? = null

    private var savedOrbX: Int = Int.MIN_VALUE
    private var savedOrbY: Int = Int.MIN_VALUE

    private var tts: TextToSpeech? = null
    private val live55Manager: EclipseLive55SessionManager by lazy {
        EclipseLive55SessionManager(applicationContext)
    }
    private var speechRecognizer: SpeechRecognizer? = null
    private var activeCandidate: RecognizerCandidate? = null
    private val attemptedCandidateKeys = mutableSetOf<String>()
    private var restartVoiceJob: Job? = null
    private var hasPromptedMicPermission = false
    private var recognizerActive = false

    private val imageCapture: ImageCapture by lazy {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        configureAppCheck(this, null)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        initTts()

        // Observe overlay mode & system dialog auto-hide
        serviceScope.launch {
            combine(
                EclipseLiveCoordinator.overlayMode,
                EclipseLiveCoordinator.temporarilyHiddenForDialog
            ) { mode, hiddenForDialog -> mode to hiddenForDialog }.collect { (mode, hiddenForDialog) ->
                if (mode == LiveOverlayMode.HIDDEN) {
                    teardownAllWindowsAndVoice()
                    stopSelf()
                } else if (hiddenForDialog) {
                    stopVoiceRecognition()
                    setAllOverlayVisibility(View.GONE)
                } else {
                    applyOverlayMode(mode)
                    setAllOverlayVisibility(View.VISIBLE)
                    syncContinuousVoiceLoop()
                }
            }
        }

        // Observe dynamic on-demand floating windows (Captions, Camera PiP, Interactive + Menu / Type Prompt)
        serviceScope.launch {
            combine(
                EclipseLiveCoordinator.overlayMode,
                EclipseLiveCoordinator.temporarilyHiddenForDialog,
                EclipseLiveCoordinator.captionsVisible,
                EclipseLiveCoordinator.inputState,
                EclipseLiveCoordinator.statusBanner,
                EclipseLiveCoordinator.attachedPhoto
            ) { values ->
                val mode = values[0] as LiveOverlayMode
                val hidden = values[1] as Boolean
                val captions = values[2] as Boolean
                val input = values[3] as AiInputState
                val banner = values[4] as String?
                val photo = values[5]
                mode == LiveOverlayMode.FULL_LIVE && !hidden && (
                    captions ||
                        input is AiInputState.Thinking ||
                        input is AiInputState.Streaming ||
                        !banner.isNullOrBlank() ||
                        photo != null
                    )
            }.collect { shouldShowCaptions ->
                if (shouldShowCaptions) attachCaptionsWindowIfNeeded() else detachCaptionsWindow()
            }
        }

        serviceScope.launch {
            combine(
                EclipseLiveCoordinator.overlayMode,
                EclipseLiveCoordinator.temporarilyHiddenForDialog,
                EclipseLiveCoordinator.cameraEnabled
            ) { mode, hidden, cam ->
                mode == LiveOverlayMode.FULL_LIVE && !hidden && cam
            }.collect { shouldShowCamera ->
                if (shouldShowCamera) attachCameraWindowIfNeeded() else detachCameraWindow()
            }
        }

        serviceScope.launch {
            combine(
                EclipseLiveCoordinator.overlayMode,
                EclipseLiveCoordinator.temporarilyHiddenForDialog,
                EclipseLiveCoordinator.plusMenuExpanded,
                EclipseLiveCoordinator.typePromptVisible
            ) { mode, hidden, plusOpen, typeOpen ->
                mode == LiveOverlayMode.FULL_LIVE && !hidden && (plusOpen || typeOpen)
            }.collect { shouldShowInteractive ->
                if (shouldShowInteractive) attachInteractivePopoverIfNeeded() else detachInteractivePopover()
            }
        }

        // Observe continuous voice loop triggers
        serviceScope.launch {
            combine(
                EclipseLiveCoordinator.overlayMode,
                EclipseLiveCoordinator.livePaused,
                EclipseLiveCoordinator.micMuted,
                EclipseLiveCoordinator.aiSpeaking,
                EclipseLiveCoordinator.temporarilyHiddenForDialog,
                EclipseLiveCoordinator.typePromptVisible,
                EclipseLiveCoordinator.inputState
            ) { values ->
                val mode = values[0] as LiveOverlayMode
                val paused = values[1] as Boolean
                val muted = values[2] as Boolean
                val speaking = values[3] as Boolean
                val hidden = values[4] as Boolean
                val typing = values[5] as Boolean
                val input = values[6] as AiInputState
                mode != LiveOverlayMode.HIDDEN &&
                    !paused &&
                    !muted &&
                    !speaking &&
                    !hidden &&
                    !typing &&
                    input !is AiInputState.Thinking &&
                    input !is AiInputState.Streaming
            }.collect { shouldListen ->
                if (shouldListen) {
                    scheduleStartVoiceListening(delayMs = 260L)
                } else {
                    stopVoiceRecognition()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            teardownAllWindowsAndVoice()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!EclipseLiveCoordinator.canDrawOverlays(this)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW permission not granted; stopping overlay service.")
            EclipseLiveCoordinator.setStatusBanner("Grant 'Display over other apps' to float AI Live.")
            stopSelf()
            return START_NOT_STICKY
        }

        val modeName = intent?.getStringExtra(EXTRA_MODE)
        val requestedMode = LiveOverlayMode.entries.firstOrNull { it.name == modeName }
            ?: EclipseLiveCoordinator.overlayMode.value

        if (requestedMode == LiveOverlayMode.HIDDEN) {
            teardownAllWindowsAndVoice()
            stopSelf()
        } else {
            applyOverlayMode(requestedMode)
            syncContinuousVoiceLoop()
        }
        return START_NOT_STICKY
    }

    private fun initTts() {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        serviceScope.launch {
                            EclipseLiveCoordinator.setAiSpeaking(true)
                            stopVoiceRecognition()
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        serviceScope.launch {
                            EclipseLiveCoordinator.setAiSpeaking(false)
                            syncContinuousVoiceLoop(delayMs = 360L)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        serviceScope.launch {
                            EclipseLiveCoordinator.setAiSpeaking(false)
                            syncContinuousVoiceLoop(delayMs = 360L)
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        serviceScope.launch {
                            EclipseLiveCoordinator.setAiSpeaking(false)
                            syncContinuousVoiceLoop(delayMs = 360L)
                        }
                    }
                })
            }
        }
        tts = instance
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun ensureLifecycleOwner(): OverlayLifecycleOwner {
        return lifecycleOwner ?: OverlayLifecycleOwner().apply {
            performCreate()
            performResume()
            lifecycleOwner = this
        }
    }

    private fun createAttachedComposeView(content: @Composable () -> Unit): ComposeView {
        val owner = ensureLifecycleOwner()
        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                EclipseHomeTheme {
                    content()
                }
            }
        }
    }

    private fun statusBarHeightPx(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dpToPx(28)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()

    private fun applyOverlayMode(mode: LiveOverlayMode) {
        if (!EclipseLiveCoordinator.canDrawOverlays(this)) return

        when (mode) {
            LiveOverlayMode.FULL_LIVE -> {
                detachReducedOrb()
                attachTopRightClusterIfNeeded()
                attachBottomDockIfNeeded()
            }

            LiveOverlayMode.REDUCED_ORB -> {
                detachFullLiveWindows()
                attachReducedOrbIfNeeded()
            }

            LiveOverlayMode.HIDDEN -> {
                teardownAllWindowsAndVoice()
            }
        }
    }

    private fun attachTopRightClusterIfNeeded() {
        if (topRightView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dpToPx(12)
            y = statusBarHeightPx() + dpToPx(6)
        }

        val view = createAttachedComposeView {
            val captionsVisible by EclipseLiveCoordinator.captionsVisible.collectAsStateWithLifecycle()
            val speakerMuted by EclipseLiveCoordinator.speakerMuted.collectAsStateWithLifecycle()
            EclipseLiveTopRightCluster(
                captionsVisible = captionsVisible,
                speakerMuted = speakerMuted,
                onToggleCaptions = { EclipseLiveCoordinator.toggleCaptions() },
                onToggleSpeaker = {
                    EclipseLiveCoordinator.toggleSpeakerMuted()
                    if (EclipseLiveCoordinator.speakerMuted.value) {
                        if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                            runCatching { live55Manager.interruptSpeaking() }
                        }
                        runCatching { tts?.stop() }
                    }
                }
            )
        }

        runCatching {
            windowManager.addView(view, params)
            topRightView = view
        }.onFailure { err ->
            Log.e(TAG, "Failed adding top-right cluster window", err)
        }
    }

    private fun attachBottomDockIfNeeded() {
        if (bottomDockView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dpToPx(8)
        }

        val view = createAttachedComposeView {
            val plusOpen by EclipseLiveCoordinator.plusMenuExpanded.collectAsStateWithLifecycle()
            val screenShareActive by EclipseLiveScreenService.isScreenShareActive.collectAsStateWithLifecycle()
            val livePaused by EclipseLiveCoordinator.livePaused.collectAsStateWithLifecycle()
            val micMuted by EclipseLiveCoordinator.micMuted.collectAsStateWithLifecycle()
            val micListening by EclipseLiveCoordinator.micListening.collectAsStateWithLifecycle()
            val aiSpeaking by EclipseLiveCoordinator.aiSpeaking.collectAsStateWithLifecycle()
            val inputState by EclipseLiveCoordinator.inputState.collectAsStateWithLifecycle()
            val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

            EclipseLiveBottomDock(
                plusMenuExpanded = plusOpen,
                screenShareActive = screenShareActive,
                livePaused = livePaused,
                micMuted = micMuted,
                micListening = micListening,
                aiSpeaking = aiSpeaking,
                isBusy = isBusy,
                onTogglePlusMenu = { EclipseLiveCoordinator.togglePlusMenu() },
                onToggleScreenShare = { handleScreenShareToggle() },
                onToggleCenterPillPause = {
                    if (!EclipseLiveCoordinator.livePaused.value) {
                        if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                            runCatching { live55Manager.interruptSpeaking() }
                        }
                        runCatching { tts?.stop() }
                        EclipseLiveCoordinator.setAiSpeaking(false)
                    }
                    EclipseLiveCoordinator.toggleLivePaused()
                },
                onToggleMicMuted = { handleMicToggle() },
                onClose = {
                    if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                        runCatching { live55Manager.releaseAll() }
                    }
                    runCatching { tts?.stop() }
                    stopVoiceRecognition()
                    EclipseLiveCoordinator.closeOverlay(this@EclipseLiveOverlayService)
                }
            )
        }

        runCatching {
            windowManager.addView(view, params)
            bottomDockView = view
        }.onFailure { err ->
            Log.e(TAG, "Failed adding bottom dock window", err)
        }
    }

    private fun attachCaptionsWindowIfNeeded() {
        if (captionsView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dpToPx(94)
        }

        val view = createAttachedComposeView {
            val liveMessages by EclipseLiveCoordinator.liveMessages.collectAsStateWithLifecycle()
            val inputState by EclipseLiveCoordinator.inputState.collectAsStateWithLifecycle()
            val captionsVisible by EclipseLiveCoordinator.captionsVisible.collectAsStateWithLifecycle()
            val statusBanner by EclipseLiveCoordinator.statusBanner.collectAsStateWithLifecycle()
            val attachedPhoto by EclipseLiveCoordinator.attachedPhoto.collectAsStateWithLifecycle()

            EclipseLiveCaptionsPill(
                liveMessages = liveMessages,
                inputState = inputState,
                captionsVisible = captionsVisible,
                statusBanner = statusBanner,
                attachedPhoto = attachedPhoto,
                onClearPhoto = { EclipseLiveCoordinator.setAttachedPhoto(null) },
                onClearTranscript = { EclipseLiveCoordinator.clearLiveSession() }
            )
        }

        runCatching {
            windowManager.addView(view, params)
            captionsView = view
        }.onFailure { err ->
            Log.w(TAG, "Failed adding captions window", err)
        }
    }

    private fun detachCaptionsWindow() {
        captionsView?.let { v ->
            runCatching { windowManager.removeView(v) }
            captionsView = null
        }
    }

    private fun attachCameraWindowIfNeeded() {
        if (cameraView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dpToPx(14)
            y = statusBarHeightPx() + dpToPx(72)
        }

        val view = createAttachedComposeView {
            EclipseLiveFloatingCameraPreview(
                imageCapture = imageCapture,
                onCloseCamera = { EclipseLiveCoordinator.setCameraEnabled(false) }
            )
        }

        runCatching {
            windowManager.addView(view, params)
            cameraView = view
        }.onFailure { err ->
            Log.w(TAG, "Failed adding camera PiP window", err)
        }
    }

    private fun detachCameraWindow() {
        cameraView?.let { v ->
            runCatching { windowManager.removeView(v) }
            cameraView = null
        }
    }

    private fun attachInteractivePopoverIfNeeded() {
        if (interactivePopoverView != null) return
        // Focusable only while user has opened [+] menu or Type Prompt bar
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            x = 0
            y = dpToPx(92)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val view = createAttachedComposeView {
            val plusOpen by EclipseLiveCoordinator.plusMenuExpanded.collectAsStateWithLifecycle()
            val typeOpen by EclipseLiveCoordinator.typePromptVisible.collectAsStateWithLifecycle()
            val cameraEnabled by EclipseLiveCoordinator.cameraEnabled.collectAsStateWithLifecycle()
            val attachedPhoto by EclipseLiveCoordinator.attachedPhoto.collectAsStateWithLifecycle()
            val inputState by EclipseLiveCoordinator.inputState.collectAsStateWithLifecycle()
            val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                when {
                    typeOpen -> {
                        EclipseLiveTypePromptBar(
                            isBusy = isBusy,
                            hasAttachedPhoto = attachedPhoto != null,
                            onSendPrompt = { typed ->
                                EclipseLiveCoordinator.setTypePromptVisible(false)
                                sendWithVisualContext(typed)
                            },
                            onDismiss = { EclipseLiveCoordinator.setTypePromptVisible(false) }
                        )
                    }

                    plusOpen -> {
                        EclipseLivePlusMenuPopover(
                            cameraEnabled = cameraEnabled,
                            hasAttachedPhoto = attachedPhoto != null,
                            onToggleCamera = { handleCameraToggle() },
                            onPickPhoto = {
                                EclipseLiveCoordinator.setPlusMenuExpanded(false)
                                LiveMediaPermissionActivity.launch(
                                    this@EclipseLiveOverlayService,
                                    LiveMediaPermissionActivity.ACTION_PICK_PHOTO
                                )
                            },
                            onOpenTypePrompt = { EclipseLiveCoordinator.setTypePromptVisible(true) },
                            onClearPhoto = { EclipseLiveCoordinator.setAttachedPhoto(null) },
                            onDismiss = { EclipseLiveCoordinator.setPlusMenuExpanded(false) }
                        )
                    }
                }
            }
        }

        view.setOnTouchListener { _, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) {
                EclipseLiveCoordinator.setPlusMenuExpanded(false)
                EclipseLiveCoordinator.setTypePromptVisible(false)
                true
            } else {
                false
            }
        }

        runCatching {
            windowManager.addView(view, params)
            interactivePopoverView = view
        }.onFailure { err ->
            Log.w(TAG, "Failed adding interactive popover window", err)
        }
    }

    private fun detachInteractivePopover() {
        interactivePopoverView?.let { v ->
            runCatching { windowManager.removeView(v) }
            interactivePopoverView = null
        }
    }

    private fun attachReducedOrbIfNeeded() {
        if (reducedOrbView != null) return
        val metrics = resources.displayMetrics
        val orbPx = dpToPx(64)
        val edgeMargin = dpToPx(18)
        val bottomOffset = dpToPx(96)
        if (savedOrbX == Int.MIN_VALUE || savedOrbY == Int.MIN_VALUE) {
            savedOrbX = (metrics.widthPixels - orbPx - edgeMargin).coerceAtLeast(0)
            savedOrbY = (metrics.heightPixels - orbPx - bottomOffset).coerceAtLeast(0)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedOrbX
            y = savedOrbY
        }
        reducedOrbParams = params

        val view = createAttachedComposeView {
            val micListening by EclipseLiveCoordinator.micListening.collectAsStateWithLifecycle()
            val inputState by EclipseLiveCoordinator.inputState.collectAsStateWithLifecycle()
            val screenShareActive by EclipseLiveScreenService.isScreenShareActive.collectAsStateWithLifecycle()
            val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming
            EclipseLiveReducedOrb(
                micListening = micListening,
                isThinking = isBusy,
                screenShareActive = screenShareActive,
                onDragDelta = { _, _ -> },
                onTapExpand = { EclipseLiveCoordinator.showFullOverlay(this@EclipseLiveOverlayService) }
            )
        }

        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var dragged = false

        view.setOnTouchListener { v, event ->
            val p = reducedOrbParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamX = p.x
                    startParamY = p.y
                    dragged = false
                    true
                }

                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (kotlin.math.hypot(dx, dy) > touchSlop) dragged = true
                    if (dragged) {
                        val maxX = (metrics.widthPixels - orbPx).coerceAtLeast(0)
                        val maxY = (metrics.heightPixels - orbPx).coerceAtLeast(0)
                        savedOrbX = (startParamX + dx.roundToInt()).coerceIn(0, maxX)
                        savedOrbY = (startParamY + dy.roundToInt()).coerceIn(0, maxY)
                        p.x = savedOrbX
                        p.y = savedOrbY
                        runCatching { windowManager.updateViewLayout(v, p) }
                    }
                    true
                }

                android.view.MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        v.performClick()
                        EclipseLiveCoordinator.showFullOverlay(this@EclipseLiveOverlayService)
                    }
                    dragged = false
                    true
                }

                android.view.MotionEvent.ACTION_CANCEL -> {
                    dragged = false
                    true
                }

                else -> true
            }
        }

        runCatching {
            windowManager.addView(view, params)
            reducedOrbView = view
        }.onFailure { err ->
            Log.e(TAG, "Failed adding reduced orb window", err)
        }
    }

    private fun detachReducedOrb() {
        reducedOrbView?.let { v ->
            runCatching { windowManager.removeView(v) }
            reducedOrbView = null
            reducedOrbParams = null
        }
    }

    private fun detachFullLiveWindows() {
        topRightView?.let { v ->
            runCatching { windowManager.removeView(v) }
            topRightView = null
        }
        bottomDockView?.let { v ->
            runCatching { windowManager.removeView(v) }
            bottomDockView = null
        }
        detachCaptionsWindow()
        detachCameraWindow()
        detachInteractivePopover()
    }

    private fun setAllOverlayVisibility(visibility: Int) {
        topRightView?.visibility = visibility
        bottomDockView?.visibility = visibility
        captionsView?.visibility = visibility
        cameraView?.visibility = visibility
        interactivePopoverView?.visibility = visibility
        reducedOrbView?.visibility = visibility
    }

    private fun teardownAllWindowsAndVoice() {
        stopVoiceRecognition()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
            runCatching { live55Manager.releaseAll() }
        }
        runCatching { tts?.stop() }
        detachFullLiveWindows()
        detachReducedOrb()
        lifecycleOwner?.performDestroy()
        lifecycleOwner = null
    }

    private fun handleCameraToggle() {
        EclipseLiveCoordinator.setPlusMenuExpanded(false)
        if (EclipseLiveCoordinator.cameraEnabled.value) {
            EclipseLiveCoordinator.setCameraEnabled(false)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                EclipseLiveCoordinator.setCameraEnabled(true)
            } else {
                LiveMediaPermissionActivity.launch(this, LiveMediaPermissionActivity.ACTION_REQUEST_CAMERA)
            }
        }
    }

    private fun handleScreenShareToggle() {
        EclipseLiveCoordinator.setPlusMenuExpanded(false)
        if (EclipseLiveScreenService.isScreenShareActive.value) {
            EclipseLiveScreenService.stop(this)
            EclipseLiveCoordinator.setStatusBanner("Screen share stopped")
        } else {
            LiveMediaPermissionActivity.launch(
                this,
                LiveMediaPermissionActivity.ACTION_REQUEST_SCREEN_SHARE,
                LiveOverlayMode.FULL_LIVE
            )
        }
    }

    private fun handleMicToggle() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            LiveMediaPermissionActivity.launch(this, LiveMediaPermissionActivity.ACTION_REQUEST_MIC)
            return
        }
        attemptedCandidateKeys.clear()
        SafeSpeechRecognizerFactory.resetFailedCandidates()
        EclipseLiveCoordinator.toggleMicMuted()
    }

    private fun sendWithVisualContext(promptText: String) {
        stopVoiceRecognition()
        serviceScope.launch {
            val camBmp = if (EclipseLiveCoordinator.cameraEnabled.value) {
                captureLiveCameraFrame(this@EclipseLiveOverlayService, imageCapture)
            } else null
            val scrBmp = if (EclipseLiveScreenService.isScreenShareActive.value) {
                EclipseLiveScreenService.captureCurrentFrame(this@EclipseLiveOverlayService)
            } else null

            EclipseLiveCoordinator.sendLiveTurn(
                context = this@EclipseLiveOverlayService,
                prompt = promptText,
                cameraBitmap = camBmp,
                screenBitmap = scrBmp
            ) { reply ->
                if (!EclipseLiveCoordinator.speakerMuted.value && !EclipseLiveCoordinator.livePaused.value) {
                    if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                        serviceScope.launch {
                            live55Manager.updateConfig { EclipseLiveCoordinator.liveModelConfig.value }
                            val ttsRes = live55Manager.speakReply(
                                replyText = reply,
                                onStart = { EclipseLiveCoordinator.setAiSpeaking(true) },
                                onComplete = {
                                    EclipseLiveCoordinator.setAiSpeaking(false)
                                    syncContinuousVoiceLoop(delayMs = 400L)
                                }
                            )
                            ttsRes.onFailure { err ->
                                val msg = err.localizedMessage ?: "Voice output failed."
                                val ttsId = EclipseLiveCoordinator.liveModelConfig.value.ttsModel
                                val suggested = if (EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                                    EclipseLiveAudioCodec.suggestedFallbackFor(ttsId)
                                } else null
                                EclipseLiveCoordinator.setLive55State(
                                    EclipseLive55State.Error(
                                        message = msg,
                                        modelId = ttsId,
                                        suggestedFallbackModel = suggested
                                    )
                                )
                                EclipseLiveCoordinator.setStatusBanner(msg)
                                EclipseLiveCoordinator.setAiSpeaking(false)
                                syncContinuousVoiceLoop(delayMs = 400L)
                            }
                        }
                    } else {
                        val spoken = reply.replace("*", "").replace("#", "").take(480)
                        val result = tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "eclipse_live_tts")
                        if (result != TextToSpeech.SUCCESS) {
                            syncContinuousVoiceLoop(delayMs = 400L)
                        }
                    }
                } else {
                    syncContinuousVoiceLoop(delayMs = 400L)
                }
            }
        }
    }

    private fun canListenContinuously(): Boolean {
        val mode = EclipseLiveCoordinator.overlayMode.value
        val input = EclipseLiveCoordinator.inputState.value
        return mode != LiveOverlayMode.HIDDEN &&
            !EclipseLiveCoordinator.livePaused.value &&
            !EclipseLiveCoordinator.micMuted.value &&
            !EclipseLiveCoordinator.aiSpeaking.value &&
            !EclipseLiveCoordinator.temporarilyHiddenForDialog.value &&
            !EclipseLiveCoordinator.typePromptVisible.value &&
            input !is AiInputState.Thinking &&
            input !is AiInputState.Streaming
    }

    private fun syncContinuousVoiceLoop(delayMs: Long = 280L) {
        if (canListenContinuously()) {
            scheduleStartVoiceListening(delayMs)
        } else {
            stopVoiceRecognition()
        }
    }

    private fun scheduleStartVoiceListening(delayMs: Long) {
        restartVoiceJob?.cancel()
        restartVoiceJob = serviceScope.launch {
            delay(delayMs)
            if (!canListenContinuously() || recognizerActive) return@launch
            startVoiceRecognitionNow()
        }
    }

    private fun startVoiceRecognitionNow() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            if (!hasPromptedMicPermission) {
                hasPromptedMicPermission = true
                LiveMediaPermissionActivity.launch(this, LiveMediaPermissionActivity.ACTION_REQUEST_MIC)
            }
            return
        }

        val recognizer = speechRecognizer ?: SafeSpeechRecognizerFactory.createWithCandidate(
            context = this,
            excludeKeys = attemptedCandidateKeys
        )?.also { created ->
            activeCandidate = created.candidate
            attemptedCandidateKeys += created.candidate.key
            speechRecognizer = created.recognizer
        }?.recognizer
        if (recognizer == null) {
            EclipseLiveCoordinator.setMicListening(false)
            EclipseLiveCoordinator.setStatusBanner("Speech recognition unavailable — use + > Type prompt")
            return
        }

        val recogIntent = SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
            prompt = "Listening…",
            preferPartialResults = true,
            callingPackage = packageName,
            continuousSilenceHints = true
        )

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                recognizerActive = true
                EclipseLiveCoordinator.setMicListening(true)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                recognizerActive = false
                EclipseLiveCoordinator.setMicListening(false)
            }

            override fun onError(error: Int) {
                recognizerActive = false
                EclipseLiveCoordinator.setMicListening(false)
                when {
                    SafeSpeechRecognizerFactory.isRetryableSilenceError(error) -> {
                        if (canListenContinuously()) {
                            scheduleStartVoiceListening(delayMs = 450L)
                        }
                    }

                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        EclipseLiveCoordinator.setMicMuted(true)
                        EclipseLiveCoordinator.setStatusBanner("Grant Microphone permission for Live voice")
                    }

                    SafeSpeechRecognizerFactory.isProviderFailureError(error) -> {
                        SafeSpeechRecognizerFactory.markCandidateFailed(activeCandidate)
                        recreateRecognizerAndRetry(error)
                    }

                    else -> {
                        EclipseLiveCoordinator.setStatusBanner(SafeSpeechRecognizerFactory.describeError(error))
                        if (canListenContinuously()) {
                            scheduleStartVoiceListening(delayMs = 1100L)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                recognizerActive = false
                EclipseLiveCoordinator.setMicListening(false)
                attemptedCandidateKeys.clear()
                val text = SafeSpeechRecognizerFactory.extractBestTranscript(results)
                if (!text.isNullOrBlank()) {
                    sendWithVisualContext(text)
                } else if (canListenContinuously()) {
                    scheduleStartVoiceListening(delayMs = 400L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val part = SafeSpeechRecognizerFactory.extractBestTranscript(partialResults)
                if (!part.isNullOrBlank() && EclipseLiveCoordinator.captionsVisible.value) {
                    EclipseLiveCoordinator.setStatusBanner("Heard: $part")
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        runCatching {
            recognizerActive = true
            recognizer.startListening(recogIntent)
        }.onFailure { err ->
            Log.w(TAG, "startListening failed; recreating recognizer", err)
            recognizerActive = false
            SafeSpeechRecognizerFactory.markCandidateFailed(activeCandidate)
            EclipseLiveCoordinator.setMicListening(false)
            recreateRecognizerAndRetry(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    private fun recreateRecognizerAndRetry(errorCode: Int = SpeechRecognizer.ERROR_CLIENT) {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        activeCandidate = null
        val hasBackup = SafeSpeechRecognizerFactory.buildCandidates(
            context = this,
            excludeKeys = attemptedCandidateKeys,
            skipSessionFailures = true
        ).isNotEmpty()
        if (!hasBackup) {
            EclipseLiveCoordinator.setStatusBanner(
                "${SafeSpeechRecognizerFactory.describeError(errorCode)} Use + > Type prompt."
            )
            return
        }
        if (canListenContinuously()) {
            scheduleStartVoiceListening(delayMs = 900L)
        }
    }

    private fun stopVoiceRecognition() {
        restartVoiceJob?.cancel()
        restartVoiceJob = null
        if (recognizerActive) {
            runCatching { speechRecognizer?.cancel() }
            recognizerActive = false
        }
        EclipseLiveCoordinator.setMicListening(false)
    }

    override fun onDestroy() {
        teardownAllWindowsAndVoice()
        if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
            runCatching { live55Manager.releaseAll() }
        }
        runCatching { tts?.shutdown() }
        tts = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val store = ViewModelStore()
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

        fun performCreate() {
            savedStateController.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun performResume() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun performDestroy() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }

    companion object {
        private const val TAG = "EclipseLiveOverlaySvc"
        private const val ACTION_SHOW = "com.adamixeraiop.android.eclipsehome.action.SHOW_LIVE_OVERLAY"
        private const val ACTION_HIDE = "com.adamixeraiop.android.eclipsehome.action.HIDE_LIVE_OVERLAY"
        private const val EXTRA_MODE = "extra_live_overlay_mode"

        fun show(context: Context, mode: LiveOverlayMode) {
            val intent = Intent(context, EclipseLiveOverlayService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_MODE, mode.name)
            }
            runCatching { context.startService(intent) }
                .onFailure { Log.w(TAG, "Unable to start overlay service", it) }
        }

        fun hide(context: Context) {
            val intent = Intent(context, EclipseLiveOverlayService::class.java).apply {
                action = ACTION_HIDE
            }
            runCatching { context.startService(intent) }
        }
    }
}
