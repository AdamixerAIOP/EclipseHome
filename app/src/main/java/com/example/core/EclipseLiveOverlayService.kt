package com.example.core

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
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.camera.core.ImageCapture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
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
import com.example.LiveMediaPermissionActivity
import com.example.MainActivity
import com.example.ui.components.EclipseLiveFullStage
import com.example.ui.components.EclipseLiveReducedOrb
import com.example.ui.components.captureLiveCameraFrame
import com.example.ui.theme.EclipseHomeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Cross-app WindowManager overlay service rendering:
 * - Photo 1: Full-screen AI Live stage (`FULL_LIVE`)
 * - Photo 3: Draggable Reduced AI Live Orb (`REDUCED_ORB`)
 */
class EclipseLiveOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager

    private var overlayView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var currentRenderedMode: LiveOverlayMode? = null

    private var savedOrbX: Int = Int.MIN_VALUE
    private var savedOrbY: Int = Int.MIN_VALUE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        serviceScope.launch {
            EclipseLiveCoordinator.overlayMode.collect { mode ->
                applyOverlayMode(mode)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            removeOverlayView()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!EclipseLiveCoordinator.canDrawOverlays(this)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW permission not granted; stopping overlay service.")
            EclipseLiveCoordinator.setStatusBanner("Grant 'Display over other apps' to overlay AI Live.")
            stopSelf()
            return START_NOT_STICKY
        }

        val modeName = intent?.getStringExtra(EXTRA_MODE)
        val requestedMode = LiveOverlayMode.entries.firstOrNull { it.name == modeName }
            ?: EclipseLiveCoordinator.overlayMode.value

        if (requestedMode == LiveOverlayMode.HIDDEN) {
            removeOverlayView()
            stopSelf()
        } else {
            applyOverlayMode(requestedMode)
        }
        return START_NOT_STICKY
    }

    private fun applyOverlayMode(mode: LiveOverlayMode) {
        if (mode == LiveOverlayMode.HIDDEN) {
            removeOverlayView()
            stopSelf()
            return
        }
        if (!EclipseLiveCoordinator.canDrawOverlays(this)) {
            removeOverlayView()
            stopSelf()
            return
        }

        ensureOverlayAttached()
        val params = layoutParams ?: return
        val view = overlayView ?: return

        if (currentRenderedMode == mode) return
        currentRenderedMode = mode

        if (mode == LiveOverlayMode.FULL_LIVE) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
            params.gravity = Gravity.TOP or Gravity.START
            params.x = 0
            params.y = 0
            params.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        } else {
            val metrics = resources.displayMetrics
            val orbPx = (66f * metrics.density).roundToInt()
            val edgeMargin = (18f * metrics.density).roundToInt()
            val bottomOffset = (96f * metrics.density).roundToInt()

            if (savedOrbX == Int.MIN_VALUE || savedOrbY == Int.MIN_VALUE) {
                savedOrbX = (metrics.widthPixels - orbPx - edgeMargin).coerceAtLeast(0)
                savedOrbY = (metrics.heightPixels - orbPx - bottomOffset).coerceAtLeast(0)
            }

            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            params.gravity = Gravity.TOP or Gravity.START
            params.x = savedOrbX
            params.y = savedOrbY
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }

        runCatching {
            windowManager.updateViewLayout(view, params)
        }.onFailure { err ->
            Log.w(TAG, "Failed updating overlay layout", err)
        }
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return

        val owner = OverlayLifecycleOwner().apply {
            performCreate()
            performResume()
        }
        lifecycleOwner = owner

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val initialParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        layoutParams = initialParams

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                EclipseHomeTheme {
                    OverlayRootContent()
                }
            }
        }

        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var dragged = false

        composeView.setOnTouchListener { v, event ->
            if (currentRenderedMode != LiveOverlayMode.REDUCED_ORB) {
                return@setOnTouchListener false
            }
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    dragged = false
                    true
                }

                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (kotlin.math.hypot(dx, dy) > touchSlop) {
                        dragged = true
                    }
                    if (dragged) {
                        val metrics = resources.displayMetrics
                        val orbPx = (66f * metrics.density).roundToInt()
                        val maxX = (metrics.widthPixels - orbPx).coerceAtLeast(0)
                        val maxY = (metrics.heightPixels - orbPx).coerceAtLeast(0)
                        savedOrbX = (startParamX + dx.roundToInt()).coerceIn(0, maxX)
                        savedOrbY = (startParamY + dy.roundToInt()).coerceIn(0, maxY)
                        params.x = savedOrbX
                        params.y = savedOrbY
                        runCatching { windowManager.updateViewLayout(v, params) }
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

        overlayView = composeView

        runCatching {
            windowManager.addView(composeView, initialParams)
        }.onFailure { err ->
            Log.e(TAG, "Failed adding overlay window", err)
            removeOverlayView()
            stopSelf()
        }
    }

    private fun removeOverlayView() {
        currentRenderedMode = null
        val view: View? = overlayView
        if (view != null) {
            runCatching { windowManager.removeView(view) }
            overlayView = null
        }
        lifecycleOwner?.performDestroy()
        lifecycleOwner = null
        layoutParams = null
    }

    @Composable
    private fun OverlayRootContent() {
        val context = this@EclipseLiveOverlayService
        val scope = rememberCoroutineScope()

        val mode by EclipseLiveCoordinator.overlayMode.collectAsStateWithLifecycle()
        val userFirstName by EclipseLiveCoordinator.userFirstName.collectAsStateWithLifecycle()
        val liveMessages by EclipseLiveCoordinator.liveMessages.collectAsStateWithLifecycle()
        val inputState by EclipseLiveCoordinator.inputState.collectAsStateWithLifecycle()
        val cameraEnabled by EclipseLiveCoordinator.cameraEnabled.collectAsStateWithLifecycle()
        val micListening by EclipseLiveCoordinator.micListening.collectAsStateWithLifecycle()
        val captionsVisible by EclipseLiveCoordinator.captionsVisible.collectAsStateWithLifecycle()
        val speakerMuted by EclipseLiveCoordinator.speakerMuted.collectAsStateWithLifecycle()
        val statusBanner by EclipseLiveCoordinator.statusBanner.collectAsStateWithLifecycle()
        val screenShareActive by EclipseLiveScreenService.isScreenShareActive.collectAsStateWithLifecycle()

        val imageCapture = remember {
            ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
        }

        val tts = remember {
            var instance: TextToSpeech? = null
            instance = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    instance?.language = Locale.getDefault()
                }
            }
            instance
        }

        val speechRecognizer = remember {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else null
        }

        DisposableEffect(Unit) {
            onDispose {
                tts.stop()
                tts.shutdown()
                speechRecognizer?.destroy()
            }
        }

        fun sendWithVisualContext(promptText: String) {
            scope.launch {
                val camBmp = if (cameraEnabled) captureLiveCameraFrame(context, imageCapture) else null
                val scrBmp = if (screenShareActive) EclipseLiveScreenService.captureCurrentFrame(context) else null
                EclipseLiveCoordinator.sendLiveTurn(
                    context = context,
                    prompt = promptText,
                    cameraBitmap = camBmp,
                    screenBitmap = scrBmp
                ) { reply ->
                    if (!EclipseLiveCoordinator.speakerMuted.value) {
                        tts.speak(reply.take(400), TextToSpeech.QUEUE_FLUSH, null, "eclipse_live_tts")
                    }
                }
            }
        }

        LaunchedEffect(micListening) {
            if (micListening) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    EclipseLiveCoordinator.setMicListening(false)
                    LiveMediaPermissionActivity.launch(context, LiveMediaPermissionActivity.ACTION_REQUEST_MIC)
                    return@LaunchedEffect
                }
                if (speechRecognizer == null) {
                    EclipseLiveCoordinator.setMicListening(false)
                    EclipseLiveCoordinator.setStatusBanner("Speech recognition is unavailable on this device.")
                    return@LaunchedEffect
                }
                val recogIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                speechRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        EclipseLiveCoordinator.setStatusBanner("Processing voice…")
                    }

                    override fun onError(error: Int) {
                        EclipseLiveCoordinator.setMicListening(false)
                        if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            EclipseLiveCoordinator.setStatusBanner("Voice capture paused (code $error)")
                        } else {
                            EclipseLiveCoordinator.setStatusBanner("Didn't catch that — tap mic to speak.")
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        EclipseLiveCoordinator.setMicListening(false)
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            sendWithVisualContext(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val part = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!part.isNullOrBlank()) {
                            EclipseLiveCoordinator.setStatusBanner("Heard: $part")
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                runCatching { speechRecognizer.startListening(recogIntent) }.onFailure {
                    EclipseLiveCoordinator.setMicListening(false)
                    EclipseLiveCoordinator.setStatusBanner("Unable to start microphone listener.")
                }
            } else {
                runCatching { speechRecognizer?.stopListening() }
            }
        }

        when (mode) {
            LiveOverlayMode.REDUCED_ORB -> {
                val isBusy = inputState is com.example.ui.viewmodel.AiInputState.Thinking ||
                    inputState is com.example.ui.viewmodel.AiInputState.Streaming
                EclipseLiveReducedOrb(
                    micListening = micListening,
                    isThinking = isBusy,
                    screenShareActive = screenShareActive,
                    onDragDelta = { _, _ -> },
                    onTapExpand = { EclipseLiveCoordinator.showFullOverlay(context) }
                )
            }

            LiveOverlayMode.FULL_LIVE -> {
                EclipseLiveFullStage(
                    userFirstName = userFirstName,
                    liveMessages = liveMessages,
                    inputState = inputState,
                    cameraEnabled = cameraEnabled,
                    micListening = micListening,
                    screenShareActive = screenShareActive,
                    captionsVisible = captionsVisible,
                    speakerMuted = speakerMuted,
                    statusBanner = statusBanner,
                    imageCapture = imageCapture,
                    onCollapseToOrb = { EclipseLiveCoordinator.collapseToReducedOrb(context) },
                    onToggleCaptions = { EclipseLiveCoordinator.toggleCaptions() },
                    onToggleSpeaker = {
                        EclipseLiveCoordinator.toggleSpeakerMuted()
                        if (EclipseLiveCoordinator.speakerMuted.value) tts.stop()
                    },
                    onToggleCamera = {
                        if (cameraEnabled) {
                            EclipseLiveCoordinator.setCameraEnabled(false)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                EclipseLiveCoordinator.setCameraEnabled(true)
                            } else {
                                LiveMediaPermissionActivity.launch(
                                    context,
                                    LiveMediaPermissionActivity.ACTION_REQUEST_CAMERA
                                )
                            }
                        }
                    },
                    onToggleScreenShare = {
                        if (screenShareActive) {
                            EclipseLiveScreenService.stop(context)
                            EclipseLiveCoordinator.setStatusBanner("Screen share stopped.")
                        } else {
                            LiveMediaPermissionActivity.launch(
                                context,
                                LiveMediaPermissionActivity.ACTION_REQUEST_SCREEN_SHARE,
                                LiveOverlayMode.FULL_LIVE
                            )
                        }
                    },
                    onToggleMic = {
                        if (micListening) {
                            EclipseLiveCoordinator.setMicListening(false)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                EclipseLiveCoordinator.setMicListening(true)
                            } else {
                                LiveMediaPermissionActivity.launch(
                                    context,
                                    LiveMediaPermissionActivity.ACTION_REQUEST_MIC
                                )
                            }
                        }
                    },
                    onSendTypedPrompt = { prompt -> sendWithVisualContext(prompt) },
                    onClearSession = { EclipseLiveCoordinator.clearLiveSession() },
                    onOpenInApp = {
                        EclipseLiveCoordinator.collapseToReducedOrb(context)
                        val launch = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        runCatching { context.startActivity(launch) }
                    },
                    onClose = {
                        tts.stop()
                        EclipseLiveCoordinator.closeOverlay(context)
                    }
                )
            }

            LiveOverlayMode.HIDDEN -> Unit
        }
    }

    override fun onDestroy() {
        removeOverlayView()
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
        private const val ACTION_SHOW = "com.example.action.SHOW_LIVE_OVERLAY"
        private const val ACTION_HIDE = "com.example.action.HIDE_LIVE_OVERLAY"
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
