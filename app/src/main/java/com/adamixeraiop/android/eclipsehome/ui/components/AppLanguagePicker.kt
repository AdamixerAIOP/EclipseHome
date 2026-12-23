package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.core.AppLanguageUiState
import com.adamixeraiop.android.eclipsehome.core.GoogleTranslateLanguages
import com.adamixeraiop.android.eclipsehome.core.SupportedLanguage
import com.adamixeraiop.android.eclipsehome.core.TranslationPhase
import com.adamixeraiop.android.eclipsehome.core.tr
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe

/**
 * Compact liquid-glass Language selector card pinned at the top of EclipseHome Settings.
 */
@Composable
fun AppLanguageSettingsCard(
    state: AppLanguageUiState,
    onOpenPicker: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    GlassCard(
        highlighted = true,
        accentColor = palette.glow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_language_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.glow.copy(alpha = 0.16f))
                        .border(1.dp, palette.glow.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = tr("Language"),
                        tint = palette.glow,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("Language").uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.glow
                        )
                        if (state.isRtl) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.primary.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.50f))
                            ) {
                                Text(
                                    text = "RTL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${state.language.nativeName} • ${state.language.englishName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            state.phase == TranslationPhase.TRANSLATING_SCREEN ->
                                tr("Translating screen…")
                            state.phase == TranslationPhase.TRANSLATING_BACKGROUND ->
                                "${tr("Translating rest of app…")} (${state.cachedPhraseCount})"
                            state.language.code == GoogleTranslateLanguages.ENGLISH_CODE ->
                                "${GoogleTranslateLanguages.ALL.size} languages • ${tr("AI replies also switch to this language")}"
                            state.language.code in state.cachedLanguageCodes ->
                                "${tr("Cached offline")} (${state.cachedPhraseCount}) • ${tr("AI replies also switch to this language")}"
                            else -> tr("AI replies also switch to this language")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (state.isTranslating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = palette.glow
                )
            } else {
                OutlinedButton(
                    onClick = onOpenPicker,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_language_change_button")
                ) {
                    Text(
                        text = tr("Change"),
                        color = palette.glow,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.glow,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_language_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("Retry"), color = palette.glow)
                }
            }
        }
    }
}

/**
 * Subtle floating liquid-glass indicator shown while screen or background translation batches run.
 */
@Composable
fun AppTranslationProgressPill(
    state: AppLanguageUiState,
    modifier: Modifier = Modifier
) {
    if (state.phase == TranslationPhase.IDLE || state.language.code == GoogleTranslateLanguages.ENGLISH_CODE) {
        return
    }
    val palette = EclipseTheme.palette
    val label = if (state.phase == TranslationPhase.TRANSLATING_SCREEN) {
        "${tr("Translating screen…")} ${state.language.nativeName}"
    } else {
        "${tr("Translating rest of app…")} (${state.cachedPhraseCount})"
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.sheetSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.45f)),
        shadowElevation = 10.dp,
        modifier = modifier.testTag("translation_progress_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = palette.glow
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Searchable rounded liquid-glass dialog listing all 240+ Google Translate languages.
 */
@Composable
fun AppLanguagePickerDialog(
    state: AppLanguageUiState,
    onSelectLanguage: (SupportedLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(searchQuery) { GoogleTranslateLanguages.search(searchQuery) }
    val shellFillColors = remember(palette.navShellColors, palette.isDark) {
        palette.navShellColors.map { c ->
            c.copy(alpha = if (palette.isDark) maxOf(c.alpha, 0.96f) else maxOf(c.alpha, 0.98f))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (palette.isDark) Color.White.copy(alpha = 0.18f) else palette.hairline
                ),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .heightIn(max = 640.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("language_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(shellFillColors))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = palette.glow,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = tr("Choose App Language"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${GoogleTranslateLanguages.ALL.size} Google Translate languages",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("language_picker_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Close"),
                                tint = palette.inkSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = tr("Search 240+ languages…"),
                                color = palette.inkSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.inkSecondary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("language_picker_clear_search")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.inkSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.glow,
                            unfocusedBorderColor = palette.hairline,
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_picker_search_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("No languages found"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .testTag("language_picker_list"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(bottom = 6.dp)
                        ) {
                            items(filtered, key = { it.code }) { lang ->
                                val isSelected = lang.code.equals(state.language.code, ignoreCase = true)
                                val isCached = lang.code in state.cachedLanguageCodes
                                LiquidGlassMenuRow(
                                    selected = isSelected,
                                    onClick = { onSelectLanguage(lang) },
                                    modifier = Modifier.testTag("lang_option_${lang.code}"),
                                    trailingContent = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (lang.isRtl) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = palette.primary.copy(alpha = 0.16f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.SwapHoriz,
                                                            contentDescription = "Right to left",
                                                            tint = palette.primary,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = "RTL",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.primary
                                                        )
                                                    }
                                                }
                                            }
                                            if (isCached && !isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudDone,
                                                    contentDescription = "Cached offline",
                                                    tint = EmeraldSafe,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected language",
                                                    tint = palette.navSelectedTint,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) palette.navSelectedTint else palette.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${lang.englishName} (${lang.code})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
