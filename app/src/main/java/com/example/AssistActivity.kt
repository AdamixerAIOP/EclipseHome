package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PresentToAll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ConnectivityObserver
import com.example.core.EclipseAccessibilityService
import com.example.core.EclipseAssistContextHolder
import com.example.core.EclipseLiveCoordinator
import com.example.core.EncryptedWalletStore
import com.example.core.LiveOverlayMode
import com.example.core.configureAppCheck
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.local.EclipseCacheDatabase
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.ThemeModeSetting
import com.example.data.model.UserPreferencesDoc
import com.example.data.remote.EclipseCloudRepository
import com.example.data.remote.SmartHomeRepository
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseHomeTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import com.example.ui.theme.resolveEclipsePalette
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

/**
 * Default phone assistant overlay launched via Home button (`ACTION_ASSIST` / `ACTION_VOICE_COMMAND`),
 * styled cleanly after Photo 2:
 * - Transparent overlay letting home screen / underlying app stay visible
 * - Floating "Share screen with Live" pill directly above the main prompt capsule
 * - Floating dark pill composer ("Ask Eclipse AI") with `+`, `Mic`, and `Live` waveform icon
 * Automatically routes to Eclipse AI 5 Uranium (`gemini-4-hydrogen`) when Premium is active,
 * or Eclipse AI 4 Radium (`gemini-4-hydrogen`) when on the Free plan.
 */
class AssistActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            AssistOverlayContent(
                onOpenMainApp = {
                    val launch = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    startActivity(launch)
                    finish()
                },
                onClose = { finish() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onDestroy() {
        if (isFinishing) {
            EclipseAssistContextHolder.clear()
            com.example.core.EclipseVoiceInteractionSession.dismissActiveSession()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_LAUNCHED_FROM_VOICE_SESSION = "extra_launched_from_voice_session"
    }
}

private data class AssistTurn(
    val fromUser: Boolean,
    val text: String,
    val actions: List<String> = emptyList()
)

@Composable
private fun AssistOverlayContent(
    onOpenMainApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val user = auth.currentUser
    val uid = user?.uid ?: SmartHomeRepository.GUEST_USER_ID
    val email = user?.email?.trim()?.takeIf { it.isNotBlank() }
        ?: user?.providerData?.firstNotNullOfOrNull { info ->
            info.email?.trim()?.takeIf { it.isNotBlank() }
        }.orEmpty()
    val emailVerified = user?.isEmailVerified ?: false

    val walletStore = remember(context) { EncryptedWalletStore.getInstance(context.applicationContext) }
    val walletState by walletStore.walletState.collectAsStateWithLifecycle()

    val repository = remember(context) {
        val db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
        val dao = EclipseCacheDatabase.getInstance(context.applicationContext).cacheDao()
        SmartHomeRepository(db, dao)
    }
    val cloudRepo = remember(context, walletStore) { EclipseCloudRepository(context.applicationContext, walletStore) }
    val assistant = remember(context, repository) { SmartHomeAiAssistant(context.applicationContext, repository) }
    val connectivityObserver = remember(context) { ConnectivityObserver(context) }

    DisposableEffect(connectivityObserver) {
        onDispose { connectivityObserver.unregister() }
    }

    var preferences by remember { mutableStateOf(UserPreferencesDoc(userId = uid)) }
    LaunchedEffect(uid) {
        walletStore.loadForUser(uid, email, emailVerified)
        cloudRepo.observePreferences(uid).collect { doc -> preferences = doc }
    }

    val devices by repository.observeCachedDevices(uid).collectAsStateWithLifecycle(emptyList())
    val sensors by repository.observeCachedSensors(uid).collectAsStateWithLifecycle(emptyList())
    val routines by repository.observeCachedRoutines(uid).collectAsStateWithLifecycle(emptyList())
    val rules by repository.observeCachedRules(uid).collectAsStateWithLifecycle(emptyList())
    val overlayActive by EclipseAccessibilityService.overlayEnabled.collectAsStateWithLifecycle()
    val assistSnapshot by EclipseAssistContextHolder.snapshot.collectAsStateWithLifecycle()

    val effectivePremium = walletState.isPremium || email.trim().equals(
        com.example.data.model.EclipsePlanLimits.OWNER_LIFETIME_EMAIL,
        ignoreCase = true
    )
    val assistModel = if (effectivePremium) EclipseAiModel.URANIUM else EclipseAiModel.RADIUM

    LaunchedEffect(user?.displayName, preferences.disabledSkills) {
        EclipseLiveCoordinator.updateUserContext(
            firstName = user?.displayName ?: email.substringBefore("@"),
            disabledSkills = preferences.disabledSkills.toSet()
        )
    }

    val resolvedPalette = remember(preferences, effectivePremium) {
        resolveEclipsePalette(
            themeMode = ThemeModeSetting.fromRaw(preferences.themeMode),
            customPreset = CustomThemePreset.fromRaw(preferences.customThemePreset),
            customPrimaryHex = preferences.customPrimaryHex,
            customAccentHex = preferences.customAccentHex,
            customSurfaceHex = preferences.customSurfaceHex,
            customDarkSurface = preferences.customDarkSurface,
            animationStyle = AnimationStyleSetting.fromRaw(preferences.animationStyle),
            ambientMotionEnabled = preferences.ambientMotionEnabled,
            isPremium = effectivePremium
        )
    }

    var draft by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var streamingText by remember { mutableStateOf("") }
    var turns by remember { mutableStateOf<List<AssistTurn>>(emptyList()) }
    var micListening by remember { mutableStateOf(false) }
    var showToolsPanel by remember { mutableStateOf(false) }
    var overlayNotice by remember { mutableStateOf<String?>(null) }

    val speechRecognizer = remember(context) {
        com.example.core.SafeSpeechRecognizerFactory.create(context)
    }
    DisposableEffect(Unit) {
        onDispose { speechRecognizer?.destroy() }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (EclipseLiveCoordinator.canDrawOverlays(context)) {
                    overlayNotice = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun submitAssistPrompt(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty() || isThinking) return

        val snapshot = assistSnapshot
        val freshScreenContext = (System.currentTimeMillis() - snapshot.capturedAtMs) in 0L..120_000L
        val screenBitmap = if (freshScreenContext) snapshot.screenshot else null
        val enrichedPrompt = if (freshScreenContext && snapshot.summaryText.isNotBlank()) {
            "$clean\n\n[Active Screen Text Captured From Home Assist]:\n${snapshot.summaryText}"
        } else {
            clean
        }

        val typedTokens = com.example.data.model.EclipsePlanLimits.countLetterTokens(clean)
        var reservedTokens = 0
        if (assistModel.usesSharedFreePool && !effectivePremium) {
            val reservation = walletStore.tryReserveTokensForModel(assistModel, typedTokens)
            if (reservation.isFailure) {
                val reason = reservation.exceptionOrNull()?.localizedMessage
                    ?: "${assistModel.displayName} stopped: token limit reached (1 token = 1 letter). Upgrade to Premium for unlimited usage."
                turns = turns + AssistTurn(fromUser = false, text = reason)
                return
            }
            reservedTokens = typedTokens
        }

        draft = ""
        turns = turns + AssistTurn(fromUser = true, text = clean)
        isThinking = true
        streamingText = ""
        scope.launch {
            try {
                val household = repository.ensureHouseholdInitialized(
                    uid = uid,
                    email = email,
                    displayName = user?.displayName ?: "Member"
                ).getOrNull()
                val res = assistant.sendUserMessage(
                    aiModel = assistModel,
                    userMessage = enrichedPrompt,
                    creationMode = null,
                    disabledSkills = preferences.disabledSkills.toSet(),
                    liveScreenBitmap = screenBitmap,
                    household = household,
                    devices = devices,
                    sensors = sensors,
                    routines = routines,
                    rules = rules,
                    onStreamingText = { partial -> streamingText = partial }
                )
                turns = turns + AssistTurn(fromUser = false, text = res.replyText, actions = res.executedActions)
            } catch (e: Exception) {
                if (reservedTokens > 0) {
                    walletStore.refundReservedTokensForModel(assistModel, reservedTokens)
                }
                turns = turns + AssistTurn(
                    fromUser = false,
                    text = e.localizedMessage ?: "Assistant request failed."
                )
            } finally {
                isThinking = false
                streamingText = ""
            }
        }
    }

    fun launchCrossAppLive(withScreenShare: Boolean) {
        if (!EclipseLiveCoordinator.canDrawOverlays(context)) {
            overlayNotice = "Grant 'Display over other apps' so Eclipse AI Live can float on top of apps."
            EclipseLiveCoordinator.openOverlayPermissionSettings(context)
            return
        }
        if (withScreenShare) {
            LiveMediaPermissionActivity.launch(
                context = context,
                action = LiveMediaPermissionActivity.ACTION_REQUEST_SCREEN_SHARE,
                postShareMode = LiveOverlayMode.FULL_LIVE
            )
            onClose()
        } else {
            EclipseLiveCoordinator.showFullOverlay(context)
            onClose()
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && speechRecognizer != null) {
            startAssistSpeech(speechRecognizer, { micListening = it }, { result ->
                draft = result
            })
        }
    }

    val accEnabled = EclipseAccessibilityService.isAccessibilityServiceEnabled(context)
    val darkGlassSurface = Color(0xFF161A22).copy(alpha = 0.94f)
    val darkGlassBorder = Color.White.copy(alpha = 0.10f)

    EclipseHomeTheme(palette = resolvedPalette) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Expandable Assistant Transcript & Voice Access Controls Card (shown on demand)
                AnimatedVisibility(visible = turns.isNotEmpty() || isThinking || showToolsPanel || !overlayNotice.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = darkGlassSurface,
                        border = BorderStroke(1.dp, darkGlassBorder),
                        shadowElevation = 18.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = assistModel.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = buildString {
                                            append(
                                                if (effectivePremium) "Pro Assistant • ${assistModel.backendModelName}"
                                                else "Default Phone Assistant • Voice Access (${assistModel.backendModelName})"
                                            )
                                            if (assistSnapshot.screenshot != null || assistSnapshot.summaryText.isNotBlank()) {
                                                append(" • Screen ready")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF93C5FD)
                                    )
                                }
                                IconButton(onClick = onOpenMainApp, modifier = Modifier.testTag("assist_open_app_button")) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open EclipseHome", tint = Color.White)
                                }
                                IconButton(
                                    onClick = {
                                        if (turns.isEmpty() && !isThinking && overlayNotice.isNullOrBlank()) {
                                            showToolsPanel = false
                                        } else {
                                            onClose()
                                        }
                                    },
                                    modifier = Modifier.testTag("assist_close_button")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close Assistant", tint = Color.White.copy(alpha = 0.75f))
                                }
                            }

                            if (!overlayNotice.isNullOrBlank()) {
                                Text(
                                    text = overlayNotice!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFBBF24)
                                )
                            }

                            if (!accEnabled && showToolsPanel) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF1F2737),
                                    border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Enable Accessibility for Voice Access screen numbers",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { EclipseAccessibilityService.openAccessibilitySettings(context) }) {
                                            Text("Enable", color = Color(0xFF93C5FD))
                                        }
                                    }
                                }
                            }

                            if (showToolsPanel) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp)
                                ) {
                                    if (assistSnapshot.screenshot != null || assistSnapshot.summaryText.isNotBlank()) {
                                        item {
                                            AssistChip(
                                                onClick = { submitAssistPrompt("Describe what is currently on my screen and suggest helpful actions") },
                                                label = { Text("Ask About Screen") }
                                            )
                                        }
                                    }
                                    item {
                                        AssistChip(
                                            onClick = {
                                                if (!accEnabled) {
                                                    EclipseAccessibilityService.openAccessibilitySettings(context)
                                                } else {
                                                    EclipseAccessibilityService.toggleVoiceAccessOverlay(!overlayActive)
                                                }
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text(if (overlayActive) "Hide Numbers" else "Voice Numbers") }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { submitAssistPrompt("Inspect my current screen and tell me the numbered buttons") },
                                            label = { Text("Read Screen") }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { submitAssistPrompt("Open Quick Settings on my phone") },
                                            label = { Text("Quick Settings") }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { submitAssistPrompt("Show a status summary of my smart home") },
                                            label = { Text("Smart Home") }
                                        )
                                    }
                                }
                            }

                            if (turns.isNotEmpty() || isThinking) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(turns) { turn ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (turn.fromUser) Color(0xFF213663).copy(alpha = 0.55f) else Color(0xFF1F2634),
                                            border = BorderStroke(1.dp, darkGlassBorder),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = if (turn.fromUser) "YOU" else assistModel.shortTitle.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF93C5FD)
                                                )
                                                Text(
                                                    text = turn.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color.White.copy(alpha = 0.94f)
                                                )
                                                turn.actions.forEach { act ->
                                                    StatusPill(text = act, accentColor = EmeraldSafe)
                                                }
                                            }
                                        }
                                    }
                                    if (isThinking) {
                                        item {
                                            Row(
                                                modifier = Modifier.padding(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color(0xFF93C5FD)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = streamingText.ifBlank { "${assistModel.shortTitle} is thinking…" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.9f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Pill directly above main dock matching Photo 2: "Share screen with Live"
                Surface(
                    onClick = { launchCrossAppLive(withScreenShare = true) },
                    shape = RoundedCornerShape(999.dp),
                    color = darkGlassSurface,
                    border = BorderStroke(1.dp, darkGlassBorder),
                    shadowElevation = 12.dp,
                    modifier = Modifier.testTag("assist_share_screen_live_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PresentToAll,
                            contentDescription = "Share screen with Live",
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Share screen with Live",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.95f)
                        )
                    }
                }

                // Main Floating Dark Capsule Bar matching Photo 2: [+] [Ask Eclipse AI] [Mic] [Live]
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = darkGlassSurface,
                    border = BorderStroke(1.dp, darkGlassBorder),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showToolsPanel = !showToolsPanel },
                            modifier = Modifier.testTag("assist_plus_button")
                        ) {
                            Icon(
                                imageVector = if (showToolsPanel) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = "Voice Access Tools & Actions",
                                tint = Color.White.copy(alpha = 0.90f)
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
                                    text = "Ask ${assistModel.shortTitle}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                    fontWeight = FontWeight.Normal,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    color = Color.White
                                ),
                                cursorBrush = SolidColor(Color(0xFF93C5FD)),
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assist_prompt_input")
                            )
                        }

                        if (draft.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2563EB))
                                    .clickable(enabled = !isThinking) {
                                        submitAssistPrompt(draft)
                                    }
                                    .testTag("assist_send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send command",
                                    tint = WhitePure,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else if (speechRecognizer != null) {
                                        startAssistSpeech(speechRecognizer, { micListening = it }, { result ->
                                            draft = result
                                        })
                                    }
                                },
                                modifier = Modifier.testTag("assist_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Speak command",
                                    tint = if (micListening) CrimsonSos else Color.White.copy(alpha = 0.90f)
                                )
                            }

                            IconButton(
                                onClick = { launchCrossAppLive(withScreenShare = false) },
                                modifier = Modifier
                                    .shadow(4.dp, CircleShape)
                                    .testTag("assist_live_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Open AI Live Overlay",
                                    tint = Color.White.copy(alpha = 0.95f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun startAssistSpeech(
    recognizer: SpeechRecognizer,
    onListening: (Boolean) -> Unit,
    onResult: (String) -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    }
    recognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = onListening(true)
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = onListening(false)
        override fun onError(error: Int) = onListening(false)
        override fun onResults(results: Bundle?) {
            onListening(false)
            val txt = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!txt.isNullOrBlank()) onResult(txt)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val txt = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!txt.isNullOrBlank()) onResult(txt)
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    recognizer.startListening(intent)
}
