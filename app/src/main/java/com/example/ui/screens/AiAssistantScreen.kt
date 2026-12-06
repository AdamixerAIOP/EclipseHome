package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import java.text.NumberFormat
import java.util.Locale
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.EclipseAccessibilityService
import com.example.core.WavPreviewPlayer
import com.example.data.ai.UraniumCreationMode
import com.example.data.model.AttachedAiFile
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.SmartDevice
import com.example.data.model.WalletUiState
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import kotlinx.coroutines.delay

@Composable
fun AiAssistantScreen(
    userDisplayName: String,
    customBadgeBase64: String,
    selectedModel: EclipseAiModel,
    creationMode: UraniumCreationMode,
    attachments: List<AttachedAiFile>,
    messages: List<AiChatMessage>,
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    devices: List<SmartDevice>,
    walletState: WalletUiState,
    readOnlyOffline: Boolean,
    isModelLocked: (EclipseAiModel) -> Boolean,
    lockReasonFor: (EclipseAiModel) -> String?,
    onSelectModel: (EclipseAiModel) -> Unit,
    onSelectCreationMode: (UraniumCreationMode) -> Unit,
    onAttachFileUri: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onNewChat: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onSendLiveTurn: (String, Bitmap?, Bitmap?, (String) -> Unit) -> Unit,
    onSetGeneratedLogoBadge: (Bitmap) -> Unit,
    onOpenStudioSection: (StudioSheetSection) -> Unit,
    extraBottomPadding: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    var draft by remember { mutableStateOf("") }
    var showModelMenu by remember { mutableStateOf(false) }
    var pendingGateReason by remember { mutableStateOf<Pair<EclipseAiModel, String>?>(null) }
    var showLiveDialog by remember { mutableStateOf(false) }
    var micListening by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val effectiveBottomPadding = maxOf(extraBottomPadding, imeBottom + 8.dp)
    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

    val wavPlayer = remember { WavPreviewPlayer() }
    var playingAudioPath by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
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

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && speechRecognizer != null) {
            triggerVoiceDictation(speechRecognizer, { micListening = it }, { draft = it })
        }
    }

    LaunchedEffect(messages.size, inputState) {
        if (messages.isNotEmpty()) {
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
                        onClick = { onOpenStudioSection(StudioSheetSection.HISTORY) },
                        modifier = Modifier.testTag("ai_menu_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Menu, Themes & History",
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

                        // 5-Model Dropdown Menu matching Screenshot #2
                        DropdownMenu(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false },
                            modifier = Modifier
                                .width(320.dp)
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
                                    model.requiresPremium && walletState.isPremium -> "Unlimited (Premium)"
                                    !walletState.isPremium && modelRem != null && modelUsed > 0L ->
                                        "${NumberFormat.getIntegerInstance(Locale.US).format(modelRem)} left • ${model.statedCapacityBadge}"
                                    else -> model.statedCapacityBadge
                                }
                                DropdownMenuItem(
                                    modifier = Modifier.testTag("model_option_${model.id}"),
                                    leadingIcon = {
                                        when {
                                            isSelected -> Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = palette.inkPrimary
                                            )
                                            locked -> Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = palette.inkSecondary
                                            )
                                            else -> Spacer(modifier = Modifier.size(20.dp))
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
                                                color = palette.inkSecondary
                                            )
                                            Text(
                                                text = if (locked && model.usesSharedFreePool && !walletState.isPremium && walletState.freeTokensRemaining <= 0) {
                                                    "Stopped • 0 / 1,000 Free tokens left"
                                                } else capacityText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    locked && model.usesSharedFreePool && !walletState.isPremium -> CrimsonSos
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

                // Rounded Blue "Upgrade your plan" button + Custom Logo / Profile Avatar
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clickable { onOpenStudioSection(StudioSheetSection.APPEARANCE) }
                            .testTag("ai_profile_logo_button")
                    ) {
                        EclipseBadgeOrb(size = 34.dp, customBadgeBase64 = customBadgeBase64)
                    }
                }
            }

            // Main Chat or Gemini Zero-State Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty() && (inputState is AiInputState.Idle || inputState is AiInputState.Error)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        GeminiFourPointStar(
                            colors = listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFFBBC05), Color(0xFFEA4335)),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Ask anything, $shortName!",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp),
                            fontWeight = FontWeight.Normal,
                            color = palette.inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("ai_zero_greeting")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${selectedModel.displayName} • ${selectedModel.statedCapacityBadge}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))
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
                                EclipseAiModel.RADIUM -> listOf(
                                    "Open Quick Settings on my phone",
                                    "Check my visible screen and smart home"
                                )
                                EclipseAiModel.URANIUM -> listOf(
                                    "Add a custom function to a device",
                                    "Generate a futuristic EclipseHome logo",
                                    "Compose a chill synthwave track"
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
                        items(messages, key = { it.id }) { msg ->
                            AiMessageCard(
                                msg = msg,
                                playingAudioPath = playingAudioPath,
                                isAudioPlaying = isAudioPlaying,
                                onToggleAudio = { path ->
                                    wavPlayer.togglePlay(path) { playing, active ->
                                        isAudioPlaying = playing
                                        playingAudioPath = active
                                    }
                                },
                                onSetAsLogo = onSetGeneratedLogoBadge,
                                isPremium = walletState.isPremium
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

            // Uranium Studio Mode Chips (when Uranium is selected)
            if (selectedModel == EclipseAiModel.URANIUM) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = listOf(
                        Triple(UraniumCreationMode.AUTO_CHAT, "Chat & Code", Icons.Rounded.Code),
                        Triple(UraniumCreationMode.IMAGE_OR_LOGO, "Image / Logo", Icons.Rounded.Image),
                        Triple(UraniumCreationMode.MUSIC, "Music WAV", Icons.Rounded.MusicNote),
                        Triple(UraniumCreationMode.VIDEO, "Video", Icons.Rounded.Movie),
                        Triple(UraniumCreationMode.DEEP_RESEARCH, "Deep Research", Icons.Rounded.Science)
                    )
                    items(modes) { (mode, label, icon) ->
                        FilterChip(
                            selected = creationMode == mode,
                            onClick = { onSelectCreationMode(mode) },
                            label = { Text(label) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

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
                                draft = draft.substringBeforeLast("@") + "${dev.name} "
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
                            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f))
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
            val isStoppedByLimit = availableTokens != null && availableTokens <= 0L
            val isOverLimit = availableTokens != null && typedTokens.toLong() > availableTokens

            // Live 1-token = 1-letter meter & Stop Indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val meterText = when {
                    walletState.isPremium ->
                        "${selectedModel.shortTitle} • $typedTokens letters • Unlimited Premium"
                    selectedModel == EclipseAiModel.CARBON ->
                        "Carbon • $typedTokens letters • Unlimited app guide"
                    isStoppedByLimit ->
                        "${selectedModel.shortTitle} stopped • 0 / ${EclipsePlanLimits.FREE_SHARED_TOKEN_CAP} tokens left (~${refillMinutes}m reset)"
                    isOverLimit ->
                        "Over limit: $typedTokens letters > $availableTokens left (1 token = 1 letter)"
                    else -> {
                        val modelRemLabel = modelCurrencyRemaining?.let {
                            NumberFormat.getIntegerInstance(Locale.US).format(it)
                        } ?: "∞"
                        "$typedTokens letters = $typedTokens tokens • $availableTokens / ${EclipsePlanLimits.FREE_SHARED_TOKEN_CAP} left (Model: $modelRemLabel)"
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

            // Bottom Gemini-style Rounded Pill Composer matching Screenshots #1 & #2
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(32.dp),
                color = palette.geminiComposerBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isStoppedByLimit || isOverLimit) CrimsonSos.copy(alpha = 0.65f) else palette.hairline
                ),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { anyFilePicker.launch(arrayOf("*/*")) },
                        enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                        modifier = Modifier.testTag("ai_attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Import any file",
                            tint = if (isStoppedByLimit) palette.inkSecondary else palette.inkPrimary
                        )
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
                                    selectedModel == EclipseAiModel.URANIUM -> "Try @ for devices or describe anything…"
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
                            onValueChange = { draft = it },
                            enabled = !readOnlyOffline && !isBusy && !isStoppedByLimit,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.inkPrimary),
                            cursorBrush = SolidColor(palette.glow),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_prompt_input")
                        )
                    }

                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (speechRecognizer != null) {
                                triggerVoiceDictation(speechRecognizer, { micListening = it }, { draft = it })
                            }
                        },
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isStoppedByLimit || isOverLimit) CrimsonSos else palette.geminiBlueAction)
                                .clickable(enabled = !readOnlyOffline && !isBusy) {
                                    if (isStoppedByLimit) {
                                        pendingGateReason = selectedModel to (
                                            lockReasonFor(selectedModel)
                                                ?: "${selectedModel.displayName} stopped: token limit reached."
                                            )
                                    } else {
                                        val prompt = draft
                                        if (!isOverLimit) {
                                            draft = ""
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
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.geminiBlueAction)
                                .clickable(enabled = !readOnlyOffline) {
                                    if (!walletState.isPremium) {
                                        pendingGateReason = EclipseAiModel.URANIUM to
                                            "Eclipse AI Live (Camera, Screen Share, Mic & File Import) is included in EclipseHome Premium."
                                    } else {
                                        showLiveDialog = true
                                    }
                                }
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
        }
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
            liveMessages = liveMessages,
            inputState = inputState,
            onAttachFileClick = { anyFilePicker.launch(arrayOf("*/*")) },
            onSendLiveTurn = onSendLiveTurn,
            onDismiss = { showLiveDialog = false }
        )
    }
}

@Composable
private fun AiMessageCard(
    msg: AiChatMessage,
    playingAudioPath: String?,
    isAudioPlaying: Boolean,
    onToggleAudio: (String) -> Unit,
    onSetAsLogo: (Bitmap) -> Unit,
    isPremium: Boolean
) {
    val palette = EclipseTheme.palette
    val modelLabel = EclipseAiModel.fromId(msg.modelId).displayName
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (msg.fromUser) palette.primaryDeep.copy(alpha = 0.16f) else palette.cardColor,
        border = BorderStroke(1.dp, if (msg.failed) CrimsonSos.copy(alpha = 0.5f) else palette.hairline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (msg.fromUser) "YOU" else modelLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = if (msg.failed) CrimsonSos else palette.glow
            )

            if (msg.attachmentLabels.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(msg.attachmentLabels) { lbl ->
                        StatusPill(text = lbl, accentColor = palette.accent)
                    }
                }
            }

            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkPrimary
            )

            if (msg.generatedImage != null) {
                Image(
                    bitmap = msg.generatedImage.asImageBitmap(),
                    contentDescription = "Uranium Generated Image",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                )
                if (isPremium) {
                    OutlinedButton(onClick = { onSetAsLogo(msg.generatedImage) }) {
                        Text("Set as Custom App Logo", color = palette.glow)
                    }
                }
            }

            if (msg.audioFilePath != null) {
                val activeHere = playingAudioPath == msg.audioFilePath && isAudioPlaying
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.cardHighlightedColor,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(msg.audioTitle ?: "Uranium Track", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                            Text(msg.audioMetadata ?: "Synthesized WAV Audio", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        }
                        Button(
                            onClick = { onToggleAudio(msg.audioFilePath) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
                        ) {
                            Icon(if (activeHere) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause Music")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (activeHere) "Pause" else "Play WAV")
                        }
                    }
                }
            }

            if (msg.videoFrames.isNotEmpty()) {
                VideoStoryboardPlayerCard(
                    title = msg.videoTitle ?: "Uranium AI Video",
                    frames = msg.videoFrames
                )
            }

            msg.executedActions.forEach { action ->
                StatusPill(text = "EXECUTED: $action", accentColor = EmeraldSafe)
            }
        }
    }
}

@Composable
private fun VideoStoryboardPlayerCard(
    title: String,
    frames: List<com.example.data.ai.GeneratedVideoFrame>
) {
    val palette = EclipseTheme.palette
    var frameIndex by remember { mutableIntStateOf(0) }
    var autoPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(autoPlaying, frameIndex, frames.size) {
        if (autoPlaying && frames.isNotEmpty()) {
            val sec = frames[frameIndex].durationSec.coerceIn(2, 8)
            delay(sec * 1000L)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    val current = frames.getOrNull(frameIndex) ?: return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$title • Scene ${current.sceneNumber}/${frames.size}", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                Row {
                    IconButton(onClick = { autoPlaying = !autoPlaying }) {
                        Icon(if (autoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play Video", tint = palette.glow)
                    }
                    IconButton(onClick = { frameIndex = (frameIndex + 1) % frames.size }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next Scene", tint = palette.inkPrimary)
                    }
                }
            }
            if (current.bitmap != null) {
                Image(
                    bitmap = current.bitmap.asImageBitmap(),
                    contentDescription = current.title,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else if (!current.errorNote.isNullOrBlank()) {
                Text("Scene render error: ${current.errorNote}", style = MaterialTheme.typography.bodySmall, color = CrimsonSos)
            }
            Text("${current.title}: ${current.narration}", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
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
