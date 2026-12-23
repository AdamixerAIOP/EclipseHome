package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.DailyTimeSlot
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.newRoutineItemId
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme

private enum class RoutineBuilderStep {
    MAIN,
    IF_MENU,
    IF_TIME,
    IF_DEVICE,
    IF_MEMBER_LOCATION,
    IF_LOCATION_MODE,
    IF_WEATHER,
    IF_SECURITY_MODE,
    THEN_MENU,
    THEN_CONTROL_DEVICE,
    THEN_DELAY,
    THEN_NOTIFY_MENU,
    THEN_NOTIFY_MEMBERS,
    THEN_SPEAK_SPEAKER,
    THEN_CONFIRM_RUN,
    THEN_LOCATION_MODE,
    THEN_RUN_ROUTINE,
    THEN_SECURITY_MODE,
    DAILY_ADD_SLOT_TIME
}

@Composable
fun CreateRoutineOverlay(
    editingRoutine: SmartRoutine? = null,
    devices: List<SmartDevice>,
    admins: List<AdminContact>,
    existingRoutines: List<SmartRoutine>,
    isFullPremium: Boolean = false,
    onGenerateAiDeviceActions: (suspend (String) -> Result<List<RoutineAction.ControlDevice>>)? = null,
    onGenerateAiConditions: (suspend (String) -> Result<List<RoutineCondition>>)? = null,
    onGenerateAiActions: (suspend (String) -> Result<List<RoutineAction>>)? = null,
    onCancel: () -> Unit,
    onSave: (SmartRoutine) -> Unit
) {
    var step by remember { mutableStateOf(RoutineBuilderStep.MAIN) }
    var routineName by remember(editingRoutine?.id) { mutableStateOf(editingRoutine?.name.orEmpty()) }
    var routineKind by remember(editingRoutine?.id) { mutableStateOf(editingRoutine?.kind ?: RoutineKind.IF_THEN) }
    val conditions = remember(editingRoutine?.id) {
        mutableStateListOf<RoutineCondition>().apply {
            editingRoutine?.conditions?.let { addAll(it) }
        }
    }
    val actions = remember(editingRoutine?.id) {
        mutableStateListOf<RoutineAction>().apply {
            editingRoutine?.actions?.let { addAll(it) }
        }
    }
    val dailySlots = remember(editingRoutine?.id) {
        mutableStateListOf<DailyTimeSlot>().apply {
            editingRoutine?.dailySlots?.let { addAll(it) }
        }
    }
    // When adding a Then action to a specific Daily slot, track which slot receives it.
    var activeDailySlotIdForAction by remember { mutableStateOf<String?>(null) }

    fun addActionToTarget(action: RoutineAction) {
        val slotId = activeDailySlotIdForAction
        if (routineKind == RoutineKind.DAILY && slotId != null) {
            val idx = dailySlots.indexOfFirst { it.id == slotId }
            if (idx >= 0) {
                val existing = dailySlots[idx]
                dailySlots[idx] = existing.copy(actions = existing.actions + action)
            }
        } else {
            actions.add(action)
        }
        activeDailySlotIdForAction = null
        step = RoutineBuilderStep.MAIN
    }

    fun addActionsToTarget(newActions: List<RoutineAction>) {
        if (newActions.isEmpty()) return
        val slotId = activeDailySlotIdForAction
        if (routineKind == RoutineKind.DAILY && slotId != null) {
            val idx = dailySlots.indexOfFirst { it.id == slotId }
            if (idx >= 0) {
                val existing = dailySlots[idx]
                dailySlots[idx] = existing.copy(actions = existing.actions + newActions)
            }
        } else {
            actions.addAll(newActions)
        }
        activeDailySlotIdForAction = null
        step = RoutineBuilderStep.MAIN
    }

    fun addConditionsToTarget(newConditions: List<RoutineCondition>) {
        if (newConditions.isEmpty()) return
        conditions.addAll(newConditions)
        step = RoutineBuilderStep.MAIN
    }

    fun handleBack() {
        step = when (step) {
            RoutineBuilderStep.MAIN -> {
                onCancel()
                RoutineBuilderStep.MAIN
            }
            RoutineBuilderStep.IF_TIME,
            RoutineBuilderStep.IF_DEVICE,
            RoutineBuilderStep.IF_MEMBER_LOCATION,
            RoutineBuilderStep.IF_LOCATION_MODE,
            RoutineBuilderStep.IF_WEATHER,
            RoutineBuilderStep.IF_SECURITY_MODE -> RoutineBuilderStep.IF_MENU
            RoutineBuilderStep.THEN_NOTIFY_MEMBERS,
            RoutineBuilderStep.THEN_SPEAK_SPEAKER,
            RoutineBuilderStep.THEN_CONFIRM_RUN -> RoutineBuilderStep.THEN_NOTIFY_MENU
            RoutineBuilderStep.THEN_CONTROL_DEVICE,
            RoutineBuilderStep.THEN_DELAY,
            RoutineBuilderStep.THEN_NOTIFY_MENU,
            RoutineBuilderStep.THEN_LOCATION_MODE,
            RoutineBuilderStep.THEN_RUN_ROUTINE,
            RoutineBuilderStep.THEN_SECURITY_MODE -> RoutineBuilderStep.THEN_MENU
            RoutineBuilderStep.IF_MENU,
            RoutineBuilderStep.THEN_MENU,
            RoutineBuilderStep.DAILY_ADD_SLOT_TIME -> {
                activeDailySlotIdForAction = null
                RoutineBuilderStep.MAIN
            }
        }
    }

    BackHandler { handleBack() }

    val cameras = remember(devices) { devices.filter { it.parsedType == DeviceType.CAMERA } }

    when (step) {
        RoutineBuilderStep.MAIN -> {
            val canSave = when (routineKind) {
                RoutineKind.IF_THEN -> actions.isNotEmpty()
                RoutineKind.DAILY -> dailySlots.any { it.actions.isNotEmpty() }
            }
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
                        .padding(horizontal = 18.dp)
                        .padding(top = 18.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = if (editingRoutine != null) {
                            stringResource(R.string.routines_edit_title)
                        } else {
                            stringResource(R.string.routines_create_title)
                        },
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary,
                        modifier = Modifier.testTag("create_routine_header")
                    )

                    OutlinedTextField(
                        value = routineName,
                        onValueChange = { routineName = it },
                        label = { Text(stringResource(R.string.routines_name_label)) },
                        placeholder = { Text(stringResource(R.string.routines_name_placeholder)) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routine_name_input")
                    )

                    if (routineKind == RoutineKind.IF_THEN) {
                        // IF (Si) Section
                        Text(
                            text = stringResource(R.string.routines_section_if),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.inkPrimary
                        )

                        if (conditions.isNotEmpty()) {
                            RoutineCardContainer {
                                conditions.forEachIndexed { idx, cond ->
                                    AddedItemRow(
                                        text = describeCondition(cond),
                                        showDivider = idx < conditions.lastIndex,
                                        removeTestTag = "remove_cond_${cond.id}",
                                        onRemove = { conditions.removeAt(idx) }
                                    )
                                }
                            }
                        }

                        AddPillButton(
                            label = stringResource(R.string.routines_add_condition),
                            testTag = "add_condition_pill",
                            onClick = { step = RoutineBuilderStep.IF_MENU }
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // THEN (Alors) Section
                        Text(
                            text = stringResource(R.string.routines_section_then),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.inkPrimary
                        )

                        if (actions.isNotEmpty()) {
                            RoutineCardContainer {
                                actions.forEachIndexed { idx, act ->
                                    AddedItemRow(
                                        text = "${idx + 1}. ${describeAction(act)}",
                                        showDivider = idx < actions.lastIndex,
                                        removeTestTag = "remove_act_${act.id}",
                                        onRemove = { actions.removeAt(idx) }
                                    )
                                }
                            }
                        }

                        AddPillButton(
                            label = stringResource(R.string.routines_add_action),
                            testTag = "add_action_pill",
                            onClick = {
                                activeDailySlotIdForAction = null
                                step = RoutineBuilderStep.THEN_MENU
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Daily Routine Card (exact match to screenshot)
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = palette.cardColor,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    routineKind = RoutineKind.DAILY
                                    if (dailySlots.isEmpty()) {
                                        dailySlots.add(DailyTimeSlot(hour = 8, minute = 0))
                                    }
                                }
                                .testTag("switch_daily_routine_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(20.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(RoutineSkyBlue.copy(alpha = 0.14f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = stringResource(R.string.routines_daily_title),
                                        tint = RoutineSkyBlue,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.routines_daily_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.inkPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.routines_daily_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        // Daily Routine Multi-Time-Slot Builder
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.routines_daily_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = RoutineSkyBlue
                            )
                            OutlinedButton(
                                onClick = { routineKind = RoutineKind.IF_THEN },
                                modifier = Modifier.testTag("switch_back_if_then_btn")
                            ) {
                                Text("${stringResource(R.string.routines_section_if)} / ${stringResource(R.string.routines_section_then)}")
                            }
                        }

                        dailySlots.forEachIndexed { slotIdx, slot ->
                            RoutineCardContainer {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = RoutineSkyBlue)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = slot.formattedTime(),
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                color = palette.inkPrimary
                                            )
                                        }
                                        if (dailySlots.size > 1) {
                                            IconButton(onClick = { dailySlots.removeAt(slotIdx) }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove slot", tint = palette.inkSecondary)
                                            }
                                        }
                                    }

                                    slot.actions.forEachIndexed { actIdx, act ->
                                        AddedItemRow(
                                            text = describeAction(act),
                                            showDivider = actIdx < slot.actions.lastIndex,
                                            removeTestTag = "remove_slot_act_${act.id}",
                                            onRemove = {
                                                dailySlots[slotIdx] = slot.copy(
                                                    actions = slot.actions.filterNot { it.id == act.id }
                                                )
                                            }
                                        )
                                    }

                                    AddPillButton(
                                        label = stringResource(R.string.routines_add_action),
                                        testTag = "daily_slot_add_action_$slotIdx",
                                        onClick = {
                                            activeDailySlotIdForAction = slot.id
                                            step = RoutineBuilderStep.THEN_MENU
                                        }
                                    )
                                }
                            }
                        }

                        AddPillButton(
                            label = stringResource(R.string.routines_daily_add_slot),
                            testTag = "daily_add_slot_pill",
                            onClick = { step = RoutineBuilderStep.DAILY_ADD_SLOT_TIME }
                        )
                    }
                }

                val defaultAutoName = if (routineKind == RoutineKind.DAILY) {
                    stringResource(R.string.routines_daily_title)
                } else {
                    actions.firstOrNull()?.let { describeAction(it).take(32) } ?: stringResource(R.string.routines_title)
                }

                RoutineFloatingBottomPill(
                    cancelLabel = stringResource(R.string.routines_btn_cancel),
                    confirmLabel = stringResource(R.string.routines_btn_save),
                    confirmEnabled = canSave,
                    onCancel = onCancel,
                    onConfirm = {
                        val finalConditions = if (routineKind == RoutineKind.IF_THEN && conditions.isEmpty()) {
                            listOf(RoutineCondition.ManuallyRun())
                        } else {
                            conditions.toList()
                        }
                        val built = SmartRoutine(
                            id = editingRoutine?.id ?: newRoutineItemId("sr"),
                            name = routineName.trim().ifBlank { defaultAutoName }.take(60),
                            kind = routineKind,
                            enabled = editingRoutine?.enabled ?: true,
                            conditions = finalConditions,
                            actions = if (routineKind == RoutineKind.IF_THEN) actions.toList() else emptyList(),
                            dailySlots = if (routineKind == RoutineKind.DAILY) dailySlots.toList() else emptyList(),
                            lastRunAtMillis = editingRoutine?.lastRunAtMillis ?: 0L,
                            lastRunSummary = editingRoutine?.lastRunSummary.orEmpty(),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        onSave(built)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp)
                )
            }
        }

        RoutineBuilderStep.IF_MENU -> IfConditionMenuScreen(
            isFullPremium = isFullPremium,
            onGenerateAiConditions = onGenerateAiConditions,
            onAddGeneratedConditions = { addConditionsToTarget(it) },
            onBack = { step = RoutineBuilderStep.MAIN },
            onSelectManual = {
                if (conditions.none { it is RoutineCondition.ManuallyRun }) {
                    conditions.add(RoutineCondition.ManuallyRun())
                }
                step = RoutineBuilderStep.MAIN
            },
            onSelectTime = { step = RoutineBuilderStep.IF_TIME },
            onSelectDeviceStatus = { step = RoutineBuilderStep.IF_DEVICE },
            onSelectMemberLocation = { step = RoutineBuilderStep.IF_MEMBER_LOCATION },
            onSelectLocationMode = { step = RoutineBuilderStep.IF_LOCATION_MODE },
            onSelectWeather = { step = RoutineBuilderStep.IF_WEATHER },
            onSelectSecurityMode = { step = RoutineBuilderStep.IF_SECURITY_MODE }
        )

        RoutineBuilderStep.IF_TIME -> TimeConditionEditorScreen(
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { h, m, days ->
                conditions.add(RoutineCondition.TimeSchedule(hour = h, minute = m, daysOfWeek = days))
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.IF_DEVICE -> DeviceStatusConditionEditorScreen(
            devices = devices,
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { cond ->
                conditions.add(cond)
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.IF_MEMBER_LOCATION -> MemberLocationConditionEditorScreen(
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { presence ->
                conditions.add(RoutineCondition.MemberLocation(presence = presence))
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.IF_LOCATION_MODE -> LocationModePickerScreen(
            title = stringResource(R.string.cond_location_mode_title),
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { mode ->
                conditions.add(RoutineCondition.LocationModeTrigger(mode = mode))
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.IF_WEATHER -> WeatherConditionEditorScreen(
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { w ->
                conditions.add(RoutineCondition.WeatherTrigger(condition = w))
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.IF_SECURITY_MODE -> SecurityModePickerScreen(
            title = stringResource(R.string.cond_security_mode_title),
            onCancel = { step = RoutineBuilderStep.IF_MENU },
            onConfirm = { sec ->
                conditions.add(RoutineCondition.SecurityModeTrigger(mode = sec))
                step = RoutineBuilderStep.MAIN
            }
        )

        RoutineBuilderStep.THEN_MENU -> ThenActionMenuScreen(
            isFullPremium = isFullPremium,
            onGenerateAiActions = onGenerateAiActions,
            onAddGeneratedActions = { addActionsToTarget(it) },
            onBack = {
                activeDailySlotIdForAction = null
                step = RoutineBuilderStep.MAIN
            },
            onSelectControlDevices = { step = RoutineBuilderStep.THEN_CONTROL_DEVICE },
            onSelectDelay = { step = RoutineBuilderStep.THEN_DELAY },
            onSelectNotifyMenu = { step = RoutineBuilderStep.THEN_NOTIFY_MENU },
            onSelectLocationMode = { step = RoutineBuilderStep.THEN_LOCATION_MODE },
            onSelectRunRoutine = { step = RoutineBuilderStep.THEN_RUN_ROUTINE },
            onSelectSecurityMode = { step = RoutineBuilderStep.THEN_SECURITY_MODE }
        )

        RoutineBuilderStep.THEN_CONTROL_DEVICE -> ControlDeviceActionEditorScreen(
            devices = devices,
            isFullPremium = isFullPremium,
            onGenerateAiActions = onGenerateAiDeviceActions,
            onConfirmMultiple = { addActionsToTarget(it) },
            onCancel = { step = RoutineBuilderStep.THEN_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_DELAY -> DelayActionEditorScreen(
            onCancel = { step = RoutineBuilderStep.THEN_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_NOTIFY_MENU -> NotifySubMenuScreen(
            onBack = { step = RoutineBuilderStep.THEN_MENU },
            onSelectSendNotification = { step = RoutineBuilderStep.THEN_NOTIFY_MEMBERS },
            onSelectSpeakSpeaker = { step = RoutineBuilderStep.THEN_SPEAK_SPEAKER },
            onSelectConfirmRun = { step = RoutineBuilderStep.THEN_CONFIRM_RUN }
        )

        RoutineBuilderStep.THEN_NOTIFY_MEMBERS -> NotifyMembersEditorScreen(
            admins = admins,
            cameras = cameras,
            onCancel = { step = RoutineBuilderStep.THEN_NOTIFY_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_SPEAK_SPEAKER -> SpeakMessageEditorScreen(
            onCancel = { step = RoutineBuilderStep.THEN_NOTIFY_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_CONFIRM_RUN -> ConfirmRunEditorScreen(
            onCancel = { step = RoutineBuilderStep.THEN_NOTIFY_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_LOCATION_MODE -> LocationModePickerScreen(
            title = stringResource(R.string.act_location_mode_title),
            onCancel = { step = RoutineBuilderStep.THEN_MENU },
            onConfirm = { mode -> addActionToTarget(RoutineAction.ChangeLocationMode(mode = mode)) }
        )

        RoutineBuilderStep.THEN_RUN_ROUTINE -> RunRoutinePickerScreen(
            existingRoutines = existingRoutines,
            editingRoutineId = editingRoutine?.id,
            onCancel = { step = RoutineBuilderStep.THEN_MENU },
            onConfirm = { addActionToTarget(it) }
        )

        RoutineBuilderStep.THEN_SECURITY_MODE -> SecurityModePickerScreen(
            title = stringResource(R.string.act_security_mode_title),
            onCancel = { step = RoutineBuilderStep.THEN_MENU },
            onConfirm = { sec -> addActionToTarget(RoutineAction.ChangeSecurityMode(mode = sec)) }
        )

        RoutineBuilderStep.DAILY_ADD_SLOT_TIME -> TimeConditionEditorScreen(
            initialHour = when (dailySlots.size) {
                0 -> 8
                1 -> 14
                else -> 20
            },
            initialMinute = 0,
            showDaysSelector = false,
            onCancel = { step = RoutineBuilderStep.MAIN },
            onConfirm = { h, m, _ ->
                dailySlots.add(DailyTimeSlot(hour = h, minute = m))
                step = RoutineBuilderStep.MAIN
            }
        )
    }
}

@Composable
private fun AddPillButton(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.cardColor,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = label,
                tint = RoutinePlusGreen,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
        }
    }
}

@Composable
private fun AddedItemRow(
    text: String,
    showDivider: Boolean,
    removeTestTag: String,
    onRemove: () -> Unit
) {
    val palette = EclipseTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag(removeTestTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = palette.hairline,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }
    }
}
