package com.adamixeraiop.android.eclipsehome.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.ArrowDownward
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard
import com.adamixeraiop.android.eclipsehome.core.HpsBackgroundThreatAlert
import com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode
import com.adamixeraiop.android.eclipsehome.ui.components.AiMarkdownMessageBody
import com.adamixeraiop.android.eclipsehome.ui.components.AiPlanBlueprintCard
import com.adamixeraiop.android.eclipsehome.ui.components.AiPlanQuestionsCard
import com.adamixeraiop.android.eclipsehome.ui.components.HpsBackgroundGuardSheet
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Security
import androidx.compose.foundation.layout.heightIn
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenErrorMessage
import com.adamixeraiop.android.eclipsehome.core.verifyAppCheckToken
import com.adamixeraiop.android.eclipsehome.core.DeviceSearchEngineHelper
import com.adamixeraiop.android.eclipsehome.core.EclipseAccessibilityService
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator
import com.adamixeraiop.android.eclipsehome.core.WavPreviewPlayer
import com.adamixeraiop.android.eclipsehome.core.ActiveThreatAlert
import com.adamixeraiop.android.eclipsehome.core.EncryptedHpsThread
import com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumCreationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseBadgeOrb
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.data.model.VideoEditorApp
import com.adamixeraiop.android.eclipsehome.core.AllFilesPermissionHelper
import com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumAllFilesBrowserDialog
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumCanvasPreviewCard
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumFileArtifactCard
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumFilePreviewDialog
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumGuidedLearningCard
import com.adamixeraiop.android.eclipsehome.ui.components.UraniumMusicPlayerCard
import com.adamixeraiop.android.eclipsehome.ui.components.AiSvgPreviewCard
import com.adamixeraiop.android.eclipsehome.ui.components.VeoVideoPlayerCard
import com.adamixeraiop.android.eclipsehome.ui.components.VideoMakerBlueprintCard
import com.adamixeraiop.android.eclipsehome.ui.components.shareGeneratedMediaFile
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiChatMessage
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AiAssistantScreen(
    userDisplayName: String,
    currentUserEmail: String = "",
    customBadgeBase64: String,
    selectedModel: EclipseAiModel,
    creationMode: UraniumCreationMode?,
    disabledSkills: Set<String> = emptySet(),
    attachments: List<AttachedAiFile>,
    messages: List<AiChatMessage>,
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    devices: List<SmartDevice>,
    walletState: WalletUiState,
    readOnlyOffline: Boolean,
    isImeVisible: Boolean = false,
    isModelLocked: (EclipseAiModel) -> Boolean,
    lockReasonFor: (EclipseAiModel) -> String?,
    onSelectModel: (EclipseAiModel) -> Unit,
    onSelectCreationMode: (UraniumCreationMode?) -> Unit,
    onToggleSkill: (AiSkill, Boolean) -> Unit = { _, _ -> },
    onAttachFileUri: (Uri) -> Unit,
    onAttachMultipleFileUris: (List<Uri>) -> Unit = { uris -> uris.forEach(onAttachFileUri) },
    onAttachMultipleLocalFiles: (List<File>) -> Unit = {},
    onAttachBitmap: (Bitmap) -> Unit = {},
    onAttachAudioFile: (File, String) -> Unit = { _, _ -> },
    onAttachEditedBitmap: (Bitmap, String) -> Unit = { _, _ -> },
    onRemoveAttachment: (String) -> Unit,
    onNewChat: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onSendLiveTurn: (String, Bitmap?, Bitmap?, (String) -> Unit) -> Unit,
    onSetGeneratedLogoBadge: (Bitmap) -> Unit,
    onOpenStudioSection: (StudioSheetSection) -> Unit,
    onOpenUpgradePlanForTier: (EclipseSubscriptionTier?) -> Unit = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
    onOpenRecentChatsDrawer: () -> Unit = { onOpenStudioSection(StudioSheetSection.HISTORY) },
    onOpenSettings: () -> Unit = {},
    onOpenVideoEditor: (VideoEditorApp) -> Unit = {},
    svgStylePreset: AiSvgStylePreset = AiSvgStylePreset.ILLUSTRATION,
    veoAspectRatio: String = "16:9",
    veoResolution: String = "720p",
    onSelectSvgStylePreset: (AiSvgStylePreset) -> Unit = {},
    onSelectVeoAspectRatio: (String) -> Unit = {},
    onSelectVeoResolution: (String) -> Unit = {},
    onRefineAiSvg: ((AiChatMessage, String, AiSvgStylePreset, Boolean) -> Unit)? = null,
    onRegenerateVeoVideo: ((AiChatMessage, String, String) -> Unit)? = null,
    onEditFileArtifact: (UraniumFileArtifact) -> Unit = {},
    onSaveFileArtifactInline: (String?, UraniumFileArtifact, String, (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onShowFileNotice: (String) -> Unit = {},
    thinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED,
    onSelectThinkingLevel: (EclipseThinkingLevel) -> Unit = {},
    workMode: AiWorkMode = AiWorkMode.DEFAULT,
    onSelectWorkMode: (AiWorkMode) -> Unit = {},
    quotaReachedEvent: com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState? = null,
    onConsumeQuotaReachedEvent: () -> Unit = {},
    onOpenHpsBackgroundThreat: (HpsBackgroundThreatAlert) -> Unit = {},
    hpsGhostModeEnabled: Boolean = false,
    hpsVaultThreads: List<EncryptedHpsThread> = emptyList(),
    hpsIsScanning: Boolean = false,
    hpsSecurityMode: HouseholdSecurityMode = HouseholdSecurityMode.DISARMED,
    hpsAlerts: List<ActiveThreatAlert> = emptyList(),
    onToggleHpsGhostMode: () -> Unit = {},
    onLoadHpsVaultThread: (EncryptedHpsThread) -> Unit = {},
    onDeleteHpsVaultThread: (String) -> Unit = {},
    onShredHpsVault: () -> Unit = {},
    onRunHpsHomeAudit: () -> Unit = {},
    onScanHpsContent: (String) -> Unit = {},
    onInspectHpsFileUri: (Uri) -> Unit = {},
    onHpsQuickAction: (ThreatQuickAction) -> Unit = {},
    onHpsSetSecurityMode: (HouseholdSecurityMode) -> Unit = {},
    pinnedPrompts: List<com.adamixeraiop.android.eclipsehome.core.PinnedAiPrompt> = emptyList(),
    ecoModeLocalRoutingEnabled: Boolean = true,
    onRunPinnedPrompt: (com.adamixeraiop.android.eclipsehome.core.PinnedAiPrompt) -> Unit = { onSendPrompt(it.promptText) },
    onOpenManagePinnedPrompts: () -> Unit = {},
    onOpenEnergyDashboard: () -> Unit = {},
    extraBottomPadding: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val defaultSearchEngineName = remember(context) {
        DeviceSearchEngineHelper.resolveDefaultSearchEngineName(context)
    }
    val draftState = remember { mutableStateOf("") }
    var showModelMenu by remember { mutableStateOf(false) }
    var showPlusSheet by remember { mutableStateOf(false) }
    var showGalleryOverlay by remember { mutableStateOf(false) }
    var pendingGateReason by remember { mutableStateOf<Pair<EclipseAiModel, String>?>(null) }
    var pendingQuotaAlert by remember { mutableStateOf<com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState?>(null) }
    LaunchedEffect(quotaReachedEvent) {
        if (quotaReachedEvent != null) {
            pendingQuotaAlert = quotaReachedEvent
            onConsumeQuotaReachedEvent()
        }
    }
    var showLiveDialog by remember { mutableStateOf(false) }
    var showMediaDeckInChat by remember { mutableStateOf(false) }
    var activePreviewArtifact by remember { mutableStateOf<Pair<String?, UraniumFileArtifact>?>(null) }
    var pendingSaveArtifact by remember { mutableStateOf<UraniumFileArtifact?>(null) }
    var showAllFilesBrowserDialog by remember { mutableStateOf(false) }
    var showHpsScamScanner by remember { mutableStateOf(false) }
    var showHpsVaultSheet by remember { mutableStateOf(false) }
    var showHpsBgGuardSheet by remember { mutableStateOf(false) }
    var showThinkingMenu by remember { mutableStateOf(false) }
    var pendingThinkingWarning by remember { mutableStateOf<EclipseThinkingLevel?>(null) }
    val experiencePrefs = remember(context) { com.adamixeraiop.android.eclipsehome.core.AppExperiencePrefsStore(context) }
    val bgGuardStatus by HpsBackgroundMalwareGuard.status.collectAsStateWithLifecycle()
    val uiScope = rememberCoroutineScope()
    val canUseAllFilesBrowser = walletState.hasPremiumLiteOrFull
    val canUseUraniumFileStudio = selectedModel == EclipseAiModel.URANIUM && walletState.isFullPremium

    val hpsFileInspectorPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectHpsFileUri(uri)
        }
    }

    val listState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) false
            else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: total
                lastVisible < total - 1
            }
        }
    }
    val effectiveBottomPadding = if (isImeVisible) 2.dp else extraBottomPadding
    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

    val wavPlayer = remember { WavPreviewPlayer() }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }

    val live55Manager = remember(context) {
        com.adamixeraiop.android.eclipsehome.core.EclipseLive55SessionManager(context.applicationContext)
    }
    val live55State by live55Manager.state.collectAsStateWithLifecycle()
    val live55MicRecording by live55Manager.micTranscriber.isRecording.collectAsStateWithLifecycle()
    val live55Amplitude by live55Manager.micTranscriber.amplitude.collectAsStateWithLifecycle()
    val live55TtsSpeaking by live55Manager.ttsPlayer.isSpeaking.collectAsStateWithLifecycle()
    val live55Config by EclipseLiveCoordinator.liveModelConfig.collectAsStateWithLifecycle()

    val live55MicPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            live55Manager.micTranscriber.startCapture(
                onAmplitude = { EclipseLiveCoordinator.setLiveAmplitude(it) },
                onError = { err ->
                    live55Manager.releaseAll()
                    onShowFileNotice(err)
                }
            )
        } else {
            onShowFileNotice("Microphone permission is required for gemini-transcribe-live-1 voice input.")
        }
    }

    val voiceController = com.adamixeraiop.android.eclipsehome.core.rememberInlineVoiceDictationController(
        onTranscriptReady = { spoken ->
            draftState.value = com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.mergeDictationIntoDraft(
                existingDraft = draftState.value,
                spokenText = spoken
            )
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            wavPlayer.stop()
            live55Manager.releaseAll()
        }
    }

    val anyFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachFileUri(uri)
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAttachMultipleFileUris(uris)
        }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val artifact = pendingSaveArtifact
        pendingSaveArtifact = null
        if (destUri != null && artifact != null) {
            val res = UraniumFileEngine.copyArtifactToUri(context, artifact, destUri)
            onShowFileNotice(
                res.fold(
                    onSuccess = { "Saved ${artifact.fileName} to device." },
                    onFailure = { it.localizedMessage ?: "Failed to save ${artifact.fileName}." }
                )
            )
        }
    }

    val launchAllFilesPickerOrGate: () -> Unit = {
        if (canUseAllFilesBrowser) {
            showAllFilesBrowserDialog = true
        } else {
            pendingGateReason = EclipseAiModel.LIGHT_3_5 to
                "Access to All Files (full storage permission and multi-file browser across any AI model) is included with EclipseHome Lite or higher."
        }
    }

    val launchFileStudioEditOrGate: (UraniumFileArtifact, Boolean) -> Unit = { artifact, closeNotice ->
        if (canUseUraniumFileStudio) {
            onEditFileArtifact(artifact)
            if (closeNotice) {
                onShowFileNotice("Attached ${artifact.fileName} in File Studio — describe your edits.")
            }
        } else {
            pendingGateReason = EclipseAiModel.URANIUM to
                "Editing and creating files with Uranium File Studio requires Eclipse AI 5 Uranium on Full Premium."
        }
    }

    val triggerSaveArtifact: (UraniumFileArtifact) -> Unit = { artifact ->
        pendingSaveArtifact = artifact
        saveDocumentLauncher.launch(artifact.fileName)
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachFileUri(uri)
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) onAttachBitmap(bitmap)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        }
    }

    LaunchedEffect(selectedModel, creationMode) {
        if (selectedModel != EclipseAiModel.URANIUM || creationMode == null) {
            showGalleryOverlay = false
        }
    }

    LaunchedEffect(messages.size, inputState) {
        if (messages.isNotEmpty()) {
            showGalleryOverlay = false
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val shortName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(" ").ifBlank { "Friend" }
    }

    val refillCountdown = remember(
        selectedModel,
        walletState.modelLimitReachedAtMs,
        walletState.tokenResetCooldownMs,
        walletState.heliumTokensUsed,
        walletState.hydrogenTokensUsed,
        walletState.radiumTokensUsed,
        walletState.light35TokensUsed,
        walletState.wave37TokensUsed,
        walletState.portal39TokensUsed,
        walletState.omnimater47TokensUsed,
        walletState.hps45TokensUsed,
        walletState.energy49TokensUsed,
        walletState.tier
    ) {
        walletState.formatResetCountdownFor(selectedModel)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.geminiBgTop, palette.geminiBgTop, palette.geminiBgBottom)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(bottom = effectiveBottomPadding)
        ) {
            // Top Bar matching Gemini Screenshot #1 & #2
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onOpenRecentChatsDrawer,
                        modifier = Modifier.testTag("ai_menu_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Recent Chats & Tools",
                            tint = palette.inkPrimary
                        )
                    }

                    Box {
                        Surface(
                            onClick = { showModelMenu = true },
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Transparent,
                            modifier = Modifier.testTag("ai_model_selector_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                AiModelLogoAvatar(
                                    model = selectedModel,
                                    size = 24.dp,
                                    modifier = Modifier.testTag("selected_model_logo")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = selectedModel.shortTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select AI Model",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // AI Models Liquid-Glass Popover matching bottom navigation bar
                        com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassPopover(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false },
                            popoverWidth = 336.dp,
                            maxHeight = 540.dp,
                            modifier = Modifier.testTag("ai_model_popover")
                        ) {
                            if (!walletState.isFullPremium) {
                                val tierLabel = if (walletState.hasPremiumLiteOrFull) "Lite (3× caps)" else "Free"
                                val windowHours = walletState.tokenResetWindowHours
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (palette.isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (palette.isDark) Color.White.copy(alpha = 0.12f) else palette.hairline.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "$tierLabel • Per-model limits (${windowHours}h reset)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = "Each model has its own timer and resets from 0 to full cap after ${windowHours}h.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                }
                            }

                            EclipseAiModel.availableForBuild().forEach { model ->
                                val isSelected = model == selectedModel
                                val locked = isModelLocked(model)
                                val modelCap = walletState.capForModel(model)
                                val modelRem = walletState.remainingModelCurrency(model)
                                val modelCountdown = walletState.formatResetCountdownFor(model)
                                val windowHours = walletState.tokenResetWindowHours
                                val isStoppedByQuota = !walletState.isFullPremium &&
                                    walletState.canAccessModel(model) &&
                                    modelCap != null &&
                                    modelCap > 0L &&
                                    (modelRem ?: 0L) <= 0L
                                val capacityText = when {
                                    walletState.isFullPremium -> {
                                        if (model.displayEngineBadge.isNotBlank()) "Unlimited (Ultra) • ${model.displayEngineBadge}"
                                        else "Unlimited (Ultra)"
                                    }
                                    model == EclipseAiModel.CARBON -> model.effectiveCapacityBadge()
                                    !walletState.canAccessModel(model) -> {
                                        val req = EclipsePlanLimits.betaMinimumSubscriptionTierFor(model)
                                        "Requires ${req.label}"
                                    }
                                    isStoppedByQuota -> {
                                        val capFmt = EclipsePlanLimits.formatCompactTokenCount(modelCap)
                                        val resetLabel = walletState.subscriptionTier.resetLabel
                                        val resetPart = if (modelCountdown.isNotBlank()) "Resets in $modelCountdown" else "Resets in $resetLabel"
                                        "Stopped • 0 / $capFmt • $resetPart"
                                    }
                                    modelCap != null && modelRem != null -> {
                                        val remFmt = EclipsePlanLimits.formatCompactTokenCount(modelRem)
                                        val capFmt = EclipsePlanLimits.formatCompactTokenCount(modelCap)
                                        val tierSuffix = " • ${walletState.subscriptionTier.shortLabel}"
                                        val resetLabel = walletState.subscriptionTier.resetLabel
                                        "$remFmt / $capFmt left$tierSuffix ($resetLabel reset)"
                                    }
                                    else -> "Unlimited (${walletState.subscriptionTier.shortLabel})"
                                }
                                com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassMenuRow(
                                    selected = isSelected,
                                    modifier = Modifier.testTag("model_option_${model.id}"),
                                    leadingContent = {
                                        Box(modifier = Modifier.size(38.dp)) {
                                            AiModelLogoAvatar(
                                                model = model,
                                                size = 34.dp,
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .testTag("model_logo_${model.id}")
                                            )
                                            if (isSelected || locked) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .align(Alignment.BottomEnd)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) EmeraldSafe else palette.sheetSurface)
                                                        .border(1.dp, palette.hairline, CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Lock,
                                                        contentDescription = if (isSelected) "Selected" else "Locked",
                                                        tint = if (isSelected) WhitePure else palette.inkSecondary,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    trailingContent = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Active model",
                                                tint = palette.navSelectedTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        showModelMenu = false
                                        val quotaAlert = com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState.fromWallet(walletState, model)
                                        if (quotaAlert != null) {
                                            pendingQuotaAlert = quotaAlert
                                        } else {
                                            val reason = lockReasonFor(model)
                                            if (reason != null) {
                                                pendingGateReason = model to reason
                                            } else {
                                                onSelectModel(model)
                                            }
                                        }
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = model.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = when {
                                                    isSelected -> palette.navSelectedTint
                                                    locked -> palette.inkSecondary
                                                    else -> palette.inkPrimary
                                                }
                                            )
                                            if (model == EclipseAiModel.LIVE_5_5) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = palette.geminiBlueAction.copy(alpha = 0.18f),
                                                    border = BorderStroke(0.8.dp, palette.geminiBlueAction.copy(alpha = 0.55f))
                                                ) {
                                                    Text(
                                                        text = "BETA",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.geminiBlueAction,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = model.effectiveSubtitle(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = capacityText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                isStoppedByQuota -> CrimsonSos
                                                model.requiresPremium -> palette.glow
                                                else -> palette.accent
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("ai_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "New Chat",
                            tint = palette.inkPrimary
                        )
                    }
                }

                // Rounded Blue "Upgrade your plan" button + Settings Shortcut + Profile Logo
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val aiBadgeSpec = remember(
                        walletState.isLifetimeOwner,
                        walletState.subscriptionTierId,
                        walletState.isPremium,
                        walletState.isPremiumLite,
                        walletState.streakDays,
                        walletState.giftedTierId,
                        walletState.giftedTierUntilMs,
                        walletState.giftedTierPermanent,
                        currentUserEmail
                    ) {
                        com.adamixeraiop.android.eclipsehome.ui.components.resolveSubscriptionBadgeSpec(
                            walletState = walletState,
                            currentUserEmail = currentUserEmail
                        )
                    }
                    if (aiBadgeSpec.isOwner || aiBadgeSpec.resolvedTier != EclipseSubscriptionTier.FREE) {
                        com.adamixeraiop.android.eclipsehome.ui.components.SubscriptionTierBadge(
                            spec = aiBadgeSpec,
                            onClick = { onOpenUpgradePlanForTier(null) },
                            textOverride = "${walletState.coins} ★ ${aiBadgeSpec.displayTitle}",
                            showLeadingIcon = false,
                            horizontalPadding = 12.dp,
                            verticalPadding = 6.dp,
                            tag = "upgrade_plan_button"
                        )
                    } else {
                        Button(
                            onClick = { onOpenUpgradePlanForTier(null) },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.geminiBlueAction,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("upgrade_plan_button")
                        ) {
                            Text(
                                text = stringResource(R.string.upgrade_your_plan),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("ai_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = palette.inkPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable { onOpenSettings() }
                            .testTag("ai_profile_logo_button")
                    ) {
                        EclipseBadgeOrb(size = 34.dp, customBadgeBase64 = customBadgeBase64)
                    }
                }
            }

            if (selectedModel == EclipseAiModel.HPS_4_5) {
                HpsSecurityStrip(
                    ghostModeEnabled = hpsGhostModeEnabled,
                    vaultCount = hpsVaultThreads.size,
                    securityMode = hpsSecurityMode,
                    alerts = hpsAlerts,
                    onToggleGhostMode = onToggleHpsGhostMode,
                    onOpenVault = { showHpsVaultSheet = true },
                    onRunAudit = onRunHpsHomeAudit,
                    onOpenScamScanner = { showHpsScamScanner = true },
                    onOpenFileInspector = {
                        hpsFileInspectorPicker.launch(arrayOf("*/*"))
                    },
                    onOpenBackgroundGuard = {
                        HpsBackgroundMalwareGuard.loadStatus(context)
                        showHpsBgGuardSheet = true
                    },
                    bgGuardEnabled = bgGuardStatus.enabled,
                    onQuickAction = onHpsQuickAction,
                    onSetSecurityMode = onHpsSetSecurityMode
                )
            }

            // Main Chat, Photo 2 Mode Recommendations Gallery, or Zero-State Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val activeUraniumMode = if (selectedModel == EclipseAiModel.URANIUM) creationMode else null
                val showRecommendationsGallery = activeUraniumMode != null &&
                    (messages.isEmpty() || showGalleryOverlay) &&
                    (inputState is AiInputState.Idle || inputState is AiInputState.Error)

                if (showRecommendationsGallery && activeUraniumMode != null) {
                    UraniumModeRecommendationsGallery(
                        mode = activeUraniumMode,
                        defaultSearchEngineName = defaultSearchEngineName,
                        draftQuery = draftState.value,
                        svgStylePreset = svgStylePreset,
                        veoAspectRatio = veoAspectRatio,
                        veoResolution = veoResolution,
                        onSelectSvgStylePreset = onSelectSvgStylePreset,
                        onSelectVeoAspectRatio = onSelectVeoAspectRatio,
                        onSelectVeoResolution = onSelectVeoResolution,
                        onPrefillPrompt = { recPrompt ->
                            draftState.value = recPrompt
                            showGalleryOverlay = false
                        },
                        onSendPromptNow = { recPrompt ->
                            if (!readOnlyOffline) {
                                showGalleryOverlay = false
                                onSendPrompt(recPrompt)
                            }
                        },
                        onOpenDeviceSearch = { query ->
                            DeviceSearchEngineHelper.launchDefaultWebSearch(context, query)
                        }
                    )
                } else if (messages.isEmpty() && (inputState is AiInputState.Idle || inputState is AiInputState.Error)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        AiModelLogoAvatar(
                            model = selectedModel,
                            size = 64.dp,
                            modifier = Modifier.testTag("empty_state_model_logo")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Ask anything, $shortName!",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                            fontWeight = FontWeight.Normal,
                            color = palette.inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("ai_zero_greeting")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val engineTag = if (selectedModel.displayEngineBadge.isNotBlank()) " • ${selectedModel.displayEngineBadge}" else ""
                        Text(
                            text = "${selectedModel.displayName} • ${selectedModel.statedCapacityBadge}$engineTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (selectedModel == EclipseAiModel.WAVE_3_7) {
                            Spacer(modifier = Modifier.height(16.dp))
                            WaveAudioStudioDeck(
                                onPickAudioFile = { anyFilePicker.launch(arrayOf("audio/*")) },
                                onAttachRecordedAudio = onAttachAudioFile,
                                onUsePrompt = { prompt ->
                                    if (!readOnlyOffline) onSendPrompt(prompt)
                                }
                            )
                        } else if (selectedModel == EclipseAiModel.PORTAL_3_9) {
                            Spacer(modifier = Modifier.height(16.dp))
                            PortalVisualStudioDeck(
                                attachments = attachments,
                                onLaunchCamera = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) cameraPreviewLauncher.launch(null)
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                onPickPhoto = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onAttachEditedBitmap = onAttachEditedBitmap,
                                onUsePrompt = { prompt ->
                                    if (!readOnlyOffline) onSendPrompt(prompt)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        val starters = remember(selectedModel) {
                            when (selectedModel) {
                                EclipseAiModel.CARBON -> listOf(
                                    "How do I link a Bluetooth device?",
                                    "How does offline Emergency SOS work?",
                                    "Check my smart devices status"
                                )
                                EclipseAiModel.HELIUM -> listOf(
                                    "Summarize today's sensor readings",
                                    "Turn on living room devices"
                                )
                                EclipseAiModel.HYDROGEN -> listOf(
                                    "Create a comfort automation rule",
                                    "Optimize my energy usage"
                                )
                                EclipseAiModel.LIGHT_3_5 -> listOf(
                                    "Plan a 15s viral CapCut travel reel with beat cuts",
                                    "Build an InShot product showcase timeline",
                                    "Write a hook script with quick transitions"
                                )
                                EclipseAiModel.WAVE_3_7 -> listOf(
                                    "Compose a warm sunset lo-fi WAV beat",
                                    "Suggest EQ & compression for voiceovers",
                                    "Design an ambient smart-home chime sequence"
                                )
                                EclipseAiModel.PORTAL_3_9 -> listOf(
                                    "Coach me on framing a golden-hour photo",
                                    "Create a vector SVG cosmic eclipse illustration",
                                    "Suggest color edits for the attached image"
                                )
                                EclipseAiModel.RADIUM -> listOf(
                                    "Open Quick Settings on my phone",
                                    "Check my visible screen and smart home"
                                )
                                EclipseAiModel.HPS_4_5 -> listOf(
                                    "Audit my locks, cameras, and security mode",
                                    "Scan a suspicious SMS or phishing link",
                                    "Switch household security to Armed Stay"
                                )
                                EclipseAiModel.OMNIMATER_4_7 -> listOf(
                                    "Write a clean Kotlin Compose card component",
                                    "Build a responsive HTML/CSS dashboard Canvas",
                                    "Refactor this function for speed and clarity"
                                )
                                EclipseAiModel.ENERGY_4_9 -> listOf(
                                    "Spot devices left idling or drawing high power",
                                    "Schedule the water heater and AC to stay under our daily budget",
                                    "Cut non-essential power after midnight"
                                )
                                EclipseAiModel.URANIUM -> listOf(
                                    "Add a custom function to a device",
                                    "Run Deep Research on Matter smart bulbs",
                                    "Launch a Guided Learning automation lesson"
                                )
                                EclipseAiModel.LIVE_5_5 -> listOf(
                                    "Start a live voice check of my smart home",
                                    "Turn off unused lights and speak the summary",
                                    "Guide me through setting up a bedtime routine"
                                )
                            }
                        }
                        val betaSnap by com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore
                            .getInstance(context)
                            .state
                            .collectAsStateWithLifecycle()
                        val showStarterSuggestions = betaSnap.notifSuggestions
                        if (showStarterSuggestions) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(starters) { prompt ->
                                    AssistChip(
                                        onClick = { if (!readOnlyOffline) onSendPrompt(prompt) },
                                        label = { Text(prompt, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 72.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        itemsIndexed(messages, key = { _, it -> it.id }) { idx, msg ->
                            val retryPrompt = remember(messages, idx) {
                                if (msg.failed) {
                                    messages.subList(0, idx).lastOrNull { it.fromUser }?.text
                                } else null
                            }
                            val canRetry = inputState !is AiInputState.Thinking && inputState !is AiInputState.Streaming
                            AiMessageCard(
                                msg = msg,
                                wavPlayer = wavPlayer,
                                playingAudioPath = playingAudioPath,
                                isAudioPlaying = isAudioPlaying,
                                onToggleAudio = { path ->
                                    wavPlayer.togglePlay(path) { playing, active ->
                                        isAudioPlaying = playing
                                        playingAudioPath = active
                                    }
                                },
                                onSetAsLogo = onSetGeneratedLogoBadge,
                                onRetryFailed = if (!retryPrompt.isNullOrBlank() && canRetry) {
                                    { onSendPrompt(retryPrompt) }
                                } else null,
                                onOpenAppCheckDiagnostics = onOpenSettings,
                                isPremium = walletState.isPremium,
                                isBusy = isBusy,
                                onOpenVideoEditor = onOpenVideoEditor,
                                onRefineAiSvg = onRefineAiSvg,
                                onRegenerateVeoVideo = onRegenerateVeoVideo,
                                onPreviewFile = { artifact -> activePreviewArtifact = msg.id to artifact },
                                onEditFileWithUranium = { artifact ->
                                    launchFileStudioEditOrGate(artifact, true)
                                },
                                onSaveFileToDevice = triggerSaveArtifact,
                                onHpsQuickAction = onHpsQuickAction,
                                onSubmitPlanAnswers = { answers ->
                                    if (!readOnlyOffline && !isBusy) {
                                        onSelectWorkMode(AiWorkMode.PLAN)
                                        onSendPrompt(answers)
                                    }
                                },
                                onApprovePlan = { blueprint ->
                                    if (!readOnlyOffline && !isBusy) {
                                        onSelectWorkMode(AiWorkMode.DEFAULT)
                                        onSendPrompt("Execute this approved plan step by step:\n\n${blueprint.toMarkdown()}")
                                    }
                                },
                                onRevisePlan = {
                                    draftState.value = "Please revise the plan: "
                                }
                            )
                        }

                        when (inputState) {
                            is AiInputState.Thinking -> item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.glow)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("${selectedModel.shortTitle} is thinking…", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                                }
                            }

                            is AiInputState.Streaming -> item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AiModelLogoAvatar(model = selectedModel, size = 18.dp, showBorder = false)
                                        Text(selectedModel.shortTitle, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                                    }
                                    AiMarkdownMessageBody(text = inputState.partialText)
                                }
                            }

                            else -> Unit
                        }
                    }
                }

                // Floating scroll-to-bottom circular button matching screenshot
                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToBottom && messages.isNotEmpty(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Surface(
                        onClick = {
                            uiScope.launch {
                                val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(target)
                            }
                        },
                        shape = CircleShape,
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_scroll_to_bottom_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Scroll to latest message",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (inputState is AiInputState.Error) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("ai_error_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = CrimsonSos.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, CrimsonSos.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = inputState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonSos,
                            modifier = Modifier.weight(1f)
                        )
                        if (!walletState.isPremium && selectedModel.usesSharedFreePool) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    onOpenUpgradePlanForTier(
                                        EclipsePlanLimits.nextTierAbove(walletState.subscriptionTier)
                                    )
                                }
                            ) {
                                Text("Upgrade", color = palette.glow)
                            }
                        }
                    }
                }
            }

            // Mid-chat toggleable Wave / Portal Media Studio Deck
            if (messages.isNotEmpty() && (selectedModel == EclipseAiModel.WAVE_3_7 || selectedModel == EclipseAiModel.PORTAL_3_9)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { showMediaDeckInChat = !showMediaDeckInChat },
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("toggle_media_studio_deck_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            AiModelLogoAvatar(model = selectedModel, size = 18.dp, showBorder = false)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showMediaDeckInChat) "Hide Studio Tools" else "${selectedModel.shortTitle} Tools",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showMediaDeckInChat) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    AnimatedVisibility(visible = showMediaDeckInChat) {
                        if (selectedModel == EclipseAiModel.WAVE_3_7) {
                            WaveAudioStudioDeck(
                                onPickAudioFile = { anyFilePicker.launch(arrayOf("audio/*")) },
                                onAttachRecordedAudio = onAttachAudioFile,
                                onUsePrompt = { prompt ->
                                    showMediaDeckInChat = false
                                    if (!readOnlyOffline) onSendPrompt(prompt)
                                }
                            )
                        } else {
                            PortalVisualStudioDeck(
                                attachments = attachments,
                                onLaunchCamera = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) cameraPreviewLauncher.launch(null)
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                onPickPhoto = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onAttachEditedBitmap = onAttachEditedBitmap,
                                onUsePrompt = { prompt ->
                                    showMediaDeckInChat = false
                                    if (!readOnlyOffline) onSendPrompt(prompt)
                                }
                            )
                        }
                    }
                }
            }

            com.adamixeraiop.android.eclipsehome.ui.components.PinnedPromptsStrip(
                prompts = pinnedPrompts,
                onRunPrompt = { prompt ->
                    if (!readOnlyOffline) onRunPinnedPrompt(prompt)
                },
                onManagePrompts = onOpenManagePinnedPrompts
            )

            // Universal Thinking Level + Skills strip (available on EVERY model)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedModel == EclipseAiModel.ENERGY_4_9) {
                    com.adamixeraiop.android.eclipsehome.ui.components.EnergyModelBadgePill(
                        ecoLocalEnabled = ecoModeLocalRoutingEnabled,
                        onOpenEnergyDashboard = onOpenEnergyDashboard
                    )
                }
                // Thinking Level Selector (Min / Med / High / Max / Ultra)
                Box {
                    Surface(
                        onClick = { showThinkingMenu = true },
                        shape = RoundedCornerShape(999.dp),
                        color = if (thinkingLevel.rankAtLeastHigh()) {
                            palette.geminiBlueAction.copy(alpha = 0.18f)
                        } else {
                            palette.cardColor
                        },
                        border = BorderStroke(
                            1.dp,
                            if (thinkingLevel.rankAtLeastHigh()) palette.geminiBlueAction.copy(alpha = 0.6f) else palette.hairline
                        ),
                        modifier = Modifier.testTag("ai_thinking_level_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Thinking level",
                                tint = if (thinkingLevel.rankAtLeastHigh()) palette.glow else palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (thinkingLevel.tokenMultiplier > 1) {
                                    "Think: ${thinkingLevel.shortLabel} ×${thinkingLevel.tokenMultiplier}"
                                } else {
                                    "Think: ${thinkingLevel.shortLabel}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassPopover(
                        expanded = showThinkingMenu,
                        onDismissRequest = { showThinkingMenu = false },
                        popoverWidth = 296.dp,
                        maxHeight = 420.dp,
                        modifier = Modifier.testTag("ai_thinking_popover")
                    ) {
                        EclipseThinkingLevel.entries.forEach { level ->
                            val isSelected = level == thinkingLevel
                            com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassMenuRow(
                                selected = isSelected,
                                modifier = Modifier.testTag("thinking_option_${level.id}"),
                                trailingContent = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected thinking level",
                                            tint = palette.navSelectedTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showThinkingMenu = false
                                    if (com.adamixeraiop.android.eclipsehome.ui.components.shouldShowThinkingWarning(
                                            targetLevel = level,
                                            currentLevel = thinkingLevel,
                                            activeModel = selectedModel,
                                            isWarningDismissed = experiencePrefs.isThinkingWarningDismissed(level)
                                        )
                                    ) {
                                        pendingThinkingWarning = level
                                    } else {
                                        onSelectThinkingLevel(level)
                                    }
                                }
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = level.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) palette.navSelectedTint else palette.inkPrimary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (level.tokenMultiplier > 1) {
                                                palette.glow.copy(alpha = if (palette.isDark) 0.18f else 0.14f)
                                            } else {
                                                if (palette.isDark) Color.White.copy(alpha = 0.08f) else palette.cardHighlightedColor
                                            },
                                            border = BorderStroke(
                                                0.8.dp,
                                                if (level.tokenMultiplier > 1) {
                                                    palette.glow.copy(alpha = 0.42f)
                                                } else {
                                                    palette.hairline.copy(alpha = 0.6f)
                                                }
                                            )
                                        ) {
                                            Text(
                                                text = "×${level.tokenMultiplier}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (level.tokenMultiplier > 1) palette.glow else palette.inkSecondary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = level.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Modes & Skills pill (Uranium skills except Veo work on every model at x2 tokens)
                Surface(
                    onClick = { showPlusSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    color = if (creationMode != null) palette.geminiBlueAction.copy(alpha = 0.16f) else palette.cardColor,
                    border = BorderStroke(
                        1.dp,
                        if (creationMode != null) palette.geminiBlueAction.copy(alpha = 0.55f) else palette.hairline
                    ),
                    modifier = Modifier.testTag("uranium_studio_mode_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = when {
                                selectedModel == EclipseAiModel.URANIUM -> "Skills"
                                selectedModel == EclipseAiModel.OMNIMATER_4_7 -> "Skills • Canvas ×1"
                                else -> "Skills ×2"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary,
                            maxLines = 1
                        )
                    }
                }

                if (selectedModel == EclipseAiModel.URANIUM) {
                    Surface(
                        onClick = launchAllFilesPickerOrGate,
                        shape = RoundedCornerShape(999.dp),
                        color = if (canUseAllFilesBrowser) palette.geminiBlueAction.copy(alpha = 0.16f) else palette.cardColor,
                        border = BorderStroke(
                            1.dp,
                            if (canUseAllFilesBrowser) palette.geminiBlueAction.copy(alpha = 0.55f) else palette.hairline
                        ),
                        modifier = Modifier.testTag("uranium_all_files_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (canUseAllFilesBrowser) Icons.Rounded.FolderOpen else Icons.Rounded.Lock,
                                contentDescription = "Open All Files explorer",
                                tint = if (canUseAllFilesBrowser) palette.glow else palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Files",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canUseAllFilesBrowser) palette.inkPrimary else palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (selectedModel == EclipseAiModel.URANIUM && walletState.isFullPremium && creationMode != null && messages.isNotEmpty()) {
                    Surface(
                        onClick = { showGalleryOverlay = !showGalleryOverlay },
                        shape = RoundedCornerShape(999.dp),
                        color = if (showGalleryOverlay) palette.geminiBlueAction.copy(alpha = 0.18f) else palette.cardColor,
                        border = BorderStroke(1.dp, if (showGalleryOverlay) palette.geminiBlueAction else palette.hairline),
                        modifier = Modifier.testTag("uranium_toggle_ideas_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (showGalleryOverlay) "Chat" else "Ideas",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            com.adamixeraiop.android.eclipsehome.ui.components.VoiceCaptureFeedbackPill(
                state = voiceController.state,
                onStopListening = { voiceController.stop() },
                onRetryPermission = { voiceController.requestPermissionAgain() },
                onOpenSettings = { voiceController.openAppSettings() },
                onOpenSystemDialog = { voiceController.openSystemSpeechDialog("Speak your prompt for ${selectedModel.displayName}") },
                onDismiss = { voiceController.dismiss() },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )

            if (selectedModel == EclipseAiModel.LIVE_5_5) {
                val lastAssistantMsg = messages.lastOrNull { !it.fromUser && !it.failed && it.text.isNotBlank() }
                val liveErr = live55State as? com.adamixeraiop.android.eclipsehome.core.EclipseLive55State.Error
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (liveErr != null) {
                        CrimsonSos.copy(alpha = if (palette.isDark) 0.16f else 0.1f)
                    } else {
                        palette.cardColor
                    },
                    border = BorderStroke(
                        1.dp,
                        if (liveErr != null) CrimsonSos.copy(alpha = 0.5f) else palette.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("live_55_status_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when {
                                        live55MicRecording -> Icons.Rounded.Mic
                                        live55TtsSpeaking -> Icons.Rounded.GraphicEq
                                        else -> Icons.Rounded.GraphicEq
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        liveErr != null -> CrimsonSos
                                        live55MicRecording -> CrimsonSos
                                        live55TtsSpeaking -> EmeraldSafe
                                        else -> palette.geminiBlueAction
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when {
                                        liveErr != null -> liveErr.message
                                        live55MicRecording -> "Listening via ${live55Config.transcribeModel}… tap mic to finish"
                                        live55State is com.adamixeraiop.android.eclipsehome.core.EclipseLive55State.Transcribing ->
                                            "Transcribing with ${live55Config.transcribeModel}…"
                                        live55TtsSpeaking -> "Speaking via ${live55Config.ttsModel}…"
                                        else -> "5.5 Live Beta • ${live55Config.reasoningModel} · ${live55Config.ttsModel}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (liveErr != null) CrimsonSos else palette.inkSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (live55TtsSpeaking) {
                                TextButton(
                                    onClick = { live55Manager.interruptSpeaking() },
                                    modifier = Modifier.testTag("live_55_stop_speaking_btn")
                                ) {
                                    Text("Stop")
                                }
                            } else if (lastAssistantMsg != null && liveErr == null && !live55MicRecording) {
                                TextButton(
                                    onClick = {
                                        uiScope.launch {
                                            live55Manager.updateConfig {
                                                EclipseLiveCoordinator.liveModelConfig.value
                                            }
                                            val res = live55Manager.speakReply(lastAssistantMsg.text)
                                            res.onFailure { err ->
                                                onShowFileNotice(err.localizedMessage ?: "Speech output failed.")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("live_55_speak_reply_btn")
                                ) {
                                    Text("Speak")
                                }
                            }
                        }
                        if (live55MicRecording) {
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { live55Amplitude.coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (liveErr?.suggestedFallbackModel != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val fallback = liveErr.suggestedFallbackModel
                                OutlinedButton(
                                    onClick = {
                                        if (liveErr.modelId == live55Config.ttsModel) {
                                            EclipseLiveCoordinator.switchLiveTtsModel(fallback)
                                            live55Manager.switchTtsModel(fallback)
                                        } else {
                                            EclipseLiveCoordinator.switchLiveReasoningModel(fallback)
                                            live55Manager.switchReasoningModel(fallback)
                                        }
                                    },
                                    modifier = Modifier.testTag("live_55_switch_endpoint_btn")
                                ) {
                                    Text("Switch to $fallback")
                                }
                            }
                        }
                    }
                }
            }

            AiComposerSection(
                draftState = draftState,
                devices = devices,
                attachments = attachments,
                selectedModel = selectedModel,
                creationMode = creationMode,
                thinkingLevel = thinkingLevel,
                workMode = workMode,
                onSelectWorkMode = onSelectWorkMode,
                walletState = walletState,
                refillCountdown = refillCountdown,
                defaultSearchEngineName = defaultSearchEngineName,
                readOnlyOffline = readOnlyOffline,
                isBusy = isBusy,
                micListening = if (selectedModel == EclipseAiModel.LIVE_5_5) live55MicRecording else voiceController.isActive,
                lockReasonFor = lockReasonFor,
                onRemoveAttachment = onRemoveAttachment,
                onPreviewAttachment = { file ->
                    file.fileArtifact?.let { artifact ->
                        activePreviewArtifact = null to artifact
                    }
                },
                onSelectModel = onSelectModel,
                onSelectCreationMode = onSelectCreationMode,
                onOpenPlusSheet = { showPlusSheet = true },
                onRequestMic = {
                    if (selectedModel == EclipseAiModel.LIVE_5_5) {
                        if (live55MicRecording) {
                            uiScope.launch {
                                live55Manager.updateConfig { EclipseLiveCoordinator.liveModelConfig.value }
                                val res = live55Manager.micTranscriber.stopAndTranscribe(
                                    modelName = EclipseLiveCoordinator.liveModelConfig.value.transcribeModel
                                )
                                res.onSuccess { transcript ->
                                    draftState.value = com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.mergeDictationIntoDraft(
                                        existingDraft = draftState.value,
                                        spokenText = transcript
                                    )
                                }.onFailure { err ->
                                    val msg = err.localizedMessage ?: "Live transcription failed."
                                    live55Manager.releaseAll()
                                    EclipseLiveCoordinator.setLive55State(
                                        com.adamixeraiop.android.eclipsehome.core.EclipseLive55State.Error(
                                            message = msg,
                                            modelId = EclipseLiveCoordinator.liveModelConfig.value.transcribeModel
                                        )
                                    )
                                    onShowFileNotice(msg)
                                }
                            }
                        } else if (!live55Manager.micTranscriber.hasMicPermission()) {
                            live55MicPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        } else {
                            live55Manager.micTranscriber.startCapture(
                                onAmplitude = { EclipseLiveCoordinator.setLiveAmplitude(it) },
                                onError = { err -> onShowFileNotice(err) }
                            )
                        }
                    } else {
                        voiceController.toggleOrStart("Speak your prompt for ${selectedModel.displayName}")
                    }
                },
                onSendPrompt = onSendPrompt,
                onShowGateReason = { model, reason -> pendingGateReason = model to reason },
                onShowQuotaAlert = { alert -> pendingQuotaAlert = alert },
                onLaunchLive = {
                    if (!walletState.isFullPremium) {
                        val gateModel = if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                            EclipseAiModel.LIVE_5_5
                        } else {
                            EclipseAiModel.URANIUM
                        }
                        pendingGateReason = gateModel to
                            if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD) {
                                "Eclipse AI 5.5 Live (gemini-live-1, gemini-3.8-flash-tts & gemini-transcribe-live-1) requires EclipseHome Ultra."
                            } else {
                                "Eclipse AI Live (Camera, Screen Share, Mic & File Import) is included in EclipseHome Premium."
                            }
                    } else if (EclipseLiveCoordinator.canDrawOverlays(context)) {
                        EclipseLiveCoordinator.showFullOverlay(context)
                    } else {
                        showLiveDialog = true
                    }
                }
            )
        }
    }

    if (showPlusSheet) {
        UraniumComposerBottomSheet(
            isUraniumSelected = selectedModel == EclipseAiModel.URANIUM,
            showCrossModelSkills = true,
            selectedModel = selectedModel,
            workMode = workMode,
            onSelectWorkMode = onSelectWorkMode,
            creationMode = if (selectedModel != EclipseAiModel.URANIUM && creationMode == UraniumCreationMode.VEO_VIDEO) null else creationMode,
            disabledSkills = disabledSkills,
            defaultSearchEngineName = defaultSearchEngineName,
            svgStylePreset = svgStylePreset,
            veoAspectRatio = veoAspectRatio,
            veoResolution = veoResolution,
            onSelectSvgStylePreset = onSelectSvgStylePreset,
            onSelectVeoAspectRatio = onSelectVeoAspectRatio,
            onSelectVeoResolution = onSelectVeoResolution,
            onPickPhotos = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onLaunchCamera = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    cameraPreviewLauncher.launch(null)
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickFiles = {
                if (canUseAllFilesBrowser) {
                    multiFilePicker.launch(arrayOf("*/*"))
                } else {
                    anyFilePicker.launch(arrayOf("*/*"))
                }
            },
            onSelectCreationMode = onSelectCreationMode,
            onToggleSkill = onToggleSkill,
            onDismiss = { showPlusSheet = false }
        )
    }

    val quotaInfo = pendingQuotaAlert
    if (quotaInfo != null) {
        com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitReachedDialog(
            state = quotaInfo,
            onUpgradePlan = {
                pendingQuotaAlert = null
                val target = if (!walletState.canAccessModel(quotaInfo.model)) {
                    EclipsePlanLimits.betaMinimumSubscriptionTierFor(quotaInfo.model)
                } else {
                    EclipsePlanLimits.nextTierAbove(walletState.subscriptionTier)
                }
                onOpenUpgradePlanForTier(target)
            },
            onSwitchFallback = { fallback ->
                pendingQuotaAlert = null
                onSelectModel(fallback)
            },
            onDismiss = { pendingQuotaAlert = null }
        )
    }

    val warningLevel = pendingThinkingWarning
    if (warningLevel != null) {
        com.adamixeraiop.android.eclipsehome.ui.components.ThinkingModeWarningDialog(
            level = warningLevel,
            onCancel = { pendingThinkingWarning = null },
            onConfirm = { dontShowAgain ->
                if (dontShowAgain) {
                    experiencePrefs.setThinkingWarningDismissed(warningLevel, true)
                }
                pendingThinkingWarning = null
                onSelectThinkingLevel(warningLevel)
            }
        )
    }

    val gateInfo = pendingGateReason
    if (gateInfo != null) {
        val (gatedModel, reason) = gateInfo
        AlertDialog(
            onDismissRequest = { pendingGateReason = null },
            containerColor = palette.sheetSurface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = palette.glow
                )
            },
            title = {
                Text(
                    if (reason.startsWith("Access to All Files")) "All Files Access Locked"
                    else "${gatedModel.displayName} Locked"
                )
            },
            text = { Text(reason) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingGateReason = null
                        if (gatedModel.requiresAccessibility &&
                            !EclipseAccessibilityService.isAccessibilityServiceEnabled(context) &&
                            !gatedModel.requiresPremium
                        ) {
                            EclipseAccessibilityService.openAccessibilitySettings(context)
                        } else {
                            val target = if (reason.startsWith("Access to All Files")) {
                                EclipseSubscriptionTier.LITE
                            } else {
                                EclipsePlanLimits.betaMinimumSubscriptionTierFor(gatedModel)
                            }
                            onOpenUpgradePlanForTier(target)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    )
                ) {
                    Text(
                        if (gatedModel.requiresAccessibility && !gatedModel.requiresPremium &&
                            !EclipseAccessibilityService.isAccessibilityServiceEnabled(context)
                        ) "Enable Accessibility" else stringResource(R.string.upgrade_your_plan)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingGateReason = null }) {
                    Text("Close", color = palette.inkSecondary)
                }
            }
        )
    }

    if (showLiveDialog) {
        EclipseAiLiveDialog(
            userFirstName = shortName,
            liveMessages = liveMessages,
            inputState = inputState,
            onAttachFileClick = {
                if (canUseAllFilesBrowser) multiFilePicker.launch(arrayOf("*/*"))
                else anyFilePicker.launch(arrayOf("*/*"))
            },
            onSendLiveTurn = onSendLiveTurn,
            onDismiss = { showLiveDialog = false }
        )
    }

    if (showAllFilesBrowserDialog) {
        UraniumAllFilesBrowserDialog(
            onDismiss = { showAllFilesBrowserDialog = false },
            onAttachFiles = { chosenFiles ->
                onAttachMultipleLocalFiles(chosenFiles)
            },
            onOpenSystemPickerFallback = {
                multiFilePicker.launch(arrayOf("*/*"))
            }
        )
    }

    activePreviewArtifact?.let { (messageId, artifact) ->
        UraniumFilePreviewDialog(
            artifact = artifact,
            onDismiss = { activePreviewArtifact = null },
            onEditWithUranium = { art ->
                launchFileStudioEditOrGate(art, true)
            },
            onSaveToDevice = triggerSaveArtifact,
            onSaveInlineText = { art, newText, onDone ->
                onSaveFileArtifactInline(messageId, art, newText) { msg ->
                    onDone(msg)
                }
            }
        )
    }

    if (showHpsScamScanner) {
        HpsScamScannerDialog(
            isScanning = hpsIsScanning,
            onDismiss = { showHpsScamScanner = false },
            onScan = { content ->
                onScanHpsContent(content)
                showHpsScamScanner = false
            }
        )
    }

    if (showHpsVaultSheet) {
        HpsVaultBottomSheet(
            threads = hpsVaultThreads,
            ghostModeEnabled = hpsGhostModeEnabled,
            onDismiss = { showHpsVaultSheet = false },
            onSelectThread = onLoadHpsVaultThread,
            onDeleteThread = onDeleteHpsVaultThread,
            onShredAll = onShredHpsVault
        )
    }

    if (showHpsBgGuardSheet) {
        HpsBackgroundGuardSheet(
            onInspectThreat = { alert -> onOpenHpsBackgroundThreat(alert) },
            onDismiss = { showHpsBgGuardSheet = false }
        )
    }
}

@Composable
private fun AiMessageCard(
    msg: AiChatMessage,
    wavPlayer: WavPreviewPlayer,
    playingAudioPath: String?,
    isAudioPlaying: Boolean,
    onToggleAudio: (String) -> Unit,
    onSetAsLogo: (Bitmap) -> Unit,
    onRetryFailed: (() -> Unit)? = null,
    onOpenAppCheckDiagnostics: (() -> Unit)? = null,
    isPremium: Boolean,
    isBusy: Boolean = false,
    onOpenVideoEditor: (VideoEditorApp) -> Unit = {},
    onRefineAiSvg: ((AiChatMessage, String, AiSvgStylePreset, Boolean) -> Unit)? = null,
    onRegenerateVeoVideo: ((AiChatMessage, String, String) -> Unit)? = null,
    onPreviewFile: (UraniumFileArtifact) -> Unit = {},
    onEditFileWithUranium: (UraniumFileArtifact) -> Unit = {},
    onSaveFileToDevice: (UraniumFileArtifact) -> Unit = {},
    onHpsQuickAction: (ThreatQuickAction) -> Unit = {},
    onSubmitPlanAnswers: (String) -> Unit = {},
    onApprovePlan: (com.adamixeraiop.android.eclipsehome.data.model.AiPlanBlueprintPayload) -> Unit = {},
    onRevisePlan: () -> Unit = {}
) {
    val palette = EclipseTheme.palette
    val msgModel = EclipseAiModel.fromId(msg.modelId)

    if (msg.fromUser) {
        // Right-aligned dark rounded-pill user bubble matching the screenshot
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (msg.attachmentLabels.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(msg.attachmentLabels) { lbl ->
                        StatusPill(text = lbl, accentColor = palette.accent)
                    }
                }
            }
            if (msg.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.cardHighlightedColor,
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    androidx.compose.material3.Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.inkPrimary,
                        lineHeight = 24.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }
        }
        return
    }

    // Full-width borderless AI response matching the screenshot
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val isAppCheckErr = remember(msg.failed, msg.text) {
            msg.failed && isAppCheckTokenErrorMessage(msg.text)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiModelLogoAvatar(model = msgModel, size = 18.dp, showBorder = false)
                Text(
                    text = msgModel.shortTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (msg.failed) CrimsonSos else palette.inkSecondary
                )
            }
            if (msg.failed) {
                val lowerErr = msg.text.lowercase()
                val badgeLabel = when {
                    "blaze" in lowerErr || "billing" in lowerErr -> "Blaze Plan Required"
                    isAppCheckErr -> stringResource(R.string.ai_badge_app_check_token)
                    "quota" in lowerErr || "429" in lowerErr -> "Cloud Quota Limit"
                    "timed out" in lowerErr -> "Timed Out"
                    else -> "Request Error"
                }
                StatusPill(
                    text = badgeLabel,
                    accentColor = if ("blaze" in lowerErr || "quota" in lowerErr) AmberWarning else CrimsonSos
                )
            }
        }

        if (msg.text.isNotBlank()) {
            AiMarkdownMessageBody(
                text = msg.text,
                textColor = if (msg.failed) CrimsonSos else palette.inkPrimary
            )
        }

        if (msg.planQuestions != null) {
            AiPlanQuestionsCard(
                payload = msg.planQuestions,
                enabled = !isBusy,
                onSubmitAnswers = onSubmitPlanAnswers
            )
        }

        if (msg.planBlueprint != null) {
            AiPlanBlueprintCard(
                blueprint = msg.planBlueprint,
                enabled = !isBusy,
                onApproveAndExecute = { onApprovePlan(msg.planBlueprint) },
                onRevise = onRevisePlan
            )
        }

            if (msg.failed && (onRetryFailed != null || (isAppCheckErr && onOpenAppCheckDiagnostics != null))) {
                val retryScope = rememberCoroutineScope()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isAppCheckErr && onOpenAppCheckDiagnostics != null) {
                        OutlinedButton(
                            onClick = onOpenAppCheckDiagnostics,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_view_app_check_diagnostics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = stringResource(R.string.ai_view_app_check_diagnostics),
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.ai_view_app_check_diagnostics), color = palette.inkPrimary)
                        }
                    }
                    if (onRetryFailed != null) {
                        OutlinedButton(
                            onClick = {
                                if (isAppCheckErr) {
                                    retryScope.launch {
                                        verifyAppCheckToken(forceRefresh = true)
                                        onRetryFailed()
                                    }
                                } else {
                                    onRetryFailed()
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_retry_failed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = palette.glow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isAppCheckErr) stringResource(R.string.ai_retry_refresh_token) else "Retry",
                                color = palette.glow
                            )
                        }
                    }
                }
            }

            if (msg.generatedImage != null && msg.svgFilePath == null) {
                val context = LocalContext.current
                val betaSnap by com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore
                    .getInstance(context)
                    .state
                    .collectAsStateWithLifecycle()
                val wmEnabled = betaSnap.showMediaWatermark
                val renderedImage = remember(msg.generatedImage, wmEnabled) {
                    com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                        .applyWatermarkToBitmapIfEnabled(msg.generatedImage, wmEnabled)
                }
                Image(
                    bitmap = renderedImage.asImageBitmap(),
                    contentDescription = "AI Generated Artwork",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPremium) {
                        OutlinedButton(onClick = { onSetAsLogo(msg.generatedImage) }) {
                            Text("Set as App Logo", color = palette.glow)
                        }
                    }
                    if (!msg.generatedImageFilePath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                val exportPath = com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                                    .exportBitmapFileWithWatermarkIfEnabled(
                                        context = context,
                                        sourcePath = msg.generatedImageFilePath,
                                        enabled = wmEnabled,
                                        filePrefix = "uranium_img_wm"
                                    )
                                shareGeneratedMediaFile(
                                    context = context,
                                    filePath = exportPath,
                                    mimeType = "image/png",
                                    shareTitle = "Uranium AI Image"
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = palette.glow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", color = palette.glow)
                        }
                    }
                }
            }

            if (msg.audioFilePath != null) {
                UraniumMusicPlayerCard(
                    filePath = msg.audioFilePath,
                    title = msg.audioTitle ?: "Uranium Track",
                    metadata = msg.audioMetadata ?: "Synthesized WAV Audio",
                    lyricsOrScore = msg.audioLyricsOrScore,
                    wavPlayer = wavPlayer,
                    playingAudioPath = playingAudioPath,
                    isAudioPlaying = isAudioPlaying,
                    onToggleAudio = onToggleAudio
                )
            }

            if (msg.svgFilePath != null) {
                AiSvgPreviewCard(
                    filePath = msg.svgFilePath,
                    title = msg.svgTitle ?: "AI Vector Emblem",
                    rationale = msg.svgRationale ?: "",
                    svgMarkup = msg.svgMarkup,
                    pngFilePath = msg.generatedImageFilePath,
                    previewBitmap = msg.generatedImage,
                    styleLabel = msg.svgStyle ?: "Illustration",
                    isBusy = isBusy,
                    onSetAsLogo = if (isPremium || msg.modelId == EclipseAiModel.URANIUM.id || msg.modelId == EclipseAiModel.PORTAL_3_9.id) onSetAsLogo else null,
                    onRefineSvg = onRefineAiSvg?.let { cb ->
                        { instruction, style, transparentBg ->
                            cb(msg, instruction, style, transparentBg)
                        }
                    }
                )
            }

            if (msg.videoFilePath != null) {
                VeoVideoPlayerCard(
                    filePath = msg.videoFilePath,
                    title = msg.videoTitle ?: "Veo 3.1 Clip",
                    specs = msg.videoSpecs ?: "Veo 3.1 · 720p · 16:9",
                    blueprint = msg.videoBlueprint,
                    onOpenEditor = onOpenVideoEditor,
                    onRegenerateOptions = onRegenerateVeoVideo?.let { cb ->
                        { aspect, resolution ->
                            cb(msg, aspect, resolution)
                        }
                    },
                    isBusy = isBusy
                )
            }

            if (msg.videoBlueprint != null && msg.videoFilePath == null) {
                VideoMakerBlueprintCard(
                    blueprint = msg.videoBlueprint,
                    onOpenEditor = onOpenVideoEditor
                )
            }

            if (msg.canvasArtifact != null) {
                UraniumCanvasPreviewCard(artifact = msg.canvasArtifact)
            }

            if (msg.guidedLesson != null) {
                UraniumGuidedLearningCard(lesson = msg.guidedLesson)
            }

            if (msg.securityAuditReport != null) {
                HpsSecurityAuditCard(
                    report = msg.securityAuditReport,
                    onQuickAction = onHpsQuickAction
                )
            }

            if (msg.phishingScanResult != null) {
                HpsPhishingScanCard(scan = msg.phishingScanResult)
            }

            if (msg.fileMalwareReport != null) {
                HpsFileMalwareScanCard(report = msg.fileMalwareReport)
            }

            if (msg.fileArtifacts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    msg.fileArtifacts.forEach { artifact ->
                        UraniumFileArtifactCard(
                            artifact = artifact,
                            onPreview = onPreviewFile,
                            onEditWithUranium = onEditFileWithUranium,
                            onSaveToDevice = onSaveFileToDevice
                        )
                    }
                }
            }

            if (msg.researchSources.isNotEmpty()) {
                val context = LocalContext.current
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.cardHighlightedColor,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("deep_research_sources_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TravelExplore,
                                contentDescription = null,
                                tint = palette.glow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Websites Consulted (${msg.researchSources.size} via ${msg.defaultSearchEngineName ?: "Default Engine"})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                        }

                        msg.researchSources.forEach { source ->
                            var expanded by remember { mutableStateOf(false) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.cardColor,
                                border = BorderStroke(1.dp, palette.hairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { expanded = !expanded }
                                    .testTag("source_card_${source.domain}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = palette.geminiBlueAction.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = source.domain,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.glow,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = source.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.inkPrimary,
                                                maxLines = if (expanded) Int.MAX_VALUE else 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = if (expanded) "Collapse summary" else "Expand summary",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = expanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (source.siteSummary.isNotBlank()) {
                                                Text(
                                                    text = source.siteSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.inkSecondary
                                                )
                                            }
                                            if (source.url.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            runCatching {
                                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source.url)).apply {
                                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                }
                                                                context.startActivity(intent)
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(999.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier.testTag("visit_source_link_${source.domain}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                            contentDescription = null,
                                                            tint = palette.glow,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Visit Webpage", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!msg.deepSearchQuery.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Background Deep Research via ${msg.defaultSearchEngineName ?: "Device Search Engine"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            msg.executedActions.forEach { action ->
                StatusPill(text = "EXECUTED: $action", accentColor = EmeraldSafe)
            }
    }
}



@Composable
private fun GeminiFourPointStar(
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = colors,
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
    }
}

@Composable
private fun AiComposerSection(
    draftState: androidx.compose.runtime.MutableState<String>,
    devices: List<SmartDevice>,
    attachments: List<AttachedAiFile>,
    selectedModel: EclipseAiModel,
    creationMode: UraniumCreationMode?,
    thinkingLevel: EclipseThinkingLevel,
    workMode: AiWorkMode = AiWorkMode.DEFAULT,
    onSelectWorkMode: (AiWorkMode) -> Unit = {},
    walletState: WalletUiState,
    refillCountdown: String,
    defaultSearchEngineName: String,
    readOnlyOffline: Boolean,
    isBusy: Boolean,
    micListening: Boolean,
    lockReasonFor: (EclipseAiModel) -> String?,
    onRemoveAttachment: (String) -> Unit,
    onPreviewAttachment: (AttachedAiFile) -> Unit = {},
    onSelectModel: (EclipseAiModel) -> Unit,
    onSelectCreationMode: (UraniumCreationMode?) -> Unit,
    onOpenPlusSheet: () -> Unit,
    onRequestMic: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onShowGateReason: (EclipseAiModel, String) -> Unit,
    onShowQuotaAlert: (com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState) -> Unit = {},
    onLaunchLive: () -> Unit
) {
    val palette = EclipseTheme.palette
    val draft = draftState.value

    // @ mention smart device chips when typing @
    if (draft.contains("@") && devices.isNotEmpty()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(devices.take(8)) { dev ->
                AssistChip(
                    onClick = {
                        draftState.value = draft.substringBeforeLast("@") + "${dev.name} "
                    },
                    label = { Text("@${dev.name}") }
                )
            }
        }
    }

    // Attached files preview strip
    if (attachments.isNotEmpty()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(attachments, key = { it.id }) { file ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.cardHighlightedColor,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .clickable(enabled = file.fileArtifact != null) { onPreviewAttachment(file) }
                        .testTag("attachment_chip_${file.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(file.previewLabel, style = MaterialTheme.typography.labelSmall, color = palette.inkPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove attachment",
                            tint = palette.inkSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onRemoveAttachment(file.id) }
                        )
                    }
                }
            }
        }
    }

    val activeComposerMode = if (selectedModel != EclipseAiModel.URANIUM && creationMode == UraniumCreationMode.VEO_VIDEO) {
        null
    } else {
        creationMode
    }
    val skillMultiplier = EclipsePlanLimits.skillTokenMultiplier(
        model = selectedModel,
        hasActiveSkill = activeComposerMode != null,
        isCanvasSkill = activeComposerMode == UraniumCreationMode.AUTO_CHAT
    )
    val totalMultiplier = skillMultiplier * thinkingLevel.tokenMultiplier
    val typedTokens = remember(draft, attachments.size) {
        EclipsePlanLimits.countLetterTokens(draft, attachments.size)
    }
    val effectiveTokens = remember(typedTokens, skillMultiplier, thinkingLevel) {
        EclipsePlanLimits.effectiveTokenCost(typedTokens, skillMultiplier, thinkingLevel)
    }
    val availableTokens = remember(selectedModel, walletState) {
        walletState.effectiveRemainingFor(selectedModel)
    }
    val modelCurrencyRemaining = remember(selectedModel, walletState) {
        walletState.remainingModelCurrency(selectedModel)
    }
    val isStoppedByLimit = !walletState.isFullPremium && availableTokens != null && availableTokens <= 0L
    val isOverLimit = !walletState.isFullPremium && availableTokens != null && effectiveTokens.toLong() > availableTokens

    // Live multiplicative token meter & 24h/8h limit-triggered reset countdown
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val selectedModelCap = remember(selectedModel, walletState.tier) {
            walletState.capForModel(selectedModel)
        }
        val selectedCapFmt = remember(selectedModelCap) {
            selectedModelCap?.let { EclipsePlanLimits.formatCompactTokenCount(it) } ?: "∞"
        }
        val windowHours = walletState.tokenResetWindowHours
        val multLabel = if (totalMultiplier > 1) " ×$totalMultiplier" else ""
        val meterText = when {
            walletState.isFullPremium ->
                "${selectedModel.shortTitle} • $typedTokens letters$multLabel • Unlimited Premium"
            selectedModel == EclipseAiModel.CARBON ->
                "Carbon • $typedTokens letters$multLabel • Unlimited app guide"
            !walletState.canAccessModel(selectedModel) ->
                if (selectedModel.minimumTier == com.adamixeraiop.android.eclipsehome.data.model.EclipseTier.PREMIUM_FULL) {
                    "${selectedModel.shortTitle} • Full Premium required"
                } else {
                    "${selectedModel.shortTitle} • Premium-Lite required"
                }
            isStoppedByLimit -> {
                val resetPart = if (refillCountdown.isNotBlank()) "Resets in $refillCountdown" else "Resets in ${windowHours}h"
                "${selectedModel.shortTitle} stopped • 0 / $selectedCapFmt • $resetPart"
            }
            isOverLimit -> {
                val availFmt = EclipsePlanLimits.formatCompactTokenCount(availableTokens)
                "Over limit: $effectiveTokens tok ($typedTokens×$totalMultiplier) > $availFmt left"
            }
            else -> {
                val availFmt = availableTokens?.let { EclipsePlanLimits.formatCompactTokenCount(it) } ?: "∞"
                val tierLabel = if (walletState.hasPremiumLiteOrFull) "Lite" else "Free"
                "${selectedModel.shortTitle} • $effectiveTokens tok$multLabel • $availFmt / $selectedCapFmt $tierLabel (${windowHours}h)"
            }
        }
        Text(
            text = meterText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isStoppedByLimit || isOverLimit) CrimsonSos else palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .testTag("ai_token_meter")
        )
        if (isStoppedByLimit && selectedModel != EclipseAiModel.CARBON) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Use Carbon",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.glow,
                modifier = Modifier
                    .clickable { onSelectModel(EclipseAiModel.CARBON) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }

    // Bottom Floating Composer Card (with dismissible mode chip on any model)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        color = palette.geminiComposerBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isStoppedByLimit || isOverLimit) CrimsonSos.copy(alpha = 0.65f) else palette.hairline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 10.dp,
                    top = if (activeComposerMode != null) 10.dp else 6.dp,
                    bottom = 6.dp
                )
        ) {
            if (workMode == AiWorkMode.PLAN && activeComposerMode == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.geminiBlueAction.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("active_plan_mode_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            Text(
                                text = "Plan Mode",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.glow
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(palette.inkPrimary)
                                    .clickable { onSelectWorkMode(AiWorkMode.DEFAULT) }
                                    .testTag("clear_plan_mode_chip"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Switch back to Default mode",
                                    tint = palette.geminiComposerBg,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (activeComposerMode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("active_uranium_mode_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                        ) {
                            Icon(
                                imageVector = uraniumModeIcon(activeComposerMode),
                                contentDescription = null,
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (skillMultiplier > 1) {
                                    "${uraniumModeShortLabel(activeComposerMode)} • ×${skillMultiplier}"
                                } else {
                                    uraniumModeShortLabel(activeComposerMode)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(palette.inkPrimary)
                                    .clickable { onSelectCreationMode(null) }
                                    .testTag("clear_uranium_mode_chip"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear active mode",
                                    tint = palette.geminiComposerBg,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    if (activeComposerMode == UraniumCreationMode.DEEP_RESEARCH) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.geminiBlueAction.copy(alpha = 0.16f),
                            modifier = Modifier.testTag("composer_default_search_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Background $defaultSearchEngineName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.glow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeComposerMode == null) {
                    IconButton(
                        onClick = onOpenPlusSheet,
                        enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                        modifier = Modifier.testTag("ai_attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Attachments, modes and skills",
                            tint = if (isStoppedByLimit) palette.inkSecondary else palette.inkPrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = when {
                                readOnlyOffline -> "Offline cached mode"
                                isStoppedByLimit -> "${selectedModel.shortTitle} stopped — 0 tokens left"
                                workMode == AiWorkMode.PLAN -> "Ask to plan — I'll ask questions first…"
                                selectedModel == EclipseAiModel.URANIUM -> uraniumComposerPlaceholder(activeComposerMode, defaultSearchEngineName)
                                selectedModel == EclipseAiModel.LIGHT_3_5 -> "Describe your video project for CapCut or InShot…"
                                selectedModel == EclipseAiModel.WAVE_3_7 -> "Describe audio to edit, mix, or compose with Wave…"
                                selectedModel == EclipseAiModel.PORTAL_3_9 -> "Create an image, coach a photo, or edit with Portal…"
                                selectedModel == EclipseAiModel.HPS_4_5 -> "Ask H.P.S to audit, scan a link, or inspect a file…"
                                selectedModel == EclipseAiModel.OMNIMATER_4_7 -> "Code, debug, or craft a Canvas deliverable…"
                                selectedModel == EclipseAiModel.ENERGY_4_9 -> "Check power draw, Eco Mode, or peak schedules…"
                                else -> "Ask ${selectedModel.shortTitle}…"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isStoppedByLimit) CrimsonSos else palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draftState.value = it },
                        enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.inkPrimary),
                        cursorBrush = SolidColor(palette.glow),
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_prompt_input")
                    )
                }

                if (activeComposerMode == null) {
                    IconButton(
                        onClick = onRequestMic,
                        enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                        modifier = Modifier.testTag("ai_mic_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Voice input",
                            tint = when {
                                micListening -> CrimsonSos
                                isStoppedByLimit -> palette.inkSecondary
                                else -> palette.inkPrimary
                            }
                        )
                    }

                    val hasSendContent = draft.isNotBlank() || attachments.isNotEmpty()
                    if (hasSendContent) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(if (isStoppedByLimit || isOverLimit) CrimsonSos else palette.geminiBlueAction)
                                .clickable(enabled = !readOnlyOffline && !isBusy) {
                                    if (isStoppedByLimit || isOverLimit) {
                                        val alert = com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState.fromWallet(
                                            wallet = walletState,
                                            model = selectedModel,
                                            requiredTokens = effectiveTokens.toLong()
                                        )
                                        if (alert != null) {
                                            onShowQuotaAlert(alert)
                                        } else {
                                            onShowGateReason(
                                                selectedModel,
                                                lockReasonFor(selectedModel)
                                                    ?: "${selectedModel.displayName} stopped: token limit reached."
                                            )
                                        }
                                    } else {
                                        val prompt = draftState.value
                                        draftState.value = ""
                                        onSendPrompt(prompt)
                                    }
                                }
                                .testTag("ai_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isStoppedByLimit) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send prompt",
                                tint = WhitePure
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(palette.geminiBlueAction)
                                .clickable(enabled = !readOnlyOffline, onClick = onLaunchLive)
                                .testTag("ai_live_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Eclipse AI Live",
                                tint = WhitePure
                            )
                        }
                    }
                }
            }

            if (activeComposerMode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenPlusSheet,
                        enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                        modifier = Modifier.testTag("ai_attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Attachments, modes and skills",
                            tint = if (isStoppedByLimit) palette.inkSecondary else palette.inkPrimary
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRequestMic,
                            enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                            modifier = Modifier.testTag("ai_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice input",
                                tint = when {
                                    micListening -> CrimsonSos
                                    isStoppedByLimit -> palette.inkSecondary
                                    else -> palette.inkPrimary
                                }
                            )
                        }

                        val hasSendContent = draft.isNotBlank() || attachments.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasSendContent -> palette.cardHighlightedColor
                                        isStoppedByLimit || isOverLimit -> CrimsonSos
                                        else -> palette.geminiBlueAction
                                    }
                                )
                                .clickable(enabled = !readOnlyOffline && !isBusy) {
                                    if (hasSendContent) {
                                        if (isStoppedByLimit || isOverLimit) {
                                            val alert = com.adamixeraiop.android.eclipsehome.ui.components.QuotaLimitAlertState.fromWallet(
                                                wallet = walletState,
                                                model = selectedModel,
                                                requiredTokens = effectiveTokens.toLong()
                                            )
                                            if (alert != null) {
                                                onShowQuotaAlert(alert)
                                            } else {
                                                onShowGateReason(
                                                    selectedModel,
                                                    lockReasonFor(selectedModel)
                                                        ?: "${selectedModel.displayName} stopped: token limit reached."
                                                )
                                            }
                                        } else {
                                            val prompt = draftState.value
                                            draftState.value = ""
                                            onSendPrompt(prompt)
                                        }
                                    } else {
                                        onLaunchLive()
                                    }
                                }
                                .testTag(if (hasSendContent) "ai_send_button" else "ai_live_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    hasSendContent && isStoppedByLimit -> Icons.Rounded.Lock
                                    hasSendContent -> Icons.AutoMirrored.Rounded.Send
                                    else -> Icons.Rounded.GraphicEq
                                },
                                contentDescription = if (hasSendContent) "Send prompt" else "Eclipse AI Live",
                                tint = if (hasSendContent) WhitePure else palette.inkPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
