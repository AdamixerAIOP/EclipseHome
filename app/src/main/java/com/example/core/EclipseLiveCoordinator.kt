package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.R
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.local.EclipseCacheDatabase
import com.example.data.model.EclipseAiModel
import com.example.data.remote.SmartHomeRepository
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class LiveOverlayMode {
    HIDDEN,
    FULL_LIVE,
    REDUCED_ORB
}

/**
 * Shared singleton coordinator synchronizing AI Live state between in-app UI,
 * Home Assist (Photo 2), Full AI Live Overlay (Photo 1), and Reduced Orb Overlay (Photo 3).
 */
object EclipseLiveCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _overlayMode = MutableStateFlow(LiveOverlayMode.HIDDEN)
    val overlayMode: StateFlow<LiveOverlayMode> = _overlayMode.asStateFlow()

    private val _liveMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val liveMessages: StateFlow<List<AiChatMessage>> = _liveMessages.asStateFlow()

    private val _inputState = MutableStateFlow<AiInputState>(AiInputState.Idle)
    val inputState: StateFlow<AiInputState> = _inputState.asStateFlow()

    private val _cameraEnabled = MutableStateFlow(false)
    val cameraEnabled: StateFlow<Boolean> = _cameraEnabled.asStateFlow()

    private val _micListening = MutableStateFlow(false)
    val micListening: StateFlow<Boolean> = _micListening.asStateFlow()

    private val _captionsVisible = MutableStateFlow(false)
    val captionsVisible: StateFlow<Boolean> = _captionsVisible.asStateFlow()

    private val _speakerMuted = MutableStateFlow(false)
    val speakerMuted: StateFlow<Boolean> = _speakerMuted.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _userFirstName = MutableStateFlow("Friend")
    val userFirstName: StateFlow<String> = _userFirstName.asStateFlow()

    private val _disabledSkills = MutableStateFlow<Set<String>>(emptySet())
    val disabledSkills: StateFlow<Set<String>> = _disabledSkills.asStateFlow()

    fun updateUserContext(firstName: String, disabledSkills: Set<String>) {
        if (firstName.isNotBlank()) {
            _userFirstName.value = firstName.trim().substringBefore(" ")
        }
        _disabledSkills.value = disabledSkills
    }

    fun canDrawOverlays(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun showFullOverlay(context: Context) {
        _overlayMode.value = LiveOverlayMode.FULL_LIVE
        if (canDrawOverlays(context)) {
            EclipseLiveOverlayService.show(context, LiveOverlayMode.FULL_LIVE)
        }
    }

    fun collapseToReducedOrb(context: Context) {
        if (canDrawOverlays(context)) {
            _overlayMode.value = LiveOverlayMode.REDUCED_ORB
            EclipseLiveOverlayService.show(context, LiveOverlayMode.REDUCED_ORB)
        } else {
            openOverlayPermissionSettings(context)
            _statusBanner.value = "Enable 'Display over other apps' to float the reduced orb over apps."
        }
    }

    fun closeOverlay(context: Context) {
        _overlayMode.value = LiveOverlayMode.HIDDEN
        _cameraEnabled.value = false
        _micListening.value = false
        if (EclipseLiveScreenService.isScreenShareActive.value) {
            EclipseLiveScreenService.stop(context)
        }
        EclipseLiveOverlayService.hide(context)
    }

    fun setCameraEnabled(enabled: Boolean) {
        _cameraEnabled.value = enabled
    }

    fun setMicListening(listening: Boolean) {
        _micListening.value = listening
    }

    fun toggleCaptions() {
        _captionsVisible.value = !_captionsVisible.value
    }

    fun toggleSpeakerMuted() {
        _speakerMuted.value = !_speakerMuted.value
    }

    fun setStatusBanner(msg: String?) {
        _statusBanner.value = msg
    }

    fun clearLiveSession() {
        _liveMessages.value = emptyList()
        _inputState.value = AiInputState.Idle
        _statusBanner.value = null
    }

    fun sendLiveTurn(
        context: Context,
        prompt: String,
        cameraBitmap: Bitmap?,
        screenBitmap: Bitmap?,
        onReplyReady: (String) -> Unit = {}
    ) {
        val clean = prompt.trim().ifBlank {
            when {
                cameraBitmap != null && screenBitmap != null -> "Analyze what you see on my live camera and screen."
                cameraBitmap != null -> "Describe what you see through my live camera."
                screenBitmap != null -> "Analyze what is currently visible on my shared screen."
                else -> "Assist me live."
            }
        }
        if (_inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) return

        val appCtx = context.applicationContext
        val auth = Firebase.auth
        val user = auth.currentUser
        val uid = user?.uid ?: SmartHomeRepository.GUEST_USER_ID
        val email = user?.email.orEmpty()
        val displayName = user?.displayName ?: _userFirstName.value

        _liveMessages.value = _liveMessages.value + AiChatMessage(
            id = "live_u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean,
            modelId = EclipseAiModel.URANIUM.id,
            attachmentLabels = listOfNotNull(
                if (cameraBitmap != null) "Camera" else null,
                if (screenBitmap != null) "Screen" else null
            )
        )
        _inputState.value = AiInputState.Thinking
        _statusBanner.value = null

        scope.launch {
            try {
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                val dao = EclipseCacheDatabase.getInstance(appCtx).cacheDao()
                val repo = SmartHomeRepository(db, dao)
                val assistant = SmartHomeAiAssistant(appCtx, repo)

                val household = repo.ensureHouseholdInitialized(uid, email, displayName).getOrNull()
                val devices = repo.observeCachedDevices(uid).first()
                val sensors = repo.observeCachedSensors(uid).first()
                val routines = repo.observeCachedRoutines(uid).first()
                val rules = repo.observeCachedRules(uid).first()

                val walletStore = EncryptedWalletStore(appCtx)
                val wallet = walletStore.loadForUser(uid, email, user?.isEmailVerified ?: false)
                val activeModel = if (wallet.isFullPremium) EclipseAiModel.URANIUM else EclipseAiModel.RADIUM

                val res = assistant.sendUserMessage(
                    aiModel = activeModel,
                    userMessage = clean,
                    creationMode = null,
                    disabledSkills = _disabledSkills.value,
                    liveCameraBitmap = cameraBitmap,
                    liveScreenBitmap = screenBitmap,
                    household = household,
                    devices = devices,
                    sensors = sensors,
                    routines = routines,
                    rules = rules,
                    onStreamingText = { partial ->
                        if (partial.isNotBlank()) {
                            _inputState.value = AiInputState.Streaming(partial)
                        }
                    }
                )
                _liveMessages.value = _liveMessages.value + AiChatMessage(
                    id = "live_a_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = res.replyText,
                    modelId = activeModel.id,
                    executedActions = res.executedActions
                )
                _inputState.value = AiInputState.Idle
                onReplyReady(res.replyText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Eclipse AI Live request failed."
                _liveMessages.value = _liveMessages.value + AiChatMessage(
                    id = "live_e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = msg,
                    modelId = EclipseAiModel.URANIUM.id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(msg)
                _statusBanner.value = msg
            }
        }
    }
}
