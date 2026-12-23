package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonPinCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.RoutineNotificationAndSpeechHelper
import com.adamixeraiop.android.eclipsehome.core.SamsungTvApp
import com.adamixeraiop.android.eclipsehome.core.SamsungTvKey
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import java.util.Locale

internal val RoutineSkyBlue = Color(0xFF3FA2F7)
internal val RoutineShieldIndigo = Color(0xFF7A89E8)
internal val RoutineAmberMegaphone = Color(0xFFF5A623)
internal val RoutinePlusGreen = Color(0xFF28B463)

@Composable
fun RoutineSubScreenScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    bottomCancelLabel: String? = null,
    bottomConfirmLabel: String? = null,
    bottomConfirmEnabled: Boolean = true,
    onBottomCancel: (() -> Unit)? = null,
    onBottomConfirm: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = EclipseTheme.palette
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backdropTop)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = if (bottomConfirmLabel != null) 110.dp else 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("routine_sub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.routines_btn_cancel),
                        tint = palette.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            content()
        }

        if (bottomCancelLabel != null && bottomConfirmLabel != null && onBottomCancel != null && onBottomConfirm != null) {
            RoutineFloatingBottomPill(
                cancelLabel = bottomCancelLabel,
                confirmLabel = bottomConfirmLabel,
                confirmEnabled = bottomConfirmEnabled,
                onCancel = onBottomCancel,
                onConfirm = onBottomConfirm,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            )
        }
    }
}

@Composable
fun RoutineFloatingBottomPill(
    cancelLabel: String,
    confirmLabel: String,
    confirmEnabled: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.cardColor,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("routine_pill_cancel")
            ) {
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.inkPrimary
                )
            }
            VerticalDivider(
                thickness = 1.dp,
                color = palette.hairline,
                modifier = Modifier
                    .height(22.dp)
                    .padding(horizontal = 6.dp)
            )
            TextButton(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.testTag("routine_pill_confirm")
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (confirmEnabled) palette.primary else palette.inkSecondary.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
fun RoutineCardContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.cardColor,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun RoutineCategoryRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EclipseTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.48f)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag(testTag)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = palette.hairline,
                modifier = Modifier.padding(start = 72.dp, end = 18.dp)
            )
        }
    }
}

// =====================================================================
//  IF (SI) — 7-Category Condition Picker + Specific Editors
// =====================================================================

@Composable
fun IfConditionMenuScreen(
    isFullPremium: Boolean = false,
    onGenerateAiConditions: (suspend (String) -> Result<List<RoutineCondition>>)? = null,
    onAddGeneratedConditions: ((List<RoutineCondition>) -> Unit)? = null,
    onBack: () -> Unit,
    onSelectManual: () -> Unit,
    onSelectTime: () -> Unit,
    onSelectDeviceStatus: () -> Unit,
    onSelectMemberLocation: () -> Unit,
    onSelectLocationMode: () -> Unit,
    onSelectWeather: () -> Unit,
    onSelectSecurityMode: () -> Unit
) {
    val palette = EclipseTheme.palette
    RoutineSubScreenScaffold(
        title = stringResource(R.string.routines_section_if),
        onBack = onBack
    ) {
        if (onGenerateAiConditions != null && onAddGeneratedConditions != null) {
            RoutineAiConditionsCard(
                isFullPremium = isFullPremium,
                onGenerate = onGenerateAiConditions,
                onAddSelected = onAddGeneratedConditions
            )
        }
        RoutineCardContainer {
            RoutineCategoryRow(
                icon = Icons.Rounded.PlayArrow,
                iconTint = palette.inkSecondary,
                title = stringResource(R.string.cond_manual_title),
                subtitle = stringResource(R.string.cond_manual_example),
                testTag = "if_opt_manual",
                onClick = onSelectManual
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.AccessTime,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.cond_time_title),
                subtitle = stringResource(R.string.cond_time_example),
                testTag = "if_opt_time",
                onClick = onSelectTime
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.DevicesOther,
                iconTint = palette.inkPrimary,
                title = stringResource(R.string.cond_device_title),
                subtitle = stringResource(R.string.cond_device_example),
                testTag = "if_opt_device",
                onClick = onSelectDeviceStatus
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.PersonPinCircle,
                iconTint = RoutineAmberMegaphone,
                title = stringResource(R.string.cond_member_location_title),
                subtitle = stringResource(R.string.cond_member_location_example),
                testTag = "if_opt_member_location",
                onClick = onSelectMemberLocation
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.LocationOn,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.cond_location_mode_title),
                subtitle = stringResource(R.string.cond_location_mode_example),
                testTag = "if_opt_location_mode",
                onClick = onSelectLocationMode
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.Cloud,
                iconTint = palette.inkSecondary,
                title = stringResource(R.string.cond_weather_title),
                subtitle = stringResource(R.string.cond_weather_example),
                testTag = "if_opt_weather",
                onClick = onSelectWeather
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.Security,
                iconTint = RoutineShieldIndigo,
                title = stringResource(R.string.cond_security_mode_title),
                subtitle = stringResource(R.string.cond_security_mode_example),
                showDivider = false,
                testTag = "if_opt_security_mode",
                onClick = onSelectSecurityMode
            )
        }
    }
}

@Composable
fun TimeConditionEditorScreen(
    initialHour: Int = 8,
    initialMinute: Int = 0,
    showDaysSelector: Boolean = true,
    onCancel: () -> Unit,
    onConfirm: (hour: Int, minute: Int, days: List<Int>) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    val selectedDays = remember { mutableStateListOf(1, 2, 3, 4, 5, 6, 7) }
    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    RoutineSubScreenScaffold(
        title = stringResource(R.string.cond_time_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(hour, minute, selectedDays.toList()) }
    ) {
        RoutineCardContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberWheelColumn(
                    label = stringResource(R.string.act_delay_hours),
                    value = hour,
                    range = 0..23,
                    onValueChange = { hour = it },
                    testTagPrefix = "time_hour"
                )
                Text(":", style = MaterialTheme.typography.headlineLarge, color = EclipseTheme.palette.inkPrimary)
                NumberWheelColumn(
                    label = stringResource(R.string.act_delay_minutes),
                    value = minute,
                    range = 0..59,
                    onValueChange = { minute = it },
                    testTagPrefix = "time_minute"
                )
            }
        }
        if (showDaysSelector) {
            RoutineCardContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        val dayNum = idx + 1
                        val active = dayNum in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active && selectedDays.size > 1) selectedDays.remove(dayNum)
                                else if (!active) selectedDays.add(dayNum)
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("time_day_$dayNum")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceStatusConditionEditorScreen(
    devices: List<SmartDevice>,
    onCancel: () -> Unit,
    onConfirm: (RoutineCondition.DeviceStatus) -> Unit
) {
    var selectedDevice by remember { mutableStateOf(devices.firstOrNull()) }
    var expectedPowerOn by remember { mutableStateOf(true) }

    RoutineSubScreenScaffold(
        title = stringResource(R.string.cond_device_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = selectedDevice != null,
        onBottomCancel = onCancel,
        onBottomConfirm = {
            selectedDevice?.let { dev ->
                onConfirm(
                    RoutineCondition.DeviceStatus(
                        deviceId = dev.id,
                        deviceName = dev.name,
                        expectedPowerOn = expectedPowerOn
                    )
                )
            }
        }
    ) {
        if (devices.isEmpty()) {
            RoutineCardContainer {
                Text(
                    text = stringResource(R.string.empty_no_device_linked),
                    color = EclipseTheme.palette.inkSecondary,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            RoutineCardContainer {
                devices.forEachIndexed { idx, dev ->
                    RadioRowItem(
                        label = "${dev.name} (${dev.room})",
                        selected = selectedDevice?.id == dev.id,
                        showDivider = idx < devices.lastIndex,
                        testTag = "cond_dev_${dev.id}",
                        onClick = { selectedDevice = dev }
                    )
                }
            }
            RoutineCardContainer {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (expectedPowerOn) "Turns ON" else "Turns OFF",
                        style = MaterialTheme.typography.titleMedium,
                        color = EclipseTheme.palette.inkPrimary
                    )
                    Switch(
                        checked = expectedPowerOn,
                        onCheckedChange = { expectedPowerOn = it },
                        modifier = Modifier.testTag("cond_dev_power_switch")
                    )
                }
            }
        }
    }
}

@Composable
fun MemberLocationConditionEditorScreen(
    onCancel: () -> Unit,
    onConfirm: (MemberPresenceTrigger) -> Unit
) {
    var selected by remember { mutableStateOf(MemberPresenceTrigger.ARRIVE_HOME) }
    RoutineSubScreenScaffold(
        title = stringResource(R.string.cond_member_location_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(selected) }
    ) {
        RoutineCardContainer {
            RadioRowItem(
                label = stringResource(R.string.presence_arrive_home),
                selected = selected == MemberPresenceTrigger.ARRIVE_HOME,
                showDivider = true,
                testTag = "presence_arrive",
                onClick = { selected = MemberPresenceTrigger.ARRIVE_HOME }
            )
            RadioRowItem(
                label = stringResource(R.string.presence_leave_home),
                selected = selected == MemberPresenceTrigger.LEAVE_HOME,
                showDivider = false,
                testTag = "presence_leave",
                onClick = { selected = MemberPresenceTrigger.LEAVE_HOME }
            )
        }
    }
}

@Composable
fun WeatherConditionEditorScreen(
    onCancel: () -> Unit,
    onConfirm: (WeatherConditionType) -> Unit
) {
    var selected by remember { mutableStateOf(WeatherConditionType.RAIN) }
    RoutineSubScreenScaffold(
        title = stringResource(R.string.cond_weather_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(selected) }
    ) {
        RoutineCardContainer {
            WeatherConditionType.entries.forEachIndexed { idx, w ->
                RadioRowItem(
                    label = weatherLabel(w),
                    selected = selected == w,
                    showDivider = idx < WeatherConditionType.entries.lastIndex,
                    testTag = "weather_opt_${w.name}",
                    onClick = { selected = w }
                )
            }
        }
    }
}

// =====================================================================
//  THEN (ALORS) — 6-Category Action Picker + Specific Sub-Screens
// =====================================================================

@Composable
fun ThenActionMenuScreen(
    isFullPremium: Boolean = false,
    onGenerateAiActions: (suspend (String) -> Result<List<RoutineAction>>)? = null,
    onAddGeneratedActions: ((List<RoutineAction>) -> Unit)? = null,
    onBack: () -> Unit,
    onSelectControlDevices: () -> Unit,
    onSelectDelay: () -> Unit,
    onSelectNotifyMenu: () -> Unit,
    onSelectLocationMode: () -> Unit,
    onSelectRunRoutine: () -> Unit,
    onSelectSecurityMode: () -> Unit
) {
    RoutineSubScreenScaffold(
        title = stringResource(R.string.routines_section_then),
        onBack = onBack
    ) {
        if (onGenerateAiActions != null && onAddGeneratedActions != null) {
            RoutineAiActionsCard(
                isFullPremium = isFullPremium,
                onGenerate = onGenerateAiActions,
                onAddSelected = onAddGeneratedActions
            )
        }
        RoutineCardContainer {
            RoutineCategoryRow(
                icon = Icons.Rounded.Tune,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.act_control_devices_title),
                subtitle = stringResource(R.string.act_control_devices_example),
                testTag = "then_opt_devices",
                onClick = onSelectControlDevices
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.HourglassBottom,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.act_delay_title),
                subtitle = stringResource(R.string.act_delay_example),
                testTag = "then_opt_delay",
                onClick = onSelectDelay
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.Campaign,
                iconTint = RoutineAmberMegaphone,
                title = stringResource(R.string.act_notify_title),
                subtitle = stringResource(R.string.act_notify_example),
                testTag = "then_opt_notify",
                onClick = onSelectNotifyMenu
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.LocationOn,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.act_location_mode_title),
                subtitle = stringResource(R.string.act_location_mode_example),
                testTag = "then_opt_location_mode",
                onClick = onSelectLocationMode
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.CheckBox,
                iconTint = RoutineAmberMegaphone,
                title = stringResource(R.string.act_run_routines_title),
                subtitle = stringResource(R.string.act_run_routines_example),
                testTag = "then_opt_run_routine",
                onClick = onSelectRunRoutine
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.Security,
                iconTint = RoutineShieldIndigo,
                title = stringResource(R.string.act_security_mode_title),
                subtitle = stringResource(R.string.act_security_mode_example),
                showDivider = false,
                testTag = "then_opt_security_mode",
                onClick = onSelectSecurityMode
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlDeviceActionEditorScreen(
    devices: List<SmartDevice>,
    isFullPremium: Boolean = false,
    onGenerateAiActions: (suspend (String) -> Result<List<RoutineAction.ControlDevice>>)? = null,
    onConfirmMultiple: ((List<RoutineAction.ControlDevice>) -> Unit)? = null,
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.ControlDevice) -> Unit
) {
    val scope = rememberCoroutineScope()
    val aiModelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
    var aiPrompt by remember { mutableStateOf("") }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiGeneratedActions by remember { mutableStateOf<List<RoutineAction.ControlDevice>>(emptyList()) }
    val selectedAiIds = remember { mutableStateListOf<String>() }

    var selectedDevice by remember { mutableStateOf(devices.firstOrNull()) }
    var powerOn by remember { mutableStateOf(true) }
    var level by remember(selectedDevice?.id) {
        mutableFloatStateOf(
            (selectedDevice?.numericValue ?: 80L).coerceIn(0L, 100L).toFloat()
        )
    }
    var tvActionMode by remember(selectedDevice?.id) { mutableIntStateOf(0) } // 0=Power, 1=Key, 2=App
    var selectedTvKey by remember(selectedDevice?.id) { mutableStateOf(SamsungTvKey.HDMI1) }
    var selectedTvApp by remember(selectedDevice?.id) { mutableStateOf<SamsungTvApp?>(SamsungTvApp.YOUTUBE) }
    var customTvAppId by remember(selectedDevice?.id) { mutableStateOf("") }
    var wakeIfOff by remember(selectedDevice?.id) { mutableStateOf(true) }

    val routineTvKeys = remember {
        listOf(
            SamsungTvKey.HDMI1,
            SamsungTvKey.HDMI2,
            SamsungTvKey.HDMI3,
            SamsungTvKey.HDMI4,
            SamsungTvKey.TV,
            SamsungTvKey.SOURCE,
            SamsungTvKey.HOME,
            SamsungTvKey.RETURN,
            SamsungTvKey.MENU,
            SamsungTvKey.MUTE,
            SamsungTvKey.VOL_UP,
            SamsungTvKey.VOL_DOWN,
            SamsungTvKey.CH_UP,
            SamsungTvKey.CH_DOWN,
            SamsungTvKey.ENTER,
            SamsungTvKey.PLAY,
            SamsungTvKey.PAUSE,
            SamsungTvKey.STOP
        )
    }

    val isTvSelected = selectedDevice?.parsedType == DeviceType.TV
    val effectiveCustomAppId = customTvAppId.trim()
    val canConfirm = when {
        selectedDevice == null -> false
        isTvSelected && tvActionMode == 2 -> selectedTvApp != null || effectiveCustomAppId.isNotBlank()
        else -> true
    }

    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_control_devices_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = canConfirm,
        onBottomCancel = onCancel,
        onBottomConfirm = {
            selectedDevice?.let { dev ->
                val action = if (dev.parsedType == DeviceType.TV) {
                    when (tvActionMode) {
                        1 -> RoutineAction.ControlDevice(
                            deviceId = dev.id,
                            deviceName = dev.name,
                            powerOn = selectedTvKey != SamsungTvKey.POWER_OFF,
                            numericValue = null,
                            tvKey = selectedTvKey.keyCode,
                            wakeIfOff = wakeIfOff
                        )
                        2 -> {
                            val appId = if (effectiveCustomAppId.isNotBlank()) effectiveCustomAppId else selectedTvApp?.appId.orEmpty()
                            val appName = if (effectiveCustomAppId.isNotBlank()) effectiveCustomAppId else selectedTvApp?.label.orEmpty()
                            RoutineAction.ControlDevice(
                                deviceId = dev.id,
                                deviceName = dev.name,
                                powerOn = true,
                                numericValue = null,
                                tvAppId = appId,
                                tvAppName = appName,
                                wakeIfOff = wakeIfOff
                            )
                        }
                        else -> RoutineAction.ControlDevice(
                            deviceId = dev.id,
                            deviceName = dev.name,
                            powerOn = powerOn,
                            numericValue = if (powerOn) level.toLong() else 0L,
                            wakeIfOff = wakeIfOff
                        )
                    }
                } else {
                    RoutineAction.ControlDevice(
                        deviceId = dev.id,
                        deviceName = dev.name,
                        powerOn = powerOn,
                        numericValue = if (powerOn) level.toLong() else 0L
                    )
                }
                onConfirm(action)
            }
        }
    ) {
        if (devices.isNotEmpty() && onGenerateAiActions != null) {
            RoutineCardContainer {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = aiModelLabel,
                                tint = EclipseTheme.palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "AI Action Generator",
                                style = MaterialTheme.typography.titleMedium,
                                color = EclipseTheme.palette.inkPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EclipseTheme.palette.accent.copy(alpha = 0.16f),
                            modifier = Modifier.testTag("routine_ai_model_badge")
                        ) {
                            Text(
                                text = aiModelLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = EclipseTheme.palette.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isFullPremium) {
                            "Premium uses Eclipse AI 5 Uranium for multi-room actions."
                        } else {
                            "Free & Lite use Eclipse AI 4 Radium. Upgrade to Premium for Uranium."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EclipseTheme.palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = aiPrompt,
                        onValueChange = {
                            aiPrompt = it
                            aiError = null
                        },
                        placeholder = {
                            Text("e.g. Dim living room lights to 25% and set AC to 22°C")
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_ai_prompt_input")
                    )
                    Button(
                        onClick = {
                            if (aiPrompt.isBlank()) {
                                aiError = "Enter a prompt first."
                                return@Button
                            }
                            aiLoading = true
                            aiError = null
                            scope.launch {
                                val res = onGenerateAiActions(aiPrompt.trim())
                                aiLoading = false
                                res.onSuccess { generated ->
                                    aiGeneratedActions = generated
                                    selectedAiIds.clear()
                                    selectedAiIds.addAll(generated.map { it.id })
                                }.onFailure { err ->
                                    aiError = err.message ?: "Could not generate actions."
                                }
                            }
                        },
                        enabled = !aiLoading && aiPrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_ai_generate_btn")
                    ) {
                        if (aiLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating with $aiModelLabel…")
                        } else {
                            Text("Generate Actions")
                        }
                    }
                    if (!aiError.isNullOrBlank()) {
                        Text(
                            text = aiError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (aiGeneratedActions.isNotEmpty()) {
                        HorizontalDivider(color = EclipseTheme.palette.hairline)
                        Text(
                            text = "Suggested Actions",
                            style = MaterialTheme.typography.labelLarge,
                            color = EclipseTheme.palette.inkPrimary
                        )
                        aiGeneratedActions.forEach { act ->
                            val isChecked = act.id in selectedAiIds
                            val matchedDevice = devices.firstOrNull { it.id == act.deviceId }
                            val unit = when (matchedDevice?.parsedType) {
                                DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> "°C"
                                DeviceType.LIGHT, DeviceType.SPEAKER, DeviceType.TV, DeviceType.FAN_PURIFIER -> "%"
                                else -> ""
                            }
                            val summary = buildString {
                                when {
                                    act.tvAppName.isNotBlank() || act.tvAppId.isNotBlank() -> {
                                        append("Launch ${act.tvAppName.ifBlank { act.tvAppId }}")
                                    }
                                    act.tvKey.isNotBlank() -> {
                                        val keyLabel = SamsungTvKey.fromRawOrLabel(act.tvKey)?.label ?: act.tvKey
                                        append("TV Key: $keyLabel")
                                    }
                                    else -> {
                                        append(if (act.powerOn) "ON" else "OFF")
                                        if (act.powerOn && act.numericValue != null && unit.isNotEmpty()) {
                                            append(" • ${act.numericValue}$unit")
                                        }
                                    }
                                }
                                if (act.modeOrPreset.isNotBlank()) {
                                    append(" • ${act.modeOrPreset}")
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isChecked) selectedAiIds.remove(act.id) else selectedAiIds.add(act.id)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked && act.id !in selectedAiIds) selectedAiIds.add(act.id)
                                        if (!checked) selectedAiIds.remove(act.id)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.deviceName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = EclipseTheme.palette.inkPrimary
                                    )
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EclipseTheme.palette.inkSecondary
                                    )
                                }
                            }
                        }
                        val chosen = aiGeneratedActions.filter { it.id in selectedAiIds }
                        Button(
                            onClick = {
                                if (chosen.isNotEmpty()) {
                                    if (onConfirmMultiple != null) {
                                        onConfirmMultiple(chosen)
                                    } else {
                                        onConfirm(chosen.first())
                                    }
                                }
                            },
                            enabled = chosen.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("routine_ai_add_selected_btn")
                        ) {
                            Text("Add Selected Actions (${chosen.size})")
                        }
                    }
                }
            }
        }
        if (devices.isEmpty()) {
            RoutineCardContainer {
                Text(
                    text = stringResource(R.string.empty_no_device_linked),
                    color = EclipseTheme.palette.inkSecondary,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            RoutineCardContainer {
                devices.forEachIndexed { idx, dev ->
                    RadioRowItem(
                        label = "${dev.name} • ${dev.room}",
                        selected = selectedDevice?.id == dev.id,
                        showDivider = idx < devices.lastIndex,
                        testTag = "act_dev_${dev.id}",
                        onClick = { selectedDevice = dev }
                    )
                }
            }
            val current = selectedDevice
            if (current != null) {
                RoutineCardContainer {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (current.parsedType == DeviceType.TV) {
                            Text(
                                text = "TV Action",
                                style = MaterialTheme.typography.labelLarge,
                                color = EclipseTheme.palette.inkSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = tvActionMode == 0,
                                        onClick = { tvActionMode = 0 },
                                        label = { Text("Power") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("act_tv_mode_power")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = tvActionMode == 1,
                                        onClick = { tvActionMode = 1 },
                                        label = { Text("Remote Key / HDMI") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("act_tv_mode_key")
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = tvActionMode == 2,
                                        onClick = { tvActionMode = 2 },
                                        label = { Text("Launch App") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("act_tv_mode_app")
                                    )
                                }
                            }
                            HorizontalDivider(color = EclipseTheme.palette.hairline)
                        }

                        if (current.parsedType != DeviceType.TV || tvActionMode == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (powerOn) "Power ON" else "Power OFF",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EclipseTheme.palette.inkPrimary
                                )
                                Switch(
                                    checked = powerOn,
                                    onCheckedChange = { powerOn = it },
                                    modifier = Modifier.testTag("act_dev_power_switch")
                                )
                            }
                            if (powerOn && current.parsedType in listOf(
                                    DeviceType.LIGHT,
                                    DeviceType.SPEAKER,
                                    DeviceType.TV,
                                    DeviceType.AIR_CONDITIONER,
                                    DeviceType.THERMOSTAT,
                                    DeviceType.FAN_PURIFIER
                                )
                            ) {
                                val range = when (current.parsedType) {
                                    DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> 16f..30f
                                    else -> 5f..100f
                                }
                                val unit = when (current.parsedType) {
                                    DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> "°C"
                                    else -> "%"
                                }
                                Text(
                                    text = "Level: ${level.toInt()}$unit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EclipseTheme.palette.accent
                                )
                                Slider(
                                    value = level.coerceIn(range.start, range.endInclusive),
                                    onValueChange = { level = it },
                                    valueRange = range
                                )
                            }
                        } else if (tvActionMode == 1) {
                            Text(
                                text = "Choose Remote Key or HDMI Input",
                                style = MaterialTheme.typography.titleSmall,
                                color = EclipseTheme.palette.inkPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                routineTvKeys.forEach { key ->
                                    FilterChip(
                                        selected = selectedTvKey == key,
                                        onClick = { selectedTvKey = key },
                                        label = { Text(key.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("act_tv_key_${key.name.lowercase(Locale.US)}")
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Choose TV App to Launch",
                                style = MaterialTheme.typography.titleSmall,
                                color = EclipseTheme.palette.inkPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SamsungTvApp.entries.forEach { app ->
                                    FilterChip(
                                        selected = customTvAppId.isBlank() && selectedTvApp == app,
                                        onClick = {
                                            selectedTvApp = app
                                            customTvAppId = ""
                                        },
                                        label = { Text(app.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("act_tv_app_${app.name.lowercase(Locale.US)}")
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = customTvAppId,
                                onValueChange = { customTvAppId = it },
                                label = { Text("Custom Tizen App ID (optional)") },
                                placeholder = { Text("e.g. 111299001912") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("act_tv_custom_app_input")
                            )
                        }

                        if (current.parsedType == DeviceType.TV) {
                            HorizontalDivider(color = EclipseTheme.palette.hairline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Wake TV first if off",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EclipseTheme.palette.inkPrimary
                                    )
                                    Text(
                                        text = "Sends Wake-on-LAN before executing this command when the TV is powered off.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EclipseTheme.palette.inkSecondary
                                    )
                                }
                                Switch(
                                    checked = wakeIfOff,
                                    onCheckedChange = { wakeIfOff = it },
                                    modifier = Modifier.testTag("act_tv_wake_switch")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Matches the "Temporiser" screenshot: 3-column Hours : Minutes : Seconds wheel/stepper card
 * with floating "Cancel | Done" bottom pill.
 */
@Composable
fun DelayActionEditorScreen(
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.Delay) -> Unit
) {
    var hours by remember { mutableIntStateOf(0) }
    var minutes by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(10) }
    val valid = hours > 0 || minutes > 0 || seconds > 0

    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_delay_title),
        subtitle = stringResource(R.string.act_delay_subtitle),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = valid,
        onBottomCancel = onCancel,
        onBottomConfirm = {
            onConfirm(RoutineAction.Delay(hours = hours, minutes = minutes, seconds = seconds))
        }
    ) {
        RoutineCardContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberWheelColumn(
                    label = stringResource(R.string.act_delay_hours),
                    value = hours,
                    range = 0..24,
                    onValueChange = { hours = it },
                    testTagPrefix = "delay_h"
                )
                Text(":", style = MaterialTheme.typography.headlineLarge, color = EclipseTheme.palette.inkPrimary)
                NumberWheelColumn(
                    label = stringResource(R.string.act_delay_minutes),
                    value = minutes,
                    range = 0..59,
                    onValueChange = { minutes = it },
                    testTagPrefix = "delay_m"
                )
                Text(":", style = MaterialTheme.typography.headlineLarge, color = EclipseTheme.palette.inkPrimary)
                NumberWheelColumn(
                    label = stringResource(R.string.act_delay_seconds),
                    value = seconds,
                    range = 0..59,
                    onValueChange = { seconds = it },
                    testTagPrefix = "delay_s"
                )
            }
        }
    }
}

@Composable
private fun NumberWheelColumn(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    testTagPrefix: String
) {
    val palette = EclipseTheme.palette
    val prev = if (value - 1 < range.first) range.last else value - 1
    val next = if (value + 1 > range.last) range.first else value + 1

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkSecondary
        )
        IconButton(
            onClick = { onValueChange(prev) },
            modifier = Modifier.testTag("${testTagPrefix}_dec")
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Decrease $label", tint = palette.inkSecondary)
        }
        Text(
            text = String.format(Locale.US, "%02d", prev),
            fontSize = 22.sp,
            color = palette.inkSecondary.copy(alpha = 0.4f),
            modifier = Modifier.clickable { onValueChange(prev) }
        )
        Text(
            text = String.format(Locale.US, "%02d", value),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = palette.inkPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("${testTagPrefix}_val")
        )
        Text(
            text = String.format(Locale.US, "%02d", next),
            fontSize = 22.sp,
            color = palette.inkSecondary.copy(alpha = 0.4f),
            modifier = Modifier.clickable { onValueChange(next) }
        )
        IconButton(
            onClick = { onValueChange(next) },
            modifier = Modifier.testTag("${testTagPrefix}_inc")
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Increase $label", tint = palette.inkSecondary)
        }
    }
}

/**
 * Matches the "Signalement à une/des personnes" submenu screenshot (3 rows).
 */
@Composable
fun NotifySubMenuScreen(
    onBack: () -> Unit,
    onSelectSendNotification: () -> Unit,
    onSelectSpeakSpeaker: () -> Unit,
    onSelectConfirmRun: () -> Unit
) {
    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_notify_title),
        onBack = onBack
    ) {
        RoutineCardContainer {
            RoutineCategoryRow(
                icon = Icons.Rounded.Notifications,
                iconTint = RoutineAmberMegaphone,
                title = stringResource(R.string.act_notify_send_members),
                testTag = "notify_opt_members",
                onClick = onSelectSendNotification
            )
            RoutineCategoryRow(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                iconTint = RoutineAmberMegaphone,
                title = stringResource(R.string.act_notify_speak_speaker),
                testTag = "notify_opt_speaker",
                onClick = onSelectSpeakSpeaker
            )
            RoutineCategoryRow(
                icon = Icons.Rounded.PlayCircleOutline,
                iconTint = RoutineSkyBlue,
                title = stringResource(R.string.act_notify_confirm_run),
                showDivider = false,
                testTag = "notify_opt_confirm",
                onClick = onSelectConfirmRun
            )
        }
    }
}

/**
 * Matches the "Envoi notification à des membres" screenshot.
 */
@Composable
fun NotifyMembersEditorScreen(
    admins: List<AdminContact>,
    cameras: List<SmartDevice>,
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.NotifyMembers) -> Unit
) {
    var message by remember { mutableStateOf("") }
    var sendToAll by remember { mutableStateOf(true) }
    val selectedMembers = remember { mutableStateListOf<String>() }
    var selectedCameraId by remember { mutableStateOf("") }

    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_notify_send_members),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = message.isNotBlank(),
        onBottomCancel = onCancel,
        onBottomConfirm = {
            val cam = cameras.firstOrNull { it.id == selectedCameraId }
            onConfirm(
                RoutineAction.NotifyMembers(
                    message = message.trim(),
                    targetMembers = if (sendToAll) emptyList() else selectedMembers.toList(),
                    attachCameraDeviceId = cam?.id.orEmpty(),
                    attachCameraName = cam?.name.orEmpty()
                )
            )
        }
    ) {
        RoutineCardContainer {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.act_notify_message_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = RoutineSkyBlue
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    placeholder = { Text(stringResource(R.string.act_notify_message_hint)) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notify_message_input")
                )
            }
        }

        RoutineCardContainer {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sendToAll = !sendToAll }
                        .testTag("notify_members_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.act_notify_specific_members),
                            style = MaterialTheme.typography.titleMedium,
                            color = EclipseTheme.palette.inkPrimary
                        )
                        Text(
                            text = if (sendToAll || selectedMembers.isEmpty()) {
                                stringResource(R.string.act_notify_all_members)
                            } else {
                                selectedMembers.joinToString(", ")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = RoutineSkyBlue
                        )
                    }
                    Switch(checked = !sendToAll, onCheckedChange = { sendToAll = !it })
                }

                if (!sendToAll && admins.isNotEmpty()) {
                    admins.forEach { admin ->
                        val label = admin.displayName.ifBlank { admin.email }
                        val checked = label in selectedMembers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedMembers.remove(label) else selectedMembers.add(label)
                                }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked && !checked) selectedMembers.add(label)
                                    else if (!isChecked) selectedMembers.remove(label)
                                }
                            )
                            Text(label, color = EclipseTheme.palette.inkPrimary)
                        }
                    }
                }

                HorizontalDivider(thickness = 0.8.dp, color = EclipseTheme.palette.hairline)

                Column {
                    Text(
                        text = stringResource(R.string.act_notify_attach_camera),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (cameras.isEmpty()) EclipseTheme.palette.inkSecondary else EclipseTheme.palette.inkPrimary
                    )
                    if (cameras.isEmpty()) {
                        Text(
                            text = stringResource(R.string.act_notify_no_camera),
                            style = MaterialTheme.typography.bodySmall,
                            color = EclipseTheme.palette.inkSecondary
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(cameras, key = { it.id }) { cam ->
                                FilterChip(
                                    selected = selectedCameraId == cam.id,
                                    onClick = {
                                        selectedCameraId = if (selectedCameraId == cam.id) "" else cam.id
                                    },
                                    label = { Text(cam.name) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeakMessageEditorScreen(
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.SpeakOnSpeaker) -> Unit
) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }

    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_notify_speak_speaker),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = message.isNotBlank(),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(RoutineAction.SpeakOnSpeaker(message = message.trim())) }
    ) {
        RoutineCardContainer {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.act_notify_message_label)) },
                    placeholder = { Text(stringResource(R.string.act_notify_message_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speak_message_input")
                )
                TextButton(
                    onClick = { RoutineNotificationAndSpeechHelper.speakAnnouncement(context, message) },
                    enabled = message.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Speaker Voice")
                }
            }
        }
    }
}

@Composable
fun ConfirmRunEditorScreen(
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.ConfirmToRun) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_notify_confirm_run),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(RoutineAction.ConfirmToRun(promptMessage = prompt.trim())) }
    ) {
        RoutineCardContainer {
            Column(modifier = Modifier.padding(18.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(R.string.act_notify_message_label)) },
                    placeholder = { Text("Ask before running next actions…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_prompt_input")
                )
            }
        }
    }
}

/**
 * Matches the "Modification du mode de ce lieu" screenshot: Présent / Absent / Urgent radio card.
 */
@Composable
fun LocationModePickerScreen(
    title: String,
    initialMode: HouseholdLocationMode = HouseholdLocationMode.PRESENT,
    onCancel: () -> Unit,
    onConfirm: (HouseholdLocationMode) -> Unit
) {
    var selected by remember { mutableStateOf(initialMode) }
    RoutineSubScreenScaffold(
        title = title,
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(selected) }
    ) {
        RoutineCardContainer {
            HouseholdLocationMode.entries.forEachIndexed { idx, mode ->
                RadioRowItem(
                    label = locationModeLabel(mode),
                    selected = selected == mode,
                    showDivider = idx < HouseholdLocationMode.entries.lastIndex,
                    testTag = "loc_mode_${mode.name}",
                    onClick = { selected = mode }
                )
            }
        }
    }
}

@Composable
fun SecurityModePickerScreen(
    title: String,
    initialMode: HouseholdSecurityMode = HouseholdSecurityMode.ARMED_AWAY,
    onCancel: () -> Unit,
    onConfirm: (HouseholdSecurityMode) -> Unit
) {
    var selected by remember { mutableStateOf(initialMode) }
    RoutineSubScreenScaffold(
        title = title,
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        onBottomCancel = onCancel,
        onBottomConfirm = { onConfirm(selected) }
    ) {
        RoutineCardContainer {
            HouseholdSecurityMode.entries.forEachIndexed { idx, mode ->
                RadioRowItem(
                    label = securityModeLabel(mode),
                    selected = selected == mode,
                    showDivider = idx < HouseholdSecurityMode.entries.lastIndex,
                    testTag = "sec_mode_${mode.name}",
                    onClick = { selected = mode }
                )
            }
        }
    }
}

@Composable
fun RunRoutinePickerScreen(
    existingRoutines: List<SmartRoutine>,
    editingRoutineId: String?,
    onCancel: () -> Unit,
    onConfirm: (RoutineAction.RunAnotherRoutine) -> Unit
) {
    val candidates = existingRoutines.filter { it.id != editingRoutineId }
    var selected by remember { mutableStateOf(candidates.firstOrNull()) }

    RoutineSubScreenScaffold(
        title = stringResource(R.string.act_run_routines_title),
        onBack = onCancel,
        bottomCancelLabel = stringResource(R.string.routines_btn_cancel),
        bottomConfirmLabel = stringResource(R.string.routines_btn_done),
        bottomConfirmEnabled = selected != null,
        onBottomCancel = onCancel,
        onBottomConfirm = {
            selected?.let { rt ->
                onConfirm(
                    RoutineAction.RunAnotherRoutine(
                        targetRoutineId = rt.id,
                        targetRoutineName = rt.name
                    )
                )
            }
        }
    ) {
        if (candidates.isEmpty()) {
            RoutineCardContainer {
                Text(
                    text = stringResource(R.string.routines_empty),
                    color = EclipseTheme.palette.inkSecondary,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            RoutineCardContainer {
                candidates.forEachIndexed { idx, rt ->
                    RadioRowItem(
                        label = rt.name,
                        selected = selected?.id == rt.id,
                        showDivider = idx < candidates.lastIndex,
                        testTag = "chain_routine_${rt.id}",
                        onClick = { selected = rt }
                    )
                }
            }
        }
    }
}

@Composable
fun RadioRowItem(
    label: String,
    selected: Boolean,
    showDivider: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EclipseTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag(testTag)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = RoutineSkyBlue)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = palette.hairline,
                modifier = Modifier.padding(start = 64.dp, end = 16.dp)
            )
        }
    }
}

@Composable
fun locationModeLabel(mode: HouseholdLocationMode): String = when (mode) {
    HouseholdLocationMode.PRESENT -> stringResource(R.string.mode_location_present)
    HouseholdLocationMode.AWAY -> stringResource(R.string.mode_location_away)
    HouseholdLocationMode.URGENT -> stringResource(R.string.mode_location_urgent)
}

@Composable
fun securityModeLabel(mode: HouseholdSecurityMode): String = when (mode) {
    HouseholdSecurityMode.ARMED_AWAY -> stringResource(R.string.mode_security_armed_away)
    HouseholdSecurityMode.ARMED_STAY -> stringResource(R.string.mode_security_armed_stay)
    HouseholdSecurityMode.DISARMED -> stringResource(R.string.mode_security_disarmed)
}

@Composable
fun weatherLabel(weather: WeatherConditionType): String = when (weather) {
    WeatherConditionType.CLEAR -> stringResource(R.string.weather_clear)
    WeatherConditionType.RAIN -> stringResource(R.string.weather_rain)
    WeatherConditionType.CLOUDY -> stringResource(R.string.weather_cloudy)
    WeatherConditionType.STORM -> stringResource(R.string.weather_storm)
    WeatherConditionType.HOT -> stringResource(R.string.weather_hot)
    WeatherConditionType.COLD -> stringResource(R.string.weather_cold)
}

@Composable
fun describeCondition(condition: RoutineCondition): String = when (condition) {
    is RoutineCondition.ManuallyRun -> stringResource(R.string.cond_manual_title)
    is RoutineCondition.TimeSchedule -> "${stringResource(R.string.cond_time_title)} • ${condition.formattedTime()}"
    is RoutineCondition.DeviceStatus -> "${condition.deviceName} → ${if (condition.expectedPowerOn) "ON" else "OFF"}"
    is RoutineCondition.MemberLocation -> when (condition.presence) {
        MemberPresenceTrigger.ARRIVE_HOME -> stringResource(R.string.presence_arrive_home)
        MemberPresenceTrigger.LEAVE_HOME -> stringResource(R.string.presence_leave_home)
    }
    is RoutineCondition.LocationModeTrigger -> "${stringResource(R.string.cond_location_mode_title)} • ${locationModeLabel(condition.mode)}"
    is RoutineCondition.WeatherTrigger -> "${stringResource(R.string.cond_weather_title)} • ${weatherLabel(condition.condition)}"
    is RoutineCondition.SecurityModeTrigger -> "${stringResource(R.string.cond_security_mode_title)} • ${securityModeLabel(condition.mode)}"
}

@Composable
fun describeAction(action: RoutineAction): String = when (action) {
    is RoutineAction.ControlDevice -> {
        val wakeSuffix = if (action.wakeIfOff && (action.tvAppId.isNotBlank() || action.tvKey.isNotBlank())) {
            " (Wake if off)"
        } else ""
        when {
            action.tvAppName.isNotBlank() || action.tvAppId.isNotBlank() -> {
                "${action.deviceName} → Launch ${action.tvAppName.ifBlank { action.tvAppId }}$wakeSuffix"
            }
            action.tvKey.isNotBlank() -> {
                val keyLabel = SamsungTvKey.fromRawOrLabel(action.tvKey)?.label ?: action.tvKey
                "${action.deviceName} → $keyLabel$wakeSuffix"
            }
            else -> {
                val state = if (action.powerOn) "ON" else "OFF"
                val valSuffix = action.numericValue?.takeIf { action.powerOn && it > 0 }?.let { " ($it)" }.orEmpty()
                "${action.deviceName} → $state$valSuffix"
            }
        }
    }
    is RoutineAction.Delay -> "${stringResource(R.string.act_delay_title)} • ${action.formattedDuration()}"
    is RoutineAction.NotifyMembers -> "${stringResource(R.string.act_notify_send_members)}: \"${action.message.take(28)}\""
    is RoutineAction.SpeakOnSpeaker -> "${stringResource(R.string.act_notify_speak_speaker)}: \"${action.message.take(28)}\""
    is RoutineAction.ConfirmToRun -> stringResource(R.string.act_notify_confirm_run)
    is RoutineAction.ChangeLocationMode -> "${stringResource(R.string.act_location_mode_title)} → ${locationModeLabel(action.mode)}"
    is RoutineAction.RunAnotherRoutine -> "${stringResource(R.string.act_run_routines_title)}: ${action.targetRoutineName}"
    is RoutineAction.ChangeSecurityMode -> "${stringResource(R.string.act_security_mode_title)} → ${securityModeLabel(action.mode)}"
}
