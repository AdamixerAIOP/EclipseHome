package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private data class WhatsNewHighlight(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
)

internal data class AppTutorialStep(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val bullets: List<String>
)

private val WHATS_NEW_HIGHLIGHTS = listOf(
    WhatsNewHighlight(
        title = "Eclipse AI 3.7 Wave & 3.9 Portal",
        description = "Create & edit music/audio with Wave and generate or enhance photos with Portal — plus custom logos for all 8 AI models.",
        icon = Icons.Outlined.GraphicEq,
        accent = Color(0xFF4285F4)
    ),
    WhatsNewHighlight(
        title = "Redesigned Recent Chats Drawer",
        description = "Browse conversations with Search, Notebooks, Status Filters (Ready, Needs attention, In progress), and long-press Share, Pin, Rename & Delete.",
        icon = Icons.Outlined.Forum,
        accent = Color(0xFF8B5CF6)
    ),
    WhatsNewHighlight(
        title = "Fixed Google Cloud Sync",
        description = "Reliable two-way cloud synchronization across your encrypted wallet, gifts, custom themes, AI threads, and activity history.",
        icon = Icons.Outlined.CloudSync,
        accent = Color(0xFF10B981)
    ),
    WhatsNewHighlight(
        title = "Live App Version Verification",
        description = "Know instantly if your EclipseHome build is up to date or outdated, with an automatic update banner and Settings check.",
        icon = Icons.Outlined.SystemUpdate,
        accent = Color(0xFFF59E0B)
    ),
    WhatsNewHighlight(
        title = "Full Interactive App Tutorial",
        description = "Walk through every smart home, AI, and security feature in a guided tour — replayable anytime in Settings.",
        icon = Icons.Outlined.School,
        accent = Color(0xFFEC4899)
    )
)

internal val FULL_APP_TUTORIAL_STEPS = listOf(
    AppTutorialStep(
        badge = "STEP 1 OF 7 • WELCOME",
        title = "Welcome to EclipseHome",
        subtitle = "Your unified smart-home command center powered by Eclipse AI.",
        icon = Icons.Outlined.Home,
        accent = Color(0xFF4285F4),
        bullets = listOf(
            "Control every room, device, light, lock, and thermostat from one calm dashboard.",
            "Sign in with Google to keep your home, wallet, and chats backed up in the cloud.",
            "Switch effortlessly between Home, Sensors, Routines, Eclipse AI, and Menu."
        )
    ),
    AppTutorialStep(
        badge = "STEP 2 OF 7 • DEVICES & 3D MAP",
        title = "Smart Devices & 3D Floor Plan",
        subtitle = "Add, organize, and inspect devices across every room.",
        icon = Icons.Outlined.Map,
        accent = Color(0xFF06B6D4),
        bullets = listOf(
            "Tap any device card to toggle power, dim lights, or adjust climate targets.",
            "Open the interactive 3D Home Map to see live room status at a glance.",
            "Pair Bluetooth devices directly or add local Wi-Fi devices with IP control."
        )
    ),
    AppTutorialStep(
        badge = "STEP 3 OF 7 • SENSORS & RULES",
        title = "Live Sensors & Automations",
        subtitle = "Keep tabs on temperature, motion, air quality, and door status.",
        icon = Icons.Outlined.Sensors,
        accent = Color(0xFF10B981),
        bullets = listOf(
            "Monitor real-time room readings and alert thresholds on the Sensors tab.",
            "Create automatic if-this-then-that rules that react without lifting a finger.",
            "Toggle rules on or off anytime to match your household schedule."
        )
    ),
    AppTutorialStep(
        badge = "STEP 4 OF 7 • ROUTINES STUDIO",
        title = "AI-Powered Routines",
        subtitle = "Trigger multi-device scenes with one tap or let AI build them.",
        icon = Icons.Outlined.PlayCircleOutline,
        accent = Color(0xFFF59E0B),
        bullets = listOf(
            "Launch scenes like Good Morning, Movie Night, or Away Mode instantly.",
            "Describe what you want in plain English and let Eclipse AI draft the routine.",
            "Pin your favorite routines for quick access right from the Routines tab."
        )
    ),
    AppTutorialStep(
        badge = "STEP 5 OF 7 • ECLIPSE AI & CHATS",
        title = "8 AI Models, Wave, Portal & Notebooks",
        subtitle = "From everyday smart-home help to audio, music, and photo studios.",
        icon = Icons.Outlined.AutoAwesome,
        accent = Color(0xFF8B5CF6),
        bullets = listOf(
            "Use Eclipse AI 3.7 Wave for music/audio and 3.9 Portal for images & photos.",
            "Open the top-left menu in AI Chat for the redesigned Recent Chats drawer.",
            "Organize chats into Notebooks, filter by status, or long-press to Share, Pin, Rename, or Delete."
        )
    ),
    AppTutorialStep(
        badge = "STEP 6 OF 7 • REWARDS & GIFTING",
        title = "Coins, 7-Day Trial & Plan Gifting",
        subtitle = "Earn daily streak rewards and share EclipseHome plans with friends.",
        icon = Icons.Outlined.CardGiftcard,
        accent = Color(0xFFEC4899),
        bullets = listOf(
            "Build daily streaks to collect encrypted coins and unlock Premium-Lite or Premium.",
            "Try Full Premium risk-free with the 7-day trial right from your account.",
            "Gift custom durations to friends and tap Calculate Cost for instant Eclipse AI pricing."
        )
    ),
    AppTutorialStep(
        badge = "STEP 7 OF 7 • SAFETY & CLOUD SYNC",
        title = "Security, Cloud Sync & Updates",
        subtitle = "Stay protected, synchronized, and always up to date.",
        icon = Icons.Outlined.Security,
        accent = Color(0xFFEF4444),
        bullets = listOf(
            "Use Emergency SOS and Find Lost Device in the Menu Hub for peace of mind.",
            "Sync your wallet, themes, AI chats, and activity logs reliably with Google Cloud.",
            "Check your app version, replay this tutorial, or view What's New anytime in Settings."
        )
    )
)

@Composable
fun WhatsNewDialog(
    versionName: String,
    onStartTutorial: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("whats_new_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(colorScheme.primary, colorScheme.tertiary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NewReleases,
                            contentDescription = "What's New",
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "VERSION $versionName",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "What's New in EclipseHome",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Thanks for installing EclipseHome v$versionName! Here is everything new in this release:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WHATS_NEW_HIGHLIGHTS.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(item.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = item.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledTonalButton(
                        onClick = onStartTutorial,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("whats_new_tutorial_btn"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Take Tour", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("whats_new_got_it_btn"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Got It", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun FullAppTutorialDialog(
    onFinish: () -> Unit,
    onSkip: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var stepIndex by remember { mutableIntStateOf(0) }
    val totalSteps = FULL_APP_TUTORIAL_STEPS.size
    val currentStep = FULL_APP_TUTORIAL_STEPS[stepIndex]
    val isLastStep = stepIndex == totalSteps - 1

    Dialog(
        onDismissRequest = onSkip,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("app_tutorial_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                // Header row with progress & skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currentStep.badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = currentStep.accent
                    )
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tutorial_skip_btn")
                    ) {
                        Text("Skip")
                    }
                }

                LinearProgressIndicator(
                    progress = { (stepIndex + 1).toFloat() / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = currentStep.accent,
                    trackColor = colorScheme.surfaceVariant
                )

                Spacer(Modifier.height(20.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tutorial_step_content"
                ) { step ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(step.accent.copy(alpha = 0.16f))
                                .border(1.5.dp, step.accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = step.title,
                                tint = step.accent,
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            text = step.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(18.dp))

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                step.bullets.forEach { point ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = step.accent,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(18.dp)
                                        )
                                        Text(
                                            text = point,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Interactive step dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalSteps) { index ->
                        val active = index == stepIndex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { stepIndex = index }
                                .padding(horizontal = 3.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(if (active) 22.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) currentStep.accent
                                        else colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Navigation buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (stepIndex > 0) {
                        OutlinedButton(
                            onClick = { stepIndex -= 1 },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("tutorial_back_btn"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Back", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Button(
                        onClick = {
                            if (isLastStep) {
                                onFinish()
                            } else {
                                stepIndex += 1
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(if (isLastStep) "tutorial_finish_btn" else "tutorial_next_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = currentStep.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isLastStep) "Get Started" else "Next",
                            fontWeight = FontWeight.Bold
                        )
                        if (!isLastStep) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
