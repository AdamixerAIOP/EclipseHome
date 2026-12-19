package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.EclipseAccessibilityService
import com.example.core.EncryptedWalletStore
import com.example.core.FileAttachmentHelper
import com.example.core.TrustedAppChecker
import com.example.data.ai.CanvasArtifact
import com.example.data.ai.GuidedLearningLesson
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.ai.UraniumCreationMode
import com.example.data.local.CachedAiThreadEntity
import com.example.data.local.OfflineCacheDao
import com.example.data.model.AttachedAiFile
import com.example.data.model.AutomationRule
import com.example.data.model.DeepResearchSource
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.Household
import com.example.data.model.SmartDevice
import com.example.data.model.VideoEditorApp
import com.example.data.model.VideoEditorBlueprint
import com.example.data.remote.SmartHomeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val modelId: String = EclipseAiModel.CARBON.id,
    val executedActions: List<String> = emptyList(),
    val attachmentLabels: List<String> = emptyList(),
    val generatedImage: Bitmap? = null,
    val generatedImageFilePath: String? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoFilePath: String? = null,
    val videoTitle: String? = null,
    val videoSpecs: String? = null,
    val videoBlueprint: VideoEditorBlueprint? = null,
    val svgMarkup: String? = null,
    val svgFilePath: String? = null,
    val svgTitle: String? = null,
    val svgRationale: String? = null,
    val svgStyle: String? = null,
    val sourcePrompt: String? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val deepSearchQuery: String? = null,
    val defaultSearchEngineName: String? = null,
    val researchSources: List<DeepResearchSource> = emptyList(),
    val fileArtifacts: List<com.example.data.model.UraniumFileArtifact> = emptyList(),
    val failed: Boolean = false
)

@Serializable
private data class SerializedAiMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val modelId: String = "carbon",
    val executedActions: List<String> = emptyList(),
    val attachmentLabels: List<String> = emptyList(),
    val generatedImageFilePath: String? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoFilePath: String? = null,
    val videoTitle: String? = null,
    val videoSpecs: String? = null,
    val videoBlueprint: VideoEditorBlueprint? = null,
    val svgMarkup: String? = null,
    val svgFilePath: String? = null,
    val svgTitle: String? = null,
    val svgRationale: String? = null,
    val svgStyle: String? = null,
    val sourcePrompt: String? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val defaultSearchEngineName: String? = null,
    val researchSources: List<DeepResearchSource> = emptyList(),
    val fileArtifacts: List<com.example.data.model.UraniumFileArtifact> = emptyList(),
    val failed: Boolean = false
)

sealed interface AiInputState {
    data object Idle : AiInputState
    data object Thinking : AiInputState
    data class Streaming(val partialText: String) : AiInputState
    data class Error(val message: String) : AiInputState
}

class AiAssistantViewModel(
    private val appContext: Context,
    private val assistant: SmartHomeAiAssistant,
    private val walletStore: EncryptedWalletStore,
    private val currentUserId: String = "",
    private val cacheDao: OfflineCacheDao? = null
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val guestStatePrefs = appContext.getSharedPreferences(GUEST_STATE_PREFS, Context.MODE_PRIVATE)
    private val isGuestSession: Boolean = currentUserId == SmartHomeRepository.GUEST_USER_ID

    private val _selectedModel = MutableStateFlow(EclipseAiModel.CARBON)
    val selectedModel: StateFlow<EclipseAiModel> = _selectedModel.asStateFlow()

    private val _creationMode = MutableStateFlow<UraniumCreationMode?>(null)
    val creationMode: StateFlow<UraniumCreationMode?> = _creationMode.asStateFlow()

    private val _svgStylePreset = MutableStateFlow(com.example.data.model.AiSvgStylePreset.ILLUSTRATION)
    val svgStylePreset: StateFlow<com.example.data.model.AiSvgStylePreset> = _svgStylePreset.asStateFlow()

    private val _veoAspectRatio = MutableStateFlow("16:9")
    val veoAspectRatio: StateFlow<String> = _veoAspectRatio.asStateFlow()

    private val _veoResolution = MutableStateFlow("720p")
    val veoResolution: StateFlow<String> = _veoResolution.asStateFlow()

    private val _attachments = MutableStateFlow<List<AttachedAiFile>>(emptyList())
    val attachments: StateFlow<List<AttachedAiFile>> = _attachments.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _inputState = MutableStateFlow<AiInputState>(AiInputState.Idle)
    val inputState: StateFlow<AiInputState> = _inputState.asStateFlow()

    private val _liveReplies = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val liveReplies: StateFlow<List<AiChatMessage>> = _liveReplies.asStateFlow()

    private var activeThreadId: String = loadInitialThreadId()
    private val _activeThreadIdFlow = MutableStateFlow(activeThreadId)
    val activeThreadIdFlow: StateFlow<String> = _activeThreadIdFlow.asStateFlow()

    init {
        if (isGuestSession && cacheDao != null) {
            viewModelScope.launch {
                val restored = cacheDao.getAiThreadById(activeThreadId, currentUserId)
                    ?: cacheDao.getLatestAiThread(currentUserId)
                if (restored != null && _messages.value.isEmpty()) {
                    loadSavedThread(restored)
                }
            }
        }
    }

    suspend fun generateRoutineDeviceActions(
        prompt: String,
        devices: List<com.example.data.model.SmartDevice>,
        isFullPremium: Boolean
    ): Result<List<com.example.data.model.RoutineAction.ControlDevice>> =
        assistant.synthesizeRoutineDeviceActions(
            goalPrompt = prompt,
            devices = devices,
            isFullPremium = isFullPremium
        ).map { it.actions }

    suspend fun generateRoutineConditions(
        prompt: String,
        devices: List<com.example.data.model.SmartDevice>,
        isFullPremium: Boolean
    ): Result<List<com.example.data.model.RoutineCondition>> =
        com.example.data.ai.RoutineAndGiftAiEngine.synthesizeConditions(
            goalPrompt = prompt,
            devices = devices,
            isFullPremium = isFullPremium
        )

    suspend fun generateRoutineActions(
        prompt: String,
        devices: List<com.example.data.model.SmartDevice>,
        existingRoutines: List<com.example.data.model.SmartRoutine>,
        isFullPremium: Boolean
    ): Result<List<com.example.data.model.RoutineAction>> =
        com.example.data.ai.RoutineAndGiftAiEngine.synthesizeActions(
            goalPrompt = prompt,
            devices = devices,
            existingRoutines = existingRoutines,
            isFullPremium = isFullPremium
        )

    suspend fun generateFullRoutine(
        prompt: String,
        devices: List<com.example.data.model.SmartDevice>,
        existingRoutines: List<com.example.data.model.SmartRoutine>,
        isFullPremium: Boolean
    ): Result<com.example.data.model.SmartRoutine> =
        com.example.data.ai.RoutineAndGiftAiEngine.synthesizeFullRoutine(
            goalPrompt = prompt,
            devices = devices,
            existingRoutines = existingRoutines,
            isFullPremium = isFullPremium
        )

    private fun loadInitialThreadId(): String {
        if (isGuestSession) {
            val saved = guestStatePrefs.getString(KEY_GUEST_ACTIVE_THREAD, null)
            if (!saved.isNullOrBlank()) return saved
        }
        return newThreadId()
    }

    private fun saveActiveThreadIdIfGuest(threadId: String) {
        if (isGuestSession) {
            guestStatePrefs.edit().putString(KEY_GUEST_ACTIVE_THREAD, threadId).apply()
        }
    }

    fun selectModel(model: EclipseAiModel) {
        _selectedModel.value = model
        if (model != EclipseAiModel.URANIUM) {
            _creationMode.value = null
        }
        clearError()
    }

    fun selectCreationMode(mode: UraniumCreationMode?) {
        _creationMode.value = mode
    }

    fun selectSvgStylePreset(style: com.example.data.model.AiSvgStylePreset) {
        _svgStylePreset.value = style
    }

    fun selectVeoAspectRatio(aspectRatio: String) {
        _veoAspectRatio.value = if (aspectRatio == "9:16") "9:16" else "16:9"
    }

    fun selectVeoResolution(resolution: String) {
        _veoResolution.value = if (resolution == "1080p") "1080p" else "720p"
    }

    fun startNewChat() {
        assistant.resetSession()
        _messages.value = emptyList()
        _attachments.value = emptyList()
        _inputState.value = AiInputState.Idle
        activeThreadId = newThreadId()
        _activeThreadIdFlow.value = activeThreadId
        saveActiveThreadIdIfGuest(activeThreadId)
    }

    fun onThreadDeleted(threadId: String) {
        if (activeThreadId == threadId) {
            startNewChat()
        }
    }

    fun loadSavedThread(entity: CachedAiThreadEntity) {
        assistant.resetSession()
        activeThreadId = entity.id
        _activeThreadIdFlow.value = activeThreadId
        saveActiveThreadIdIfGuest(activeThreadId)
        val restoredModel = EclipseAiModel.fromId(entity.modelId)
        _selectedModel.value = if (walletStore.walletState.value.canAccessModel(restoredModel)) {
            restoredModel
        } else {
            EclipseAiModel.CARBON
        }
        _inputState.value = AiInputState.Idle
        viewModelScope.launch {
            val loadedMessages = withContext(Dispatchers.IO) {
                val parsed = runCatching {
                    json.decodeFromString(
                        ListSerializer(SerializedAiMessage.serializer()),
                        entity.messagesJson
                    )
                }.getOrDefault(emptyList())
                parsed.map { item ->
                    val loadedBitmap = item.generatedImageFilePath?.let { path ->
                        decodeSampledBitmap(path, maxDim = 1024)
                    }
                    AiChatMessage(
                        id = item.id,
                        fromUser = item.fromUser,
                        text = item.text,
                        modelId = item.modelId,
                        executedActions = item.executedActions,
                        attachmentLabels = item.attachmentLabels,
                        generatedImage = loadedBitmap,
                        generatedImageFilePath = item.generatedImageFilePath,
                        audioFilePath = item.audioFilePath,
                        audioTitle = item.audioTitle,
                        audioMetadata = item.audioMetadata,
                        audioLyricsOrScore = item.audioLyricsOrScore,
                        videoFilePath = item.videoFilePath,
                        videoTitle = item.videoTitle,
                        videoSpecs = item.videoSpecs,
                        videoBlueprint = item.videoBlueprint,
                        svgMarkup = item.svgMarkup,
                        svgFilePath = item.svgFilePath,
                        svgTitle = item.svgTitle,
                        svgRationale = item.svgRationale,
                        svgStyle = item.svgStyle,
                        sourcePrompt = item.sourcePrompt,
                        canvasArtifact = item.canvasArtifact,
                        guidedLesson = item.guidedLesson,
                        defaultSearchEngineName = item.defaultSearchEngineName,
                        researchSources = item.researchSources,
                        fileArtifacts = item.fileArtifacts,
                        failed = item.failed
                    )
                }
            }
            if (activeThreadId == entity.id) {
                _messages.value = loadedMessages
            }
        }
    }

    private fun decodeSampledBitmap(path: String, maxDim: Int): Bitmap? {
        val file = java.io.File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            android.graphics.BitmapFactory.decodeFile(
                path,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }.getOrNull()
    }

    fun attachFile(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = FileAttachmentHelper.loadUriAttachment(appContext, uri)
            res.fold(
                onSuccess = { file ->
                    val maxCap = if (_selectedModel.value == EclipseAiModel.URANIUM && walletStore.walletState.value.isFullPremium) {
                        FileAttachmentHelper.MAX_URANIUM_MULTI_FILES
                    } else {
                        5
                    }
                    _attachments.value = (_attachments.value + file).take(maxCap)
                },
                onFailure = { err ->
                    onError(err.localizedMessage ?: "Could not read file")
                }
            )
        }
    }

    fun attachMultipleFiles(uris: List<Uri>, onWarning: (String) -> Unit) {
        if (uris.isEmpty()) return
        val maxCap = if (_selectedModel.value == EclipseAiModel.URANIUM && walletStore.walletState.value.isFullPremium) {
            FileAttachmentHelper.MAX_URANIUM_MULTI_FILES
        } else {
            5
        }
        val remainingSlots = (maxCap - _attachments.value.size).coerceAtLeast(0)
        if (remainingSlots <= 0) {
            onWarning("Attachment limit ($maxCap files) reached. Remove a file to add more.")
            return
        }
        viewModelScope.launch {
            val res = FileAttachmentHelper.loadMultipleUriAttachments(
                context = appContext,
                uris = uris,
                maxFiles = remainingSlots
            )
            if (res.loaded.isNotEmpty()) {
                _attachments.value = (_attachments.value + res.loaded).take(maxCap)
            }
            if (res.warnings.isNotEmpty()) {
                onWarning(res.warnings.joinToString(" "))
            }
        }
    }

    fun attachFileArtifactForEdit(artifact: com.example.data.model.UraniumFileArtifact) {
        _creationMode.value = UraniumCreationMode.FILE_STUDIO
        val contextText = com.example.core.UraniumFileEngine.buildAiContextBlock(artifact)
        val attached = AttachedAiFile(
            id = "edit_${UUID.randomUUID().toString().take(8)}",
            displayName = artifact.fileName,
            mimeType = artifact.mimeType,
            sizeBytes = artifact.sizeBytes,
            previewLabel = "${artifact.fileName} • ${artifact.displaySize}",
            extractedText = contextText,
            cachedFilePath = artifact.filePath,
            fileArtifact = artifact
        )
        val existing = _attachments.value.filterNot { it.fileArtifact?.id == artifact.id }
        _attachments.value = (existing + attached).take(FileAttachmentHelper.MAX_URANIUM_MULTI_FILES)
    }

    fun updateFileArtifactText(
        messageId: String?,
        artifact: com.example.data.model.UraniumFileArtifact,
        newText: String,
        onPersistThreadIfPremium: (threadId: String, title: String, modelId: String, preview: String, json: String) -> Unit = { _, _, _, _, _ -> },
        onResult: (Result<com.example.data.model.UraniumFileArtifact>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                com.example.core.UraniumFileEngine.updateTextArtifactContent(artifact, newText)
            }
            res.onSuccess { updated ->
                if (messageId != null) {
                    val updatedList = _messages.value.map { msg ->
                        if (msg.id == messageId) {
                            msg.copy(
                                fileArtifacts = msg.fileArtifacts.map { item ->
                                    if (item.id == artifact.id) updated else item
                                }
                            )
                        } else msg
                    }
                    _messages.value = updatedList
                    val encoded = encodeMessages(updatedList)
                    val title = updatedList.firstOrNull { it.fromUser }?.text?.take(48) ?: "File Studio"
                    persistGuestThreadDirectlyIfNeeded(title, _selectedModel.value.id, "Edited ${updated.fileName}", encoded)
                    onPersistThreadIfPremium(activeThreadId, title, _selectedModel.value.id, "Edited ${updated.fileName}", encoded)
                } else {
                    _attachments.value = _attachments.value.map { att ->
                        if (att.fileArtifact?.id == artifact.id) {
                            att.copy(
                                sizeBytes = updated.sizeBytes,
                                previewLabel = "${updated.fileName} • ${updated.displaySize}",
                                extractedText = com.example.core.UraniumFileEngine.buildAiContextBlock(updated),
                                fileArtifact = updated
                            )
                        } else att
                    }
                }
            }
            onResult(res)
        }
    }

    fun attachCameraBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.Default) {
                val out = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                val bytes = out.toByteArray()
                AttachedAiFile(
                    id = UUID.randomUUID().toString(),
                    displayName = "Camera Capture.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = bytes.size.toLong(),
                    previewLabel = "Camera Photo • ${bytes.size / 1024}KB",
                    imageBytes = bytes
                )
            }
            _attachments.value = (_attachments.value + file).take(5)
        }
    }

    fun attachEditedBitmap(bitmap: Bitmap, label: String = "Portal Edited Photo.jpg") {
        viewModelScope.launch {
            val file = withContext(Dispatchers.Default) {
                val out = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                val bytes = out.toByteArray()
                AttachedAiFile(
                    id = UUID.randomUUID().toString(),
                    displayName = label,
                    mimeType = "image/jpeg",
                    sizeBytes = bytes.size.toLong(),
                    previewLabel = "Edited Photo • ${bytes.size / 1024}KB",
                    imageBytes = bytes
                )
            }
            _attachments.value = (_attachments.value + file).take(5)
        }
    }

    fun attachAudioFile(audioFile: java.io.File, displayName: String = "Wave Recording.m4a", mimeType: String = "audio/mp4") {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val bytes = runCatching { audioFile.readBytes() }.getOrNull() ?: return@withContext null
                AttachedAiFile(
                    id = UUID.randomUUID().toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = bytes.size.toLong(),
                    previewLabel = "Audio Clip • ${(bytes.size / 1024).coerceAtLeast(1)}KB",
                    audioBytes = bytes.take(16 * 1024 * 1024).toByteArray()
                )
            } ?: return@launch
            _attachments.value = (_attachments.value + file).take(5)
        }
    }

    fun removeAttachment(id: String) {
        _attachments.value = _attachments.value.filterNot { it.id == id }
    }

    fun isModelLocked(model: EclipseAiModel, isPremium: Boolean, freeTokensRemaining: Int): Boolean {
        val wallet = walletStore.walletState.value
        val effectiveFull = isPremium || wallet.isFullPremium
        if (effectiveFull) return false
        if (!wallet.canAccessModel(model)) return true
        val effRem = wallet.effectiveRemainingFor(model)
        if (effRem != null && effRem <= 0L) return true
        if (model.usesSharedFreePool && freeTokensRemaining <= 0) return true
        return false
    }

    fun lockReason(model: EclipseAiModel, isPremium: Boolean, freeTokensRemaining: Int): String? {
        val wallet = walletStore.walletState.value
        val effectiveFull = isPremium || wallet.isFullPremium
        if (effectiveFull) return null
        val effRem = wallet.effectiveRemainingFor(model)
        val poolCap = wallet.sharedPoolCap
        return when {
            !wallet.canAccessModel(model) -> {
                if (model.minimumTier == com.example.data.model.EclipseTier.PREMIUM_FULL) {
                    "Full EclipseHome Premium (500 coins, or 250 coins from Premium-Lite) is required to unlock ${model.displayName}."
                } else {
                    "EclipseHome Premium-Lite (250 coins or 183-day streak) or Full Premium is needed to unlock ${model.displayName}."
                }
            }
            model.isCreativeLiteModel && effRem != null && effRem <= 0L ->
                "${model.displayName} stopped: Premium-Lite cap of 1,000,000 tokens reached. Upgrade to Full Premium for unlimited access."
            model.usesSharedFreePool && (freeTokensRemaining <= 0 || (effRem != null && effRem <= 0L)) ->
                "${model.displayName} stopped: token limit reached (1 token = 1 letter). Resets hourly to $poolCap tokens, or upgrade to Premium."
            else -> null
        }
    }

    fun sendMessage(
        prompt: String,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        disabledSkills: Set<String> = emptySet(),
        isPremium: Boolean,
        onNeedUpgrade: () -> Unit,
        onNeedAccessibility: () -> Unit,
        onTokensConsumed: () -> Unit,
        onPersistThreadIfPremium: (threadId: String, title: String, modelId: String, preview: String, json: String) -> Unit,
        onRecordActivityIfPremium: (category: String, title: String, details: String) -> Unit
    ) {
        val currentAttachments = _attachments.value
        val typedPrompt = prompt.trim()
        val clean = typedPrompt.ifBlank {
            if (currentAttachments.isNotEmpty()) "Analyze the attached file(s)." else ""
        }
        if (clean.isEmpty() || _inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) {
            return
        }

        val model = _selectedModel.value
        val wallet = walletStore.walletState.value
        val effectivePremium = isPremium || wallet.isFullPremium
        if (!wallet.canAccessModel(model) && !effectivePremium) {
            onNeedUpgrade()
            return
        }

        val typedTokens = EclipsePlanLimits.countLetterTokens(
            text = typedPrompt,
            attachmentCount = currentAttachments.size
        )
        var reservedTokens = 0
        if (!effectivePremium && model != EclipseAiModel.CARBON) {
            val reservation = walletStore.tryReserveTokensForModel(model, typedTokens)
            if (reservation.isFailure) {
                val reason = reservation.exceptionOrNull()?.localizedMessage
                    ?: "${model.displayName} stopped: token limit reached."
                _inputState.value = AiInputState.Error(reason)
                return
            }
            reservedTokens = typedTokens
            onTokensConsumed()
        }

        val attachmentLabels = currentAttachments.map { it.previewLabel }
        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean,
            modelId = model.id,
            attachmentLabels = attachmentLabels
        )
        _messages.value = _messages.value + userMsg
        _attachments.value = emptyList()
        _inputState.value = AiInputState.Thinking

        val activeCreationMode = if (model == EclipseAiModel.URANIUM && (wallet.isFullPremium || isPremium)) _creationMode.value else null

        viewModelScope.launch {
            try {
                val result = assistant.sendUserMessage(
                    aiModel = model,
                    userMessage = clean,
                    creationMode = activeCreationMode,
                    svgStylePreset = _svgStylePreset.value,
                    veoAspectRatio = _veoAspectRatio.value,
                    veoResolution = _veoResolution.value,
                    disabledSkills = disabledSkills,
                    attachments = currentAttachments,
                    household = household,
                    devices = devices,
                    sensors = sensors,
                    routines = routines,
                    rules = rules,
                    onStreamingText = { partial ->
                        if (partial.isBlank()) {
                            _inputState.value = AiInputState.Thinking
                        } else {
                            _inputState.value = AiInputState.Streaming(partial)
                        }
                    }
                )

                val botMsg = AiChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = result.replyText,
                    modelId = model.id,
                    executedActions = result.executedActions,
                    generatedImage = result.generatedImage,
                    generatedImageFilePath = result.generatedImageFilePath,
                    audioFilePath = result.audioFilePath,
                    audioTitle = result.audioTitle,
                    audioMetadata = result.audioMetadata,
                    audioLyricsOrScore = result.audioLyricsOrScore,
                    videoFilePath = result.videoFilePath,
                    videoTitle = result.videoTitle,
                    videoSpecs = result.videoSpecs,
                    videoBlueprint = result.videoBlueprint,
                    svgMarkup = result.svgMarkup,
                    svgFilePath = result.svgFilePath,
                    svgTitle = result.svgTitle,
                    svgRationale = result.svgRationale,
                    svgStyle = result.svgStyle,
                    sourcePrompt = clean,
                    canvasArtifact = result.canvasArtifact,
                    guidedLesson = result.guidedLesson,
                    deepSearchQuery = result.deepSearchQuery,
                    defaultSearchEngineName = result.defaultSearchEngineName,
                    researchSources = result.researchSources,
                    fileArtifacts = result.fileArtifacts
                )
                val updatedMessages = _messages.value + botMsg
                _messages.value = updatedMessages
                _inputState.value = AiInputState.Idle

                val canSaveHistory = true
                if (canSaveHistory) {
                    val threadTitle = updatedMessages.firstOrNull { it.fromUser }?.text?.take(48) ?: model.displayName
                    val encoded = encodeMessages(updatedMessages)
                    saveActiveThreadIdIfGuest(activeThreadId)
                    persistGuestThreadDirectlyIfNeeded(
                        title = threadTitle,
                        modelId = model.id,
                        preview = result.replyText.take(140),
                        messagesJson = encoded
                    )
                    onPersistThreadIfPremium(
                        activeThreadId,
                        threadTitle,
                        model.id,
                        result.replyText.take(140),
                        encoded
                    )
                    if (wallet.hasPremiumLiteOrFull || effectivePremium) {
                        onRecordActivityIfPremium(
                            "AI_${model.shortTitle.uppercase()}",
                            "${model.displayName}: ${threadTitle.take(40)}",
                            result.executedActions.joinToString("; ").ifBlank { result.replyText.take(140) }
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    onTokensConsumed()
                }
                Log.e(TAG, "AI generation timed out", e)
                val errText = "Request timed out. Your $reservedTokens tokens were restored. Please try again."
                _messages.value = _messages.value + AiChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = errText,
                    modelId = model.id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(errText)
            } catch (e: CancellationException) {
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    onTokensConsumed()
                }
                throw e
            } catch (e: Exception) {
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    onTokensConsumed()
                }
                Log.e(TAG, "AI generation failed", e)
                val errText = e.localizedMessage ?: "AI Assistant request failed."
                _messages.value = _messages.value + AiChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = errText,
                    modelId = model.id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(errText)
            }
        }
    }

    fun sendLiveTurn(
        prompt: String,
        cameraBitmap: Bitmap?,
        screenBitmap: Bitmap?,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        disabledSkills: Set<String> = emptySet(),
        onReplyReady: (String) -> Unit
    ) {
        val clean = prompt.trim().ifBlank {
            when {
                cameraBitmap != null && screenBitmap != null -> "Analyze what you see on my live camera and screen."
                cameraBitmap != null -> "Describe what you see through my live camera."
                screenBitmap != null -> "Analyze what is currently visible on my shared screen."
                else -> "Assist me live."
            }
        }
        val userEntry = AiChatMessage(
            id = "live_u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean,
            modelId = EclipseAiModel.URANIUM.id,
            attachmentLabels = listOfNotNull(
                if (cameraBitmap != null) "Camera Frame" else null,
                if (screenBitmap != null) "Shared Screen" else null
            )
        )
        _liveReplies.value = _liveReplies.value + userEntry
        _inputState.value = AiInputState.Thinking

        viewModelScope.launch {
            try {
                val res = assistant.sendUserMessage(
                    aiModel = EclipseAiModel.URANIUM,
                    userMessage = clean,
                    creationMode = null,
                    disabledSkills = disabledSkills,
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
                val reply = AiChatMessage(
                    id = "live_a_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = res.replyText,
                    modelId = EclipseAiModel.URANIUM.id,
                    executedActions = res.executedActions
                )
                _liveReplies.value = _liveReplies.value + reply
                _inputState.value = AiInputState.Idle
                onReplyReady(res.replyText)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Eclipse AI Live request failed."
                _liveReplies.value = _liveReplies.value + AiChatMessage(
                    id = "live_e_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = msg,
                    modelId = EclipseAiModel.URANIUM.id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(msg)
            }
        }
    }

    fun clearError() {
        if (_inputState.value is AiInputState.Error) {
            _inputState.value = AiInputState.Idle
        }
    }

    fun refineAiSvgMessage(
        sourcePrompt: String,
        currentSvgMarkup: String,
        instruction: String,
        stylePreset: com.example.data.model.AiSvgStylePreset,
        transparentBackground: Boolean = false,
        onPersistThreadIfPremium: (threadId: String, title: String, modelId: String, preview: String, json: String) -> Unit = { _, _, _, _, _ -> }
    ) {
        if (instruction.isBlank() || _inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) {
            return
        }
        val model = _selectedModel.value
        val userEntry = AiChatMessage(
            id = "u_ref_${System.currentTimeMillis()}",
            fromUser = true,
            text = "Refine SVG: $instruction",
            modelId = model.id
        )
        _messages.value = _messages.value + userEntry
        _inputState.value = AiInputState.Thinking

        viewModelScope.launch {
            try {
                val res = assistant.refineAiSvg(
                    originalPrompt = sourcePrompt,
                    currentSvgMarkup = currentSvgMarkup,
                    instruction = instruction,
                    stylePreset = stylePreset,
                    transparentBackground = transparentBackground,
                    onStreamingText = { partial ->
                        if (partial.isNotBlank()) _inputState.value = AiInputState.Streaming(partial)
                    }
                )
                val botMsg = AiChatMessage(
                    id = "a_svg_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = res.replyText,
                    modelId = model.id,
                    executedActions = res.executedActions,
                    generatedImage = res.generatedImage,
                    generatedImageFilePath = res.generatedImageFilePath,
                    svgMarkup = res.svgMarkup,
                    svgFilePath = res.svgFilePath,
                    svgTitle = res.svgTitle,
                    svgRationale = res.svgRationale,
                    svgStyle = res.svgStyle,
                    sourcePrompt = sourcePrompt
                )
                val updated = _messages.value + botMsg
                _messages.value = updated
                _inputState.value = AiInputState.Idle
                val encoded = encodeMessages(updated)
                val threadTitle = updated.firstOrNull { it.fromUser }?.text?.take(48) ?: model.displayName
                persistGuestThreadDirectlyIfNeeded(threadTitle, model.id, res.replyText.take(140), encoded)
                onPersistThreadIfPremium(activeThreadId, threadTitle, model.id, res.replyText.take(140), encoded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "SVG refinement failed."
                _messages.value = _messages.value + AiChatMessage(
                    id = "e_svg_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = msg,
                    modelId = model.id,
                    failed = true
                )
                _inputState.value = AiInputState.Error(msg)
            }
        }
    }

    fun regenerateVeoVideoMessage(
        messageId: String,
        sourcePrompt: String,
        aspectRatio: String,
        resolution: String,
        onPersistThreadIfPremium: (threadId: String, title: String, modelId: String, preview: String, json: String) -> Unit = { _, _, _, _, _ -> }
    ) {
        if (_inputState.value is AiInputState.Thinking || _inputState.value is AiInputState.Streaming) {
            return
        }
        _veoAspectRatio.value = if (aspectRatio == "9:16") "9:16" else "16:9"
        _veoResolution.value = if (resolution == "1080p") "1080p" else "720p"
        _inputState.value = AiInputState.Streaming("Re-rendering Veo 3.1 MP4 ($resolution • $aspectRatio)…")

        viewModelScope.launch {
            try {
                val res = assistant.regenerateVeoVideo(
                    prompt = sourcePrompt,
                    aspectRatio = _veoAspectRatio.value,
                    resolution = _veoResolution.value,
                    onStreamingText = { partial ->
                        if (partial.isNotBlank()) _inputState.value = AiInputState.Streaming(partial)
                    }
                )
                val updated = _messages.value.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(
                            text = res.replyText,
                            executedActions = res.executedActions,
                            videoFilePath = res.videoFilePath,
                            videoTitle = res.videoTitle,
                            videoSpecs = res.videoSpecs,
                            videoBlueprint = res.videoBlueprint
                        )
                    } else {
                        msg
                    }
                }
                _messages.value = updated
                _inputState.value = AiInputState.Idle
                val encoded = encodeMessages(updated)
                val threadTitle = updated.firstOrNull { it.fromUser }?.text?.take(48) ?: "Veo 3.1 Clip"
                persistGuestThreadDirectlyIfNeeded(threadTitle, EclipseAiModel.URANIUM.id, res.replyText.take(140), encoded)
                onPersistThreadIfPremium(activeThreadId, threadTitle, EclipseAiModel.URANIUM.id, res.replyText.take(140), encoded)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Veo re-render failed."
                _inputState.value = AiInputState.Error(msg)
            }
        }
    }

    private fun encodeMessages(list: List<AiChatMessage>): String {
        val compact = list.takeLast(30).map {
            SerializedAiMessage(
                id = it.id,
                fromUser = it.fromUser,
                text = it.text.take(1500),
                modelId = it.modelId,
                executedActions = it.executedActions,
                attachmentLabels = it.attachmentLabels,
                generatedImageFilePath = it.generatedImageFilePath,
                audioFilePath = it.audioFilePath,
                audioTitle = it.audioTitle,
                audioMetadata = it.audioMetadata,
                audioLyricsOrScore = it.audioLyricsOrScore?.take(1000),
                videoFilePath = it.videoFilePath,
                videoTitle = it.videoTitle,
                videoSpecs = it.videoSpecs,
                videoBlueprint = it.videoBlueprint,
                svgMarkup = it.svgMarkup,
                svgFilePath = it.svgFilePath,
                svgTitle = it.svgTitle,
                svgRationale = it.svgRationale,
                svgStyle = it.svgStyle,
                sourcePrompt = it.sourcePrompt,
                canvasArtifact = it.canvasArtifact,
                guidedLesson = it.guidedLesson,
                defaultSearchEngineName = it.defaultSearchEngineName,
                researchSources = it.researchSources.take(6),
                fileArtifacts = it.fileArtifacts.take(6).map { fa ->
                    fa.copy(
                        textPreview = fa.textPreview?.take(6000),
                        archiveEntries = fa.archiveEntries.take(60),
                        hexPreview = fa.hexPreview.take(800),
                        printableStrings = fa.printableStrings.take(24)
                    )
                },
                failed = it.failed
            )
        }
        return json.encodeToString(ListSerializer(SerializedAiMessage.serializer()), compact)
    }

    private suspend fun persistGuestThreadDirectlyIfNeeded(
        title: String,
        modelId: String,
        preview: String,
        messagesJson: String
    ) {
        if (!isGuestSession || cacheDao == null) return
        cacheDao.upsertAiThread(
            CachedAiThreadEntity(
                id = activeThreadId,
                userId = currentUserId,
                title = title.trim().ifBlank { "Eclipse AI Chat" }.take(80),
                modelId = modelId.take(24),
                previewText = preview.trim().take(180),
                messagesJson = messagesJson.take(45_000),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        cacheDao.trimAiThreads(currentUserId, EclipsePlanLimits.LITE_MAX_SAVED_HISTORY)
    }

    fun openVideoEditor(app: VideoEditorApp) {
        TrustedAppChecker.openVideoEditor(appContext, app)
    }

    private fun newThreadId(): String = "th_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    private companion object {
        const val TAG = "AiAssistantVM"
        const val GUEST_STATE_PREFS = "eclipse_ai_guest_state_v1"
        const val KEY_GUEST_ACTIVE_THREAD = "guest_active_thread_id"
    }
}
