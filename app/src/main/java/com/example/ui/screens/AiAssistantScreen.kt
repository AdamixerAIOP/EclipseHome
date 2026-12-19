package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.DeviceSearchEngineHelper
import com.example.core.EclipseAccessibilityService
import com.example.core.EclipseLiveCoordinator
import com.example.core.WavPreviewPlayer
import com.example.data.ai.UraniumCreationMode
import com.example.data.model.AiSkill
import com.example.data.model.AiSvgStylePreset
import com.example.data.model.AttachedAiFile
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.SmartDevice
import com.example.data.model.WalletUiState
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.StatusPill
import com.example.data.model.VideoEditorApp
import com.example.core.UraniumFileEngine
import com.example.data.model.UraniumFileArtifact
import com.example.ui.components.UraniumCanvasPreviewCard
import com.example.ui.components.UraniumFileArtifactCard
import com.example.ui.components.UraniumFilePreviewDialog
import com.example.ui.components.UraniumGuidedLearningCard
import com.example.ui.components.UraniumMusicPlayerCard
import com.example.ui.components.AiSvgPreviewCard
import com.example.ui.components.VeoVideoPlayerCard
import com.example.ui.components.VideoMakerBlueprintCard
import com.example.ui.components.shareGeneratedMediaFile
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AiAssistantScreen(
    userDisplayName: String,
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
    onAttachBitmap: (Bitmap) -> Unit = {},
    onAttachAudioFile: (File, String) -> Unit = { _, _ -> },
    onAttachEditedBitmap: (Bitmap, String) -> Unit = { _, _ -> },
    onRemoveAttachment: (String) -> Unit,
    onNewChat: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onSendLiveTurn: (String, Bitmap?, Bitmap?, (String) -> Unit) -> Unit,
    onSetGeneratedLogoBadge: (Bitmap) -> Unit,
    onOpenStudioSection: (StudioSheetSection) -> Unit,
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
    var showLiveDialog by remember { mutableStateOf(false) }
    var micListening by remember { mutableStateOf(false) }
    var showMediaDeckInChat by remember { mutableStateOf(false) }
    var activePreviewArtifact by remember { mutableStateOf<Pair<String?, UraniumFileArtifact>?>(null) }
    var pendingSaveArtifact by remember { mutableStateOf<UraniumFileArtifact?>(null) }
    val canUseUraniumAllFiles = selectedModel == EclipseAiModel.URANIUM && walletState.isFullPremium

    val listState = rememberLazyListState()
    val effectiveBottomPadding = if (isImeVisible) 2.dp else extraBottomPadding
    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

    val wavPlayer = remember { WavPreviewPlayer() }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }

    var speechRecognizer by remember(context) { mutableStateOf<SpeechRecognizer?>(null) }
    val startVoiceDictation: () -> Unit = {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                speechRecognizer = it
            }
            triggerVoiceDictation(recognizer, { micListening = it }, { draftState.value = it })
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            wavPlayer.stop()
            speechRecognizer?.destroy()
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
        if (canUseUraniumAllFiles) {
            multiFilePicker.launch(arrayOf("*/*"))
        } else {
            pendingGateReason = EclipseAiModel.URANIUM to
                "Access to All Files (multi-file explorer, read/create/edit any extension, previews, PDF, ZIP & source bundles) is exclusive to Eclipse AI 5 Uranium on Full Premium."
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

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceDictation()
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

    val refillMinutes = remember(walletState.nextTokenRefillEpochMs) {
        val diff = walletState.nextTokenRefillEpochMs - System.currentTimeMillis()
        if (diff <= 0L) 0 else ((diff / 60_000L).toInt().coerceAtLeast(1))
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

                        // 8-Model Dropdown Menu with custom AI logos
                        DropdownMenu(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false },
                            modifier = Modifier
                                .width(332.dp)
                                .background(palette.geminiMenuBg)
                        ) {
                            if (!walletState.isPremium) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Free Pool: ${walletState.freeTokensRemaining} / ${EclipsePlanLimits.FREE_SHARED_TOKEN_CAP} tokens (1 letter = 1 token)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (walletState.freeTokensRemaining > 0) palette.accent else CrimsonSos
                                    )
                                    Text(
                                        text = if (walletState.freeTokensRemaining <= 0) {
                                            "Models 2–4 stopped • Resets to 1,000 in ~${refillMinutes}m"
                                        } else if (refillMinutes > 0) {
                                            "Resets to 1,000 in ~${refillMinutes}m"
                                        } else {
                                            "Refill ready now"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }

                            EclipseAiModel.entries.forEach { model ->
                                val isSelected = model == selectedModel
                                val locked = isModelLocked(model)
                                val modelRem = walletState.remainingModelCurrency(model)
                                val modelUsed = walletState.usedForModel(model)
                                val capacityText = when {
                                    walletState.isFullPremium -> {
                                        if (model.displayEngineBadge.isNotBlank()) "Unlimited (Premium) • ${model.displayEngineBadge}"
                                        else "Unlimited (Premium)"
                                    }
                                    model == EclipseAiModel.CARBON -> model.statedCapacityBadge
                                    model.isCreativeLiteModel && walletState.hasPremiumLiteOrFull -> {
                                        val remFmt = modelRem?.let { NumberFormat.getIntegerInstance(Locale.US).format(it) } ?: "0"
                                        val engineSuffix = if (model.displayEngineBadge.isNotBlank()) " • ${model.displayEngineBadge}" else ""
                                        "$remFmt left • Lite$engineSuffix"
                                    }
                                    model.minimumTier == com.example.data.model.EclipseTier.PREMIUM_FULL -> "Requires Full Premium"
                                    model.requiresPremium -> {
                                        val engineSuffix = if (model.displayEngineBadge.isNotBlank()) " • ${model.displayEngineBadge}" else ""
                                        "Requires Premium-Lite or Pro$engineSuffix"
                                    }
                                    modelRem != null && modelUsed > 0L ->
                                        "${NumberFormat.getIntegerInstance(Locale.US).format(modelRem)} left • ${model.statedCapacityBadge}"
                                    else -> model.statedCapacityBadge
                                }
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("model_option_${model.id}"),
                                    leadingIcon = {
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
                                    text = {
                                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                            Text(
                                                text = model.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (locked) palette.inkSecondary else palette.inkPrimary
                                            )
                                            Text(
                                                text = model.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (locked && model.usesSharedFreePool && !walletState.isFullPremium && walletState.freeTokensRemaining <= 0) {
                                                    "Stopped • 0 / ${NumberFormat.getIntegerInstance(Locale.US).format(walletState.sharedPoolCap)} tokens left"
                                                } else capacityText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    locked && model.usesSharedFreePool && !walletState.isFullPremium -> CrimsonSos
                                                    model.requiresPremium -> palette.glow
                                                    else -> palette.accent
                                                }
                                            )
                                        }
                                    },
                                    onClick = {
                                        showModelMenu = false
                                        val reason = lockReasonFor(model)
                                        if (reason != null) {
                                            pendingGateReason = model to reason
                                        } else {
                                            onSelectModel(model)
                                        }
                                    }
                                )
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
                    Button(
                        onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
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
                            text = if (walletState.isPremium) "${walletState.coins} ★ Pro"
                            else stringResource(R.string.upgrade_your_plan),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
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
                                EclipseAiModel.URANIUM -> listOf(
                                    "Add a custom function to a device",
                                    "Run Deep Research on Matter smart bulbs",
                                    "Launch a Guided Learning automation lesson"
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(starters) { prompt ->
                                AssistChip(
                                    onClick = { if (!readOnlyOffline) onSendPrompt(prompt) },
                                    label = { Text(prompt, maxLines = 1) }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                isPremium = walletState.isPremium,
                                isBusy = isBusy,
                                onOpenVideoEditor = onOpenVideoEditor,
                                onRefineAiSvg = onRefineAiSvg,
                                onRegenerateVeoVideo = onRegenerateVeoVideo,
                                onPreviewFile = { artifact -> activePreviewArtifact = msg.id to artifact },
                                onEditFileWithUranium = { artifact ->
                                    if (canUseUraniumAllFiles) {
                                        onEditFileArtifact(artifact)
                                        onShowFileNotice("Attached ${artifact.fileName} in File Studio — describe your edits.")
                                    } else {
                                        launchAllFilesPickerOrGate()
                                    }
                                },
                                onSaveFileToDevice = triggerSaveArtifact
                            )
                        }

                        when (inputState) {
                            is AiInputState.Thinking -> item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = palette.cardColor,
                                    border = BorderStroke(1.dp, palette.hairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.glow)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("${selectedModel.shortTitle} is thinking…", color = palette.glow)
                                    }
                                }
                            }

                            is AiInputState.Streaming -> item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = palette.cardHighlightedColor,
                                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(selectedModel.displayName, style = MaterialTheme.typography.labelSmall, color = palette.glow)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(inputState.partialText, style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                                    }
                                }
                            }

                            else -> Unit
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
                            TextButton(onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) }) {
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

            // Uranium-only subtle trigger strip (All Files + Studio modes for Full Premium)
            if (selectedModel == EclipseAiModel.URANIUM) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dedicated All Files multi-file explorer button (Uranium + Full Premium)
                    Surface(
                        onClick = launchAllFilesPickerOrGate,
                        shape = RoundedCornerShape(999.dp),
                        color = if (canUseUraniumAllFiles) palette.geminiBlueAction.copy(alpha = 0.16f) else palette.cardColor,
                        border = BorderStroke(
                            1.dp,
                            if (canUseUraniumAllFiles) palette.geminiBlueAction.copy(alpha = 0.55f) else palette.hairline
                        ),
                        modifier = Modifier.testTag("uranium_all_files_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (canUseUraniumAllFiles) Icons.Rounded.FolderOpen else Icons.Rounded.Lock,
                                contentDescription = "Open All Files explorer",
                                tint = if (canUseUraniumAllFiles) palette.glow else palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "All Files",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canUseUraniumAllFiles) palette.inkPrimary else palette.inkSecondary
                            )
                        }
                    }

                    if (walletState.isFullPremium && creationMode == null) {
                        Surface(
                            onClick = { showPlusSheet = true },
                            shape = RoundedCornerShape(999.dp),
                            color = palette.cardColor,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.testTag("uranium_studio_mode_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Modes & Skills",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                    if (walletState.isFullPremium && creationMode != null && messages.isNotEmpty()) {
                        Surface(
                            onClick = { showGalleryOverlay = !showGalleryOverlay },
                            shape = RoundedCornerShape(999.dp),
                            color = if (showGalleryOverlay) palette.geminiBlueAction.copy(alpha = 0.18f) else palette.cardColor,
                            border = BorderStroke(1.dp, if (showGalleryOverlay) palette.geminiBlueAction else palette.hairline),
                            modifier = Modifier.testTag("uranium_toggle_ideas_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showGalleryOverlay) "Back to Chat" else "Ideas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkPrimary
                                )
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
                walletState = walletState,
                refillMinutes = refillMinutes,
                defaultSearchEngineName = defaultSearchEngineName,
                readOnlyOffline = readOnlyOffline,
                isBusy = isBusy,
                micListening = micListening,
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
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        startVoiceDictation()
                    }
                },
                onSendPrompt = onSendPrompt,
                onShowGateReason = { model, reason -> pendingGateReason = model to reason },
                onLaunchLive = {
                    if (!walletState.isFullPremium) {
                        pendingGateReason = EclipseAiModel.URANIUM to
                            "Eclipse AI Live (Camera, Screen Share, Mic & File Import) is included in EclipseHome Premium."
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
            isUraniumSelected = selectedModel == EclipseAiModel.URANIUM && walletState.isFullPremium,
            creationMode = if (selectedModel == EclipseAiModel.URANIUM && walletState.isFullPremium) creationMode else null,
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
                if (canUseUraniumAllFiles) {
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
            title = { Text("${gatedModel.displayName} Locked") },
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
                            onOpenStudioSection(StudioSheetSection.PLANS_COINS)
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
                if (canUseUraniumAllFiles) multiFilePicker.launch(arrayOf("*/*"))
                else anyFilePicker.launch(arrayOf("*/*"))
            },
            onSendLiveTurn = onSendLiveTurn,
            onDismiss = { showLiveDialog = false }
        )
    }

    activePreviewArtifact?.let { (messageId, artifact) ->
        UraniumFilePreviewDialog(
            artifact = artifact,
            onDismiss = { activePreviewArtifact = null },
            onEditWithUranium = { art ->
                if (canUseUraniumAllFiles) {
                    onEditFileArtifact(art)
                    onShowFileNotice("Attached ${art.fileName} in File Studio — describe your edits.")
                } else {
                    launchAllFilesPickerOrGate()
                }
            },
            onSaveToDevice = triggerSaveArtifact,
            onSaveInlineText = { art, newText, onDone ->
                onSaveFileArtifactInline(messageId, art, newText) { msg ->
                    onDone(msg)
                }
            }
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
    isPremium: Boolean,
    isBusy: Boolean = false,
    onOpenVideoEditor: (VideoEditorApp) -> Unit = {},
    onRefineAiSvg: ((AiChatMessage, String, AiSvgStylePreset, Boolean) -> Unit)? = null,
    onRegenerateVeoVideo: ((AiChatMessage, String, String) -> Unit)? = null,
    onPreviewFile: (UraniumFileArtifact) -> Unit = {},
    onEditFileWithUranium: (UraniumFileArtifact) -> Unit = {},
    onSaveFileToDevice: (UraniumFileArtifact) -> Unit = {}
) {
    val palette = EclipseTheme.palette
    val msgModel = EclipseAiModel.fromId(msg.modelId)
    val modelLabel = msgModel.displayName
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (msg.fromUser) palette.primaryDeep.copy(alpha = 0.16f) else palette.cardColor,
        border = BorderStroke(1.dp, if (msg.failed) CrimsonSos.copy(alpha = 0.5f) else palette.hairline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!msg.fromUser) {
                        AiModelLogoAvatar(model = msgModel, size = 18.dp, showBorder = false)
                    }
                    Text(
                        text = if (msg.fromUser) "YOU" else modelLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.failed) CrimsonSos else palette.glow
                    )
                }
                if (msg.failed) {
                    val lowerErr = msg.text.lowercase()
                    val badgeLabel = when {
                        "blaze" in lowerErr || "billing" in lowerErr -> "Blaze Plan Required"
                        "app check" in lowerErr || "403" in lowerErr -> "App Check 403"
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

            if (msg.attachmentLabels.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(msg.attachmentLabels) { lbl ->
                        StatusPill(text = lbl, accentColor = palette.accent)
                    }
                }
            }

            if (msg.text.isNotBlank()) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.inkPrimary
                )
            }

            if (msg.failed && onRetryFailed != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onRetryFailed,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("ai_retry_failed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", color = palette.glow)
                    }
                }
            }

            if (msg.generatedImage != null && msg.svgFilePath == null) {
                val context = LocalContext.current
                Image(
                    bitmap = msg.generatedImage.asImageBitmap(),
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
                                shareGeneratedMediaFile(
                                    context = context,
                                    filePath = msg.generatedImageFilePath,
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
    walletState: WalletUiState,
    refillMinutes: Int,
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

    val typedTokens = remember(draft, attachments.size) {
        EclipsePlanLimits.countLetterTokens(draft, attachments.size)
    }
    val availableTokens = remember(selectedModel, walletState) {
        walletState.effectiveRemainingFor(selectedModel)
    }
    val modelCurrencyRemaining = remember(selectedModel, walletState) {
        walletState.remainingModelCurrency(selectedModel)
    }
    val isStoppedByLimit = !walletState.isFullPremium && availableTokens != null && availableTokens <= 0L
    val isOverLimit = !walletState.isFullPremium && availableTokens != null && typedTokens.toLong() > availableTokens

    // Live 1-token = 1-letter meter & Stop Indicator
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val poolCapFmt = remember(walletState.sharedPoolCap) {
            NumberFormat.getIntegerInstance(Locale.US).format(walletState.sharedPoolCap)
        }
        val meterText = when {
            walletState.isFullPremium ->
                "${selectedModel.shortTitle} • $typedTokens letters • Unlimited Premium"
            selectedModel == EclipseAiModel.CARBON ->
                "Carbon • $typedTokens letters • Unlimited app guide"
            selectedModel.minimumTier == com.example.data.model.EclipseTier.PREMIUM_FULL ->
                "${selectedModel.shortTitle} • Full Premium required"
            selectedModel.isCreativeLiteModel && walletState.hasPremiumLiteOrFull -> {
                val remFmt = availableTokens?.let { NumberFormat.getIntegerInstance(Locale.US).format(it) } ?: "0"
                val capFmt = "1,000,000"
                if (isStoppedByLimit) {
                    "${selectedModel.shortTitle} stopped • 0 / $capFmt Lite tokens left"
                } else {
                    "${selectedModel.shortTitle} • $typedTokens letters • $remFmt / $capFmt Lite left"
                }
            }
            isStoppedByLimit ->
                "${selectedModel.shortTitle} stopped • 0 / $poolCapFmt tokens left (~${refillMinutes}m reset)"
            isOverLimit ->
                "Over limit: $typedTokens letters > $availableTokens left (1 token = 1 letter)"
            else -> {
                val modelRemLabel = modelCurrencyRemaining?.let {
                    NumberFormat.getIntegerInstance(Locale.US).format(it)
                } ?: "∞"
                "$typedTokens letters = $typedTokens tokens • $availableTokens / $poolCapFmt left (Model: $modelRemLabel)"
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

    // Bottom Floating Composer Card (with dismissible mode chip in Uranium mode)
    val activeComposerMode = if (selectedModel == EclipseAiModel.URANIUM) creationMode else null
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
                                text = uraniumModeShortLabel(activeComposerMode),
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
                                selectedModel == EclipseAiModel.URANIUM -> uraniumComposerPlaceholder(activeComposerMode, defaultSearchEngineName)
                                selectedModel == EclipseAiModel.LIGHT_3_5 -> "Describe your video project for CapCut or InShot…"
                                selectedModel == EclipseAiModel.WAVE_3_7 -> "Describe audio to edit, mix, or compose with Wave…"
                                selectedModel == EclipseAiModel.PORTAL_3_9 -> "Create an image, coach a photo, or edit with Portal…"
                                else -> "Ask ${selectedModel.shortTitle} • Try @ for devices…"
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
                                    if (isStoppedByLimit) {
                                        onShowGateReason(
                                            selectedModel,
                                            lockReasonFor(selectedModel)
                                                ?: "${selectedModel.displayName} stopped: token limit reached."
                                        )
                                    } else {
                                        val prompt = draftState.value
                                        if (!isOverLimit) {
                                            draftState.value = ""
                                        }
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
                                        if (isStoppedByLimit) {
                                            onShowGateReason(
                                                selectedModel,
                                                lockReasonFor(selectedModel)
                                                    ?: "${selectedModel.displayName} stopped: token limit reached."
                                            )
                                        } else {
                                            val prompt = draftState.value
                                            if (!isOverLimit) {
                                                draftState.value = ""
                                            }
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

private fun triggerVoiceDictation(
    recognizer: SpeechRecognizer,
    onListening: (Boolean) -> Unit,
    onResult: (String) -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    }
    recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
        override fun onReadyForSpeech(params: android.os.Bundle?) = onListening(true)
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = onListening(false)
        override fun onError(error: Int) = onListening(false)
        override fun onResults(results: android.os.Bundle?) {
            onListening(false)
            val txt = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!txt.isNullOrBlank()) onResult(txt)
        }
        override fun onPartialResults(partialResults: android.os.Bundle?) {
            val txt = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!txt.isNullOrBlank()) onResult(txt)
        }
        override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
    })
    recognizer.startListening(intent)
}
