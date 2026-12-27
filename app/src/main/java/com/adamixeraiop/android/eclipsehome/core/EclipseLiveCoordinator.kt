package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiChatMessage
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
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
import java.io.ByteArrayOutputStream

enum class LiveOverlayMode {
    HIDDEN,
    FULL_LIVE,
    REDUCED_ORB
}

/**
 * Shared singleton coordinator synchronizing floating AI Live state between in-app UI,
 * Home Assist, floating Live Overlay, and permission/photo trampoline activities.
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

    private val _livePaused = MutableStateFlow(false)
    val livePaused: StateFlow<Boolean> = _livePaused.asStateFlow()

    private val _micMuted = MutableStateFlow(false)
    val micMuted: StateFlow<Boolean> = _micMuted.asStateFlow()

    private val _aiSpeaking = MutableStateFlow(false)
    val aiSpeaking: StateFlow<Boolean> = _aiSpeaking.asStateFlow()

    private val _captionsVisible = MutableStateFlow(false)
    val captionsVisible: StateFlow<Boolean> = _captionsVisible.asStateFlow()

    private val _speakerMuted = MutableStateFlow(false)
    val speakerMuted: StateFlow<Boolean> = _speakerMuted.asStateFlow()

    private val _plusMenuExpanded = MutableStateFlow(false)
    val plusMenuExpanded: StateFlow<Boolean> = _plusMenuExpanded.asStateFlow()

    private val _typePromptVisible = MutableStateFlow(false)
    val typePromptVisible: StateFlow<Boolean> = _typePromptVisible.asStateFlow()

    private val _attachedPhoto = MutableStateFlow<Bitmap?>(null)
    val attachedPhoto: StateFlow<Bitmap?> = _attachedPhoto.asStateFlow()

    private val _temporarilyHiddenForDialog = MutableStateFlow(false)
    val temporarilyHiddenForDialog: StateFlow<Boolean> = _temporarilyHiddenForDialog.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _userFirstName = MutableStateFlow("Friend")
    val userFirstName: StateFlow<String> = _userFirstName.asStateFlow()

    private val _disabledSkills = MutableStateFlow<Set<String>>(emptySet())
    val disabledSkills: StateFlow<Set<String>> = _disabledSkills.asStateFlow()

    private val _liveModelConfig = MutableStateFlow(EclipseLive55ModelConfig())
    val liveModelConfig: StateFlow<EclipseLive55ModelConfig> = _liveModelConfig.asStateFlow()

    private val _live55State = MutableStateFlow<EclipseLive55State>(EclipseLive55State.Idle)
    val live55State: StateFlow<EclipseLive55State> = _live55State.asStateFlow()

    private val _liveAmplitude = MutableStateFlow(0f)
    val liveAmplitude: StateFlow<Float> = _liveAmplitude.asStateFlow()

    private val _livePartialTranscript = MutableStateFlow("")
    val livePartialTranscript: StateFlow<String> = _livePartialTranscript.asStateFlow()

    fun switchLiveReasoningModel(modelId: String) {
        _liveModelConfig.value = _liveModelConfig.value.copy(reasoningModel = modelId)
        if (_live55State.value is EclipseLive55State.Error) {
            _live55State.value = EclipseLive55State.Idle
            _statusBanner.value = "Switched Live reasoning endpoint to $modelId. Tap retry."
        }
    }

    fun switchLiveTtsModel(modelId: String) {
        _liveModelConfig.value = _liveModelConfig.value.copy(ttsModel = modelId)
        if (_live55State.value is EclipseLive55State.Error) {
            _live55State.value = EclipseLive55State.Idle
            _statusBanner.value = "Switched voice output endpoint to $modelId. Tap retry."
        }
    }

    fun setLive55State(state: EclipseLive55State) {
        _live55State.value = state
    }

    fun setLiveAmplitude(amp: Float) {
        _liveAmplitude.value = amp.coerceIn(0f, 1f)
    }

    fun setLivePartialTranscript(text: String) {
        _livePartialTranscript.value = text
    }

    fun isLive55ActiveFor(isFullPremium: Boolean, isBetaBuild: Boolean = BuildConfig.IS_BETA_BUILD): Boolean =
        isBetaBuild && isFullPremium

    fun resolveLiveModel(isFullPremium: Boolean, isBetaBuild: Boolean = BuildConfig.IS_BETA_BUILD): EclipseAiModel = when {
        isLive55ActiveFor(isFullPremium, isBetaBuild) -> EclipseAiModel.LIVE_5_5
        isFullPremium -> EclipseAiModel.URANIUM
        else -> EclipseAiModel.RADIUM
    }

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
        _livePaused.value = false
        _temporarilyHiddenForDialog.value = false
        _overlayMode.value = LiveOverlayMode.FULL_LIVE
        if (canDrawOverlays(context)) {
            EclipseLiveOverlayService.show(context, LiveOverlayMode.FULL_LIVE)
        }
    }

    fun collapseToReducedOrb(context: Context) {
        if (canDrawOverlays(context)) {
            _plusMenuExpanded.value = false
            _typePromptVisible.value = false
            _overlayMode.value = LiveOverlayMode.REDUCED_ORB
            EclipseLiveOverlayService.show(context, LiveOverlayMode.REDUCED_ORB)
        } else {
            openOverlayPermissionSettings(context)
            _statusBanner.value = "Enable 'Display over other apps' to float AI Live over apps."
        }
    }

    fun closeOverlay(context: Context) {
        _overlayMode.value = LiveOverlayMode.HIDDEN
        _cameraEnabled.value = false
        _micListening.value = false
        _livePaused.value = false
        _micMuted.value = false
        _aiSpeaking.value = false
        _plusMenuExpanded.value = false
        _typePromptVisible.value = false
        _attachedPhoto.value = null
        _temporarilyHiddenForDialog.value = false
        _statusBanner.value = null
        _live55State.value = EclipseLive55State.Idle
        _liveAmplitude.value = 0f
        _livePartialTranscript.value = ""
        if (EclipseLiveScreenService.isScreenShareActive.value) {
            EclipseLiveScreenService.stop(context)
        }
        EclipseLiveOverlayService.hide(context)
    }

    fun setCameraEnabled(enabled: Boolean) {
        _cameraEnabled.value = enabled
        if (enabled) {
            _plusMenuExpanded.value = false
        }
    }

    fun setMicListening(listening: Boolean) {
        _micListening.value = listening
    }

    fun toggleLivePaused() {
        val nextPaused = !_livePaused.value
        _livePaused.value = nextPaused
        if (nextPaused) {
            _micListening.value = false
            _statusBanner.value = "Paused — tap the glowing pill to resume"
        } else {
            if (_micMuted.value) _micMuted.value = false
            _statusBanner.value = null
        }
    }

    fun setLivePaused(paused: Boolean) {
        _livePaused.value = paused
        if (paused) _micListening.value = false
    }

    fun toggleMicMuted() {
        val nextMuted = !_micMuted.value
        _micMuted.value = nextMuted
        if (nextMuted) {
            _micListening.value = false
            _statusBanner.value = "Microphone muted"
        } else {
            _livePaused.value = false
            _statusBanner.value = null
        }
    }

    fun setMicMuted(muted: Boolean) {
        _micMuted.value = muted
        if (muted) _micListening.value = false
    }

    fun setAiSpeaking(speaking: Boolean) {
        _aiSpeaking.value = speaking
    }

    fun toggleCaptions() {
        _captionsVisible.value = !_captionsVisible.value
    }

    fun toggleSpeakerMuted() {
        _speakerMuted.value = !_speakerMuted.value
        if (_speakerMuted.value) {
            _aiSpeaking.value = false
        }
    }

    fun togglePlusMenu() {
        val next = !_plusMenuExpanded.value
        _plusMenuExpanded.value = next
        if (next) _typePromptVisible.value = false
    }

    fun setPlusMenuExpanded(expanded: Boolean) {
        _plusMenuExpanded.value = expanded
    }

    fun setTypePromptVisible(visible: Boolean) {
        _typePromptVisible.value = visible
        if (visible) _plusMenuExpanded.value = false
    }

    fun setAttachedPhoto(bitmap: Bitmap?) {
        _attachedPhoto.value = bitmap
        if (bitmap != null) {
            _plusMenuExpanded.value = false
            _statusBanner.value = "Photo attached — ask about it or tap Type prompt"
        }
    }

    fun setTemporarilyHiddenForDialog(hidden: Boolean) {
        _temporarilyHiddenForDialog.value = hidden
    }

    fun setStatusBanner(msg: String?) {
        _statusBanner.value = msg
    }

    fun clearLiveSession() {
        _liveMessages.value = emptyList()
        _inputState.value = AiInputState.Idle
        _attachedPhoto.value = null
        _statusBanner.value = null
    }

    fun sendLiveTurn(
        context: Context,
        prompt: String,
        cameraBitmap: Bitmap?,
        screenBitmap: Bitmap?,
        photoBitmap: Bitmap? = _attachedPhoto.value,
        onReplyReady: (String) -> Unit = {}
    ) {
        val clean = prompt.trim().ifBlank {
            when {
                photoBitmap != null -> "Analyze this attached photo and help me."
                cameraBitmap != null && screenBitmap != null -> "Analyze what you see on my live camera and screen."
                cameraBitmap != null -> "Describe what you see through my live camera."
                screenBitmap != null -> "Analyze what is currently visible on my shared screen."
                else -> "Assist me live."
            }
        }
        if (_inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) return

        val appCtx = context.applicationContext
        configureAppCheck(appCtx, null)
        val auth = Firebase.auth
        val user = auth.currentUser
        val uid = user?.uid ?: SmartHomeRepository.GUEST_USER_ID
        val email = user?.email.orEmpty()
        val displayName = user?.displayName ?: _userFirstName.value

        val photoAttachment: List<AttachedAiFile> = photoBitmap?.let { bmp ->
            val bytes = ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.toByteArray()
            }
            listOf(
                AttachedAiFile(
                    id = "live_photo_${System.currentTimeMillis()}",
                    displayName = "Live Photo.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = bytes.size.toLong(),
                    previewLabel = "Live Photo",
                    imageBytes = bytes
                )
            )
        }.orEmpty()

        // Clear one-shot attached photo once queued into this turn
        if (photoBitmap != null && photoBitmap === _attachedPhoto.value) {
            _attachedPhoto.value = null
        }

        _liveMessages.value = _liveMessages.value + AiChatMessage(
            id = "live_u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean,
            modelId = EclipseAiModel.URANIUM.id,
            attachmentLabels = listOfNotNull(
                if (photoBitmap != null) "Photo" else null,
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

                val walletStore = EncryptedWalletStore.getInstance(appCtx)
                val resolvedEmail = email.trim().ifBlank {
                    user?.providerData?.firstNotNullOfOrNull { info ->
                        info.email?.trim()?.takeIf { it.isNotBlank() }
                    }.orEmpty()
                }
                val wallet = walletStore.loadForUser(uid, resolvedEmail, user?.isEmailVerified ?: false)
                val activeModel = resolveLiveModel(wallet.isFullPremium)
                if (activeModel == EclipseAiModel.LIVE_5_5) {
                    _live55State.value = EclipseLive55State.Thinking()
                }

                val res = assistant.sendUserMessage(
                    aiModel = activeModel,
                    userMessage = clean,
                    creationMode = null,
                    disabledSkills = _disabledSkills.value,
                    attachments = photoAttachment,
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
                            if (activeModel == EclipseAiModel.LIVE_5_5) {
                                _live55State.value = EclipseLive55State.Thinking(partial)
                            }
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
                if (activeModel == EclipseAiModel.LIVE_5_5) {
                    _live55State.value = EclipseLive55State.Idle
                }
                onReplyReady(res.replyText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Eclipse AI Live request failed."
                val currentModelId = _liveModelConfig.value.reasoningModel
                val suggested = if (EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                    EclipseLiveAudioCodec.suggestedFallbackFor(currentModelId)
                } else null
                _live55State.value = EclipseLive55State.Error(
                    message = msg,
                    modelId = currentModelId,
                    suggestedFallbackModel = suggested
                )
                _liveMessages.value = _liveMessages.value + AiChatMessage(
                    id = "live_e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = msg,
                    modelId = resolveLiveModel(true).id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(msg)
                _statusBanner.value = msg
            }
        }
    }
}
