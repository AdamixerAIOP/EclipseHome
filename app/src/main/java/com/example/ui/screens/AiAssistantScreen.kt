package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MatteCardWhite
import com.example.ui.theme.MatteHairline
import com.example.ui.theme.OrchidGlow
import com.example.ui.theme.VioletDeep
import com.example.ui.theme.VioletPrimary
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState

@Composable
fun AiAssistantScreen(
    messages: List<AiChatMessage>,
    inputState: AiInputState,
    readOnlyOffline: Boolean,
    onSendPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

    val quickPrompts = remember {
        listOf(
            "How do I link a Bluetooth TV or AC?",
            "Check my home status",
            "How does offline Emergency SOS work?",
            "How do I add an admin by E-Mail?"
        )
    }

    LaunchedEffect(messages.size, inputState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Eclipse AI",
                tint = OrchidGlow,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Eclipse AI Assistant",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Text(
                    text = "Help guide + live smart home command execution",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = {
                        if (!readOnlyOffline && !isBusy) {
                            onSendPrompt(prompt)
                        }
                    },
                    enabled = !readOnlyOffline,
                    label = { Text(prompt, style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = OrchidGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MatteCardWhite,
                        labelColor = InkPrimary
                    ),
                    border = AssistChipDefaults.assistChipBorder(
                        enabled = !readOnlyOffline,
                        borderColor = MatteHairline
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val accent = when {
                    msg.failed -> CrimsonSos
                    msg.fromUser -> CyanTelemetry
                    else -> VioletPrimary
                }
                GlassCard(
                    highlighted = !msg.fromUser,
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (msg.fromUser) "YOU" else "ECLIPSE AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkPrimary
                    )
                    if (msg.executedActions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        msg.executedActions.forEach { action ->
                            StatusPill(
                                text = "EXECUTED: $action",
                                accentColor = EmeraldSafe,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            when (inputState) {
                is AiInputState.Thinking -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = OrchidGlow,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Executing & thinking…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OrchidGlow
                                )
                            }
                        }
                    }
                }
                is AiInputState.Streaming -> {
                    item {
                        GlassCard(
                            highlighted = true,
                            accentColor = VioletPrimary,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ECLIPSE AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = VioletPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = inputState.partialText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                enabled = !readOnlyOffline && !isBusy,
                placeholder = {
                    Text(
                        if (readOnlyOffline) "AI Assistant requires internet connection"
                        else "Ask for help or command a device…",
                        color = InkSecondary
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VioletPrimary,
                    unfocusedBorderColor = MatteHairline,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedContainerColor = MatteCardWhite,
                    unfocusedContainerColor = MatteCardWhite
                ),
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                onClick = {
                    val toSend = draft.trim()
                    if (toSend.isNotEmpty()) {
                        draft = ""
                        onSendPrompt(toSend)
                    }
                },
                enabled = !readOnlyOffline && draft.isNotBlank() && !isBusy,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("ai_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send prompt"
                )
            }
        }
    }
}
