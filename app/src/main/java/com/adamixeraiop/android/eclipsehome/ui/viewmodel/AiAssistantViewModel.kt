package com.adamixeraiop.android.eclipsehome.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adamixeraiop.android.eclipsehome.core.EclipseAccessibilityService
import com.adamixeraiop.android.eclipsehome.core.EncryptedHpsThread
import com.adamixeraiop.android.eclipsehome.core.EncryptedHpsVaultStore
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.FileMalwareScanReport
import com.adamixeraiop.android.eclipsehome.core.HpsFileMalwareInspector
import com.adamixeraiop.android.eclipsehome.core.PhishingScanResult
import com.adamixeraiop.android.eclipsehome.core.SecurityAuditReport
import com.adamixeraiop.android.eclipsehome.core.FileAttachmentHelper
import com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker
import com.adamixeraiop.android.eclipsehome.data.ai.CanvasArtifact
import com.adamixeraiop.android.eclipsehome.data.ai.GuidedLearningLesson
import com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumCreationMode
import com.adamixeraiop.android.eclipsehome.data.local.CachedAiThreadEntity
import com.adamixeraiop.android.eclipsehome.data.local.OfflineCacheDao
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.DeepResearchSource
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.Household
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.VideoEditorApp
import com.adamixeraiop.android.eclipsehome.data.model.VideoEditorBlueprint
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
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
    val fileArtifacts: List<com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact> = emptyList(),
    val securityAuditReport: SecurityAuditReport? = null,
    val phishingScanResult: PhishingScanResult? = null,
    val fileMalwareReport: FileMalwareScanReport? = null,
    val planQuestions: com.adamixeraiop.android.eclipsehome.data.model.AiPlanQuestionsPayload? = null,
    val planBlueprint: com.adamixeraiop.android.eclipsehome.data.model.AiPlanBlueprintPayload? = null,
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
    val fileArtifacts: List<com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact> = emptyList(),
    val securityAuditReport: SecurityAuditReport? = null,
    val phishingScanResult: PhishingScanResult? = null,
    val fileMalwareReport: FileMalwareScanReport? = null,
    val planQuestions: com.adamixeraiop.android.eclipsehome.data.model.AiPlanQuestionsPayload? = null,
    val planBlueprint: com.adamixeraiop.android.eclipsehome.data.model.AiPlanBlueprintPayload? = null,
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

    private val _thinkingLevel = MutableStateFlow(EclipseThinkingLevel.MED)
    val thinkingLevel: StateFlow<EclipseThinkingLevel> = _thinkingLevel.asStateFlow()

    private val _workMode = MutableStateFlow(com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.DEFAULT)
    val workMode: StateFlow<com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode> = _workMode.asStateFlow()

    private val _svgStylePreset = MutableStateFlow(com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ILLUSTRATION)
    val svgStylePreset: StateFlow<com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset> = _svgStylePreset.asStateFlow()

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

    private val _quotaReachedEvent = MutableStateFlow<com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState?>(null)
    val quotaReachedEvent: StateFlow<com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState?> = _quotaReachedEvent.asStateFlow()

    fun consumeQuotaReachedEvent() {
        _quotaReachedEvent.value = null
    }

    private val hpsVaultStore = EncryptedHpsVaultStore(appContext)
    private val _isHpsGhostModeEnabled = MutableStateFlow(false)
    val isHpsGhostModeEnabled: StateFlow<Boolean> = _isHpsGhostModeEnabled.asStateFlow()

    private val _hpsVaultThreads = MutableStateFlow<List<EncryptedHpsThread>>(
        runCatching { hpsVaultStore.listThreads(currentUserId) }.getOrDefault(emptyList())
    )
    val hpsVaultThreads: StateFlow<List<EncryptedHpsThread>> = _hpsVaultThreads.asStateFlow()

    private val _isHpsScanning = MutableStateFlow(false)
    val isHpsScanning: StateFlow<Boolean> = _isHpsScanning.asStateFlow()

    private var activeThreadId: String = loadInitialThreadId()
    private val _activeThreadIdFlow = MutableStateFlow(activeThreadId)
    val activeThreadIdFlow: StateFlow<String> = _activeThreadIdFlow.asStateFlow()

    init {
        if (isGuestSession && cacheDao != null) {
            viewModelScope.launch {
                val restored = cacheDao.getAiThreadById(activeThreadId, currentUserId)
                    ?: cacheDao.getLatestAiThread(currentUserId)
                if (restored != null && _messages.value.isEmpty()) {
                    loadSavedThread(restored, preserveSelectedModel = true)
                }
            }
        }
    }

    suspend fun generateRoutineDeviceActions(
        prompt: String,
        devices: List<com.adamixeraiop.android.eclipsehome.data.model.SmartDevice>,
        isFullPremium: Boolean
    ): Result<List<com.adamixeraiop.android.eclipsehome.data.model.RoutineAction.ControlDevice>> =
        assistant.synthesizeRoutineDeviceActions(
            goalPrompt = prompt,
            devices = devices,
            isFullPremium = isFullPremium
        ).map { it.actions }

    suspend fun generateRoutineConditions(
        prompt: String,
        devices: List<com.adamixeraiop.android.eclipsehome.data.model.SmartDevice>,
        isFullPremium: Boolean
    ): Result<List<com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition>> =
        com.adamixeraiop.android.eclipsehome.data.ai.RoutineAndGiftAiEngine.synthesizeConditions(
            goalPrompt = prompt,
            devices = devices,
            isFullPremium = isFullPremium
        )

    suspend fun generateRoutineActions(
        prompt: String,
        devices: List<com.adamixeraiop.android.eclipsehome.data.model.SmartDevice>,
        existingRoutines: List<com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine>,
        isFullPremium: Boolean
    ): Result<List<com.adamixeraiop.android.eclipsehome.data.model.RoutineAction>> =
        com.adamixeraiop.android.eclipsehome.data.ai.RoutineAndGiftAiEngine.synthesizeActions(
            goalPrompt = prompt,
            devices = devices,
            existingRoutines = existingRoutines,
            isFullPremium = isFullPremium
        )

    suspend fun generateFullRoutine(
        prompt: String,
        devices: List<com.adamixeraiop.android.eclipsehome.data.model.SmartDevice>,
        existingRoutines: List<com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine>,
        isFullPremium: Boolean
    ): Result<com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine> =
        com.adamixeraiop.android.eclipsehome.data.ai.RoutineAndGiftAiEngine.synthesizeFullRoutine(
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
        val previous = _selectedModel.value
        if (previous == EclipseAiModel.HPS_4_5 && model != EclipseAiModel.HPS_4_5 && _isHpsGhostModeEnabled.value) {
            clearHpsGhostSession()
        }
        if (model == EclipseAiModel.HPS_4_5 && previous != EclipseAiModel.HPS_4_5) {
            _messages.value = emptyList()
            assistant.resetSession(EclipseAiModel.HPS_4_5.id)
            activeThreadId = newThreadId()
            _activeThreadIdFlow.value = activeThreadId
            refreshHpsVault()
        } else if (previous == EclipseAiModel.HPS_4_5 && model != EclipseAiModel.HPS_4_5) {
            _messages.value = emptyList()
            activeThreadId = newThreadId()
            _activeThreadIdFlow.value = activeThreadId
        }
        _selectedModel.value = model
        if (model != EclipseAiModel.URANIUM && _creationMode.value == UraniumCreationMode.VEO_VIDEO) {
            _creationMode.value = null
        }
        clearError()
    }

    fun selectThinkingLevel(level: EclipseThinkingLevel) {
        _thinkingLevel.value = level
    }

    fun selectWorkMode(mode: com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode) {
        _workMode.value = mode
    }

    fun refreshHpsVault() {
        viewModelScope.launch(Dispatchers.IO) {
            _hpsVaultThreads.value = runCatching { hpsVaultStore.listThreads(currentUserId) }.getOrDefault(emptyList())
        }
    }

    fun clearHpsGhostSession() {
        _isHpsGhostModeEnabled.value = false
        assistant.resetSession(EclipseAiModel.HPS_4_5.id)
        _messages.value = emptyList()
        _attachments.value = emptyList()
        activeThreadId = newThreadId()
        _activeThreadIdFlow.value = activeThreadId
    }

    fun toggleHpsGhostMode() {
        val next = !_isHpsGhostModeEnabled.value
        assistant.resetSession(EclipseAiModel.HPS_4_5.id)
        _messages.value = emptyList()
        _attachments.value = emptyList()
        _inputState.value = AiInputState.Idle
        activeThreadId = newThreadId()
        _activeThreadIdFlow.value = activeThreadId
        _isHpsGhostModeEnabled.value = next
    }

    fun loadHpsVaultThread(thread: EncryptedHpsThread) {
        _isHpsGhostModeEnabled.value = false
        assistant.resetSession(EclipseAiModel.HPS_4_5.id)
        _selectedModel.value = EclipseAiModel.HPS_4_5
        activeThreadId = thread.id
        _activeThreadIdFlow.value = activeThreadId
        _inputState.value = AiInputState.Idle
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    json.decodeFromString(
                        ListSerializer(SerializedAiMessage.serializer()),
                        thread.messagesJson
                    )
                }.getOrDefault(emptyList()).map { item ->
                    AiChatMessage(
                        id = item.id,
                        fromUser = item.fromUser,
                        text = item.text,
                        modelId = item.modelId,
                        executedActions = item.executedActions,
                        attachmentLabels = item.attachmentLabels,
                        securityAuditReport = item.securityAuditReport,
                        phishingScanResult = item.phishingScanResult,
                        fileMalwareReport = item.fileMalwareReport,
                        failed = item.failed
                    )
                }
            }
            if (activeThreadId == thread.id) {
                _messages.value = loaded
            }
        }
    }

    fun deleteHpsVaultThread(threadId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _hpsVaultThreads.value = runCatching {
                hpsVaultStore.deleteThread(currentUserId, threadId)
            }.getOrDefault(emptyList())
        }
        if (activeThreadId == threadId) {
            startNewChat()
        }
    }

    fun shredHpsVault() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { hpsVaultStore.shredAll(currentUserId) }
            _hpsVaultThreads.value = emptyList()
        }
        if (_selectedModel.value == EclipseAiModel.HPS_4_5) {
            startNewChat()
        }
    }

    fun runHpsHomeAudit(
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        securityMode: com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
    ) {
        if (_isHpsScanning.value) return
        _isHpsScanning.value = true
        _inputState.value = AiInputState.Thinking
        viewModelScope.launch {
            try {
                val report = assistant.runHomeSecurityAuditWithAi(devices, sensors, securityMode)
                val userMsg = AiChatMessage(
                    id = "u_audit_${System.currentTimeMillis()}",
                    fromUser = true,
                    text = "Run a home security audit for locks, cameras, and sensors.",
                    modelId = EclipseAiModel.HPS_4_5.id
                )
                val botMsg = AiChatMessage(
                    id = "a_audit_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = if (report.usedAi) report.summary else "${report.summary} (Offline baseline audit)",
                    modelId = EclipseAiModel.HPS_4_5.id,
                    executedActions = listOf("Security Audit • ${report.score}/100"),
                    securityAuditReport = report
                )
                val updated = _messages.value + userMsg + botMsg
                _messages.value = updated
                _inputState.value = AiInputState.Idle
                persistHpsIfAllowed(updated, "Home Security Audit", report.summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _inputState.value = AiInputState.Error(e.localizedMessage ?: "Home security audit failed.")
            } finally {
                _isHpsScanning.value = false
            }
        }
    }

    fun scanHpsSuspiciousContent(rawContent: String) {
        val clean = rawContent.trim()
        if (clean.isBlank() || _isHpsScanning.value) return
        _isHpsScanning.value = true
        _inputState.value = AiInputState.Thinking
        viewModelScope.launch {
            try {
                val scan = assistant.scanSuspiciousContentWithAi(clean)
                val userMsg = AiChatMessage(
                    id = "u_scan_${System.currentTimeMillis()}",
                    fromUser = true,
                    text = "Scan for phishing/scam:\n${clean.take(400)}",
                    modelId = EclipseAiModel.HPS_4_5.id
                )
                val botMsg = AiChatMessage(
                    id = "a_scan_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = "${scan.verdictTitle}: ${scan.explanation}",
                    modelId = EclipseAiModel.HPS_4_5.id,
                    executedActions = listOf("Phishing Scan • ${scan.riskLevel.label}"),
                    phishingScanResult = scan
                )
                val updated = _messages.value + userMsg + botMsg
                _messages.value = updated
                _inputState.value = AiInputState.Idle
                persistHpsIfAllowed(updated, "Link / Scam Scan", scan.verdictTitle)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _inputState.value = AiInputState.Error(e.localizedMessage ?: "Security scan failed.")
            } finally {
                _isHpsScanning.value = false
            }
        }
    }

    fun inspectHpsPickedFile(uri: Uri) {
        if (_isHpsScanning.value) return
        _isHpsScanning.value = true
        _inputState.value = AiInputState.Streaming("Inspecting file with Play Protect-style scanner…")
        viewModelScope.launch {
            try {
                val localResult = withContext(Dispatchers.IO) {
                    HpsFileMalwareInspector.inspectUri(appContext, uri)
                }
                val baseReport = localResult.getOrElse { err ->
                    _inputState.value = AiInputState.Error(err.localizedMessage ?: "Unable to read file for inspection.")
                    return@launch
                }
                _inputState.value = AiInputState.Streaming("Analyzing ${baseReport.fileName} with H.P.S…")
                val finalReport = assistant.inspectFileForMalwareWithAi(baseReport)
                val userMsg = AiChatMessage(
                    id = "u_file_${System.currentTimeMillis()}",
                    fromUser = true,
                    text = "Inspect file for malware:\n${finalReport.fileName} (${finalReport.displaySize})",
                    modelId = EclipseAiModel.HPS_4_5.id
                )
                val botMsg = AiChatMessage(
                    id = "a_file_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = "${finalReport.verdict.label}: ${finalReport.summary}",
                    modelId = EclipseAiModel.HPS_4_5.id,
                    executedActions = listOf("File Inspector • ${finalReport.verdict.label} (${finalReport.riskScore}/100)"),
                    fileMalwareReport = finalReport
                )
                val updated = _messages.value + userMsg + botMsg
                _messages.value = updated
                _inputState.value = AiInputState.Idle
                persistHpsIfAllowed(updated, "File Scan: ${finalReport.fileName}", finalReport.verdict.label)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _inputState.value = AiInputState.Error(e.localizedMessage ?: "File malware inspection failed.")
            } finally {
                _isHpsScanning.value = false
            }
        }
    }

    fun openBackgroundThreatReport(alert: com.adamixeraiop.android.eclipsehome.core.HpsBackgroundThreatAlert) {
        _selectedModel.value = EclipseAiModel.HPS_4_5
        _inputState.value = AiInputState.Idle
        val alreadyShown = _messages.value.any { it.id == "bg_threat_${alert.id}" }
        if (alreadyShown) return
        val userMsg = AiChatMessage(
            id = "u_bg_${alert.id}",
            fromUser = true,
            text = "Background Guard alert:\n${alert.filePath}",
            modelId = EclipseAiModel.HPS_4_5.id
        )
        val botMsg = AiChatMessage(
            id = "bg_threat_${alert.id}",
            fromUser = false,
            text = "${alert.verdict.label}: ${alert.summary}",
            modelId = EclipseAiModel.HPS_4_5.id,
            executedActions = listOf("Background Guard • ${alert.verdict.label} (${alert.riskScore}/100)"),
            fileMalwareReport = alert.report
        )
        _messages.value = _messages.value + userMsg + botMsg
    }

    fun appendEcoLocalExchange(
        userPrompt: String,
        localReply: String,
        routeLabel: String,
        modelId: String = _selectedModel.value.id
    ) {
        val now = System.currentTimeMillis()
        val userMsg = AiChatMessage(
            id = "eco_u_$now",
            fromUser = true,
            text = userPrompt,
            modelId = modelId
        )
        val botMsg = AiChatMessage(
            id = "eco_a_$now",
            fromUser = false,
            text = localReply,
            modelId = modelId,
            executedActions = listOf(routeLabel)
        )
        _messages.value = _messages.value + userMsg + botMsg
    }

    private fun persistHpsIfAllowed(
        messagesList: List<AiChatMessage>,
        fallbackTitle: String,
        preview: String
    ) {
        if (_isHpsGhostModeEnabled.value) return
        val threadId = activeThreadId
        val title = messagesList.firstOrNull { it.fromUser }?.text?.take(48)?.ifBlank { fallbackTitle } ?: fallbackTitle
        val encoded = encodeMessages(messagesList)
        val entry = EncryptedHpsThread(
            id = threadId,
            title = title,
            preview = preview.take(140),
            updatedAtMillis = System.currentTimeMillis(),
            messagesJson = encoded
        )
        viewModelScope.launch(Dispatchers.IO) {
            _hpsVaultThreads.value = runCatching {
                hpsVaultStore.saveThread(currentUserId, entry)
            }.getOrDefault(_hpsVaultThreads.value)
        }
    }

    fun selectCreationMode(mode: UraniumCreationMode?) {
        if (mode == UraniumCreationMode.VEO_VIDEO && _selectedModel.value != EclipseAiModel.URANIUM) {
            _inputState.value = AiInputState.Error("Veo 3.1 Video Studio is exclusive to Eclipse AI 5 Uranium.")
            return
        }
        _creationMode.value = mode
    }

    fun selectSvgStylePreset(style: com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset) {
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

    fun loadSavedThread(
        entity: CachedAiThreadEntity,
        preserveSelectedModel: Boolean = false
    ): EclipseAiModel {
        assistant.resetSession()
        activeThreadId = entity.id
        _activeThreadIdFlow.value = activeThreadId
        saveActiveThreadIdIfGuest(activeThreadId)
        val restoredModel = EclipseAiModel.fromId(entity.modelId)
        val effectiveModel = if (preserveSelectedModel) {
            _selectedModel.value
        } else if (walletStore.walletState.value.canAccessModel(restoredModel)) {
            restoredModel
        } else {
            EclipseAiModel.CARBON
        }
        _selectedModel.value = effectiveModel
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
        return effectiveModel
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

    fun attachMultipleLocalFiles(files: List<java.io.File>, onWarning: (String) -> Unit) {
        if (files.isEmpty()) return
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
            val res = FileAttachmentHelper.loadMultipleFiles(
                context = appContext,
                files = files,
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

    fun attachFileArtifactForEdit(artifact: com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact) {
        _creationMode.value = UraniumCreationMode.FILE_STUDIO
        val contextText = com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine.buildAiContextBlock(artifact)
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
        artifact: com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact,
        newText: String,
        onPersistThreadIfPremium: (threadId: String, title: String, modelId: String, preview: String, json: String) -> Unit = { _, _, _, _, _ -> },
        onResult: (Result<com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine.updateTextArtifactContent(artifact, newText)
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
                                extractedText = com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine.buildAiContextBlock(updated),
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
        return effRem != null && effRem <= 0L
    }

    fun lockReason(model: EclipseAiModel, isPremium: Boolean, freeTokensRemaining: Int): String? {
        val wallet = walletStore.walletState.value
        val effectiveFull = isPremium || wallet.isFullPremium
        if (effectiveFull) return null
        val effRem = wallet.effectiveRemainingFor(model)
        val modelCap = wallet.capForModel(model)
        return when {
            !wallet.canAccessModel(model) -> {
                val req = EclipsePlanLimits.betaMinimumSubscriptionTierFor(model)
                val delta = com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.upgradeCostCoins(wallet.subscriptionTier, req)
                "${req.label} (${req.coinCost}c, ${delta}c upgrade) is required to unlock ${model.displayName}."
            }
            effRem != null && effRem <= 0L -> {
                val capFmt = EclipsePlanLimits.formatCompactTokenCount(modelCap ?: 0L)
                val windowLabel = wallet.subscriptionTier.resetLabel
                val countdown = wallet.formatResetCountdownFor(model)
                val resetNote = if (countdown.isNotBlank()) {
                    "Resets from 0 to $capFmt in $countdown"
                } else {
                    "Resets from 0 to $capFmt $windowLabel after hitting 0"
                }
                "${model.displayName} stopped: limit of $capFmt tokens reached (1 token = 1 letter). $resetNote, or switch to another model / upgrade."
            }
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

        val activeCreationMode = if (_creationMode.value == UraniumCreationMode.VEO_VIDEO && model != EclipseAiModel.URANIUM) {
            null
        } else {
            _creationMode.value
        }
        val activeThinkingLevel = _thinkingLevel.value
        val skillMultiplier = EclipsePlanLimits.skillTokenMultiplier(
            model = model,
            hasActiveSkill = activeCreationMode != null,
            isCanvasSkill = activeCreationMode == UraniumCreationMode.AUTO_CHAT
        )

        val typedTokens = EclipsePlanLimits.countLetterTokens(
            text = typedPrompt,
            attachmentCount = currentAttachments.size
        )
        val effectiveTokens = EclipsePlanLimits.effectiveTokenCost(
            baseTokens = typedTokens,
            skillMultiplier = skillMultiplier,
            thinkingLevel = activeThinkingLevel
        )
        var reservedTokens = 0
        if (!effectivePremium && model != EclipseAiModel.CARBON) {
            val remBefore = wallet.effectiveRemainingFor(model)
            val reservation = walletStore.tryReserveTokensForModel(model, effectiveTokens)
            if (reservation.isFailure) {
                val latestWallet = walletStore.walletState.value
                com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState.fromWallet(
                    wallet = latestWallet,
                    model = model,
                    requiredTokens = effectiveTokens.toLong()
                )?.let { alert ->
                    _quotaReachedEvent.value = alert
                }
                val reason = reservation.exceptionOrNull()?.localizedMessage
                    ?: "${model.displayName} stopped: token limit reached."
                _inputState.value = AiInputState.Error(reason)
                return
            }
            val afterWallet = reservation.getOrThrow()
            val remAfter = afterWallet.effectiveRemainingFor(model)
            if ((remBefore == null || remBefore > 0L) && remAfter != null && remAfter <= 0L) {
                _quotaReachedEvent.value = com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState.fromWallet(
                    wallet = afterWallet,
                    model = model
                )
            }
            reservedTokens = effectiveTokens
            onTokensConsumed()
        }
        val betaStore = com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore.getInstance(appContext)
        betaStore.recordAiModelTokens(model.id, effectiveTokens)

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
        val startedElapsedMs = android.os.SystemClock.elapsedRealtime()

        viewModelScope.launch {
            try {
                val activeWorkMode = _workMode.value
                val result = assistant.sendUserMessage(
                    aiModel = model,
                    userMessage = clean,
                    creationMode = activeCreationMode,
                    thinkingLevel = activeThinkingLevel,
                    workMode = activeWorkMode,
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

                val parsedPlan = if (activeWorkMode == com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.PLAN) {
                    com.adamixeraiop.android.eclipsehome.data.model.AiPlanParser.extract(result.replyText)
                } else {
                    com.adamixeraiop.android.eclipsehome.data.model.ParsedAiPlanResult(cleanText = result.replyText)
                }
                val botMsg = AiChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    fromUser = false,
                    text = parsedPlan.cleanText,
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
                    fileArtifacts = result.fileArtifacts,
                    securityAuditReport = result.securityAuditReport,
                    phishingScanResult = result.phishingScanResult,
                    planQuestions = parsedPlan.questions,
                    planBlueprint = parsedPlan.blueprint
                )
                val updatedMessages = _messages.value + botMsg
                _messages.value = updatedMessages
                _inputState.value = AiInputState.Idle

                if (android.os.SystemClock.elapsedRealtime() - startedElapsedMs >= 4_000L) {
                    com.adamixeraiop.android.eclipsehome.core.RoutineNotificationAndSpeechHelper
                        .postAiResponseNotificationIfEnabled(
                            context = appContext,
                            modelName = model.displayName,
                            replyPreview = parsedPlan.cleanText
                        )
                }

                if (model == EclipseAiModel.HPS_4_5) {
                    // Strict privacy rule: H.P.S never uploads chat history to Firestore or cloud sync.
                    persistHpsIfAllowed(
                        messagesList = updatedMessages,
                        fallbackTitle = model.displayName,
                        preview = result.replyText
                    )
                } else {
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
                betaStore.refundAiModelTokens(model.id, effectiveTokens)
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    if (_quotaReachedEvent.value?.model == model) _quotaReachedEvent.value = null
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
                betaStore.refundAiModelTokens(model.id, effectiveTokens)
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    if (_quotaReachedEvent.value?.model == model) _quotaReachedEvent.value = null
                    onTokensConsumed()
                }
                throw e
            } catch (e: Exception) {
                betaStore.refundAiModelTokens(model.id, effectiveTokens)
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(model, reservedTokens)
                    if (_quotaReachedEvent.value?.model == model) _quotaReachedEvent.value = null
                    onTokensConsumed()
                }
                Log.e(TAG, "AI generation failed (${model.displayName}): ${e::class.java.simpleName}: ${e.message.orEmpty()}", e)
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
        val liveModel = if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
            com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel.LIVE_5_5
        } else {
            EclipseAiModel.URANIUM
        }
        val userEntry = AiChatMessage(
            id = "live_u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean,
            modelId = liveModel.id,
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
                    aiModel = liveModel,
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
                    modelId = liveModel.id,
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
                    modelId = liveModel.id,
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
        stylePreset: com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset,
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
                securityAuditReport = it.securityAuditReport,
                phishingScanResult = it.phishingScanResult,
                fileMalwareReport = it.fileMalwareReport,
                planQuestions = it.planQuestions,
                planBlueprint = it.planBlueprint,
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
