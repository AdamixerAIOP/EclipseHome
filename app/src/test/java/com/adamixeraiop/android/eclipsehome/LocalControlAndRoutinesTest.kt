package com.adamixeraiop.android.eclipsehome

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.LanDeviceClient
import com.adamixeraiop.android.eclipsehome.core.LanProtocol
import com.adamixeraiop.android.eclipsehome.core.LocalRoutineStore
import com.adamixeraiop.android.eclipsehome.core.RoutineTriggerMatcher
import com.adamixeraiop.android.eclipsehome.data.model.DailyTimeSlot
import com.adamixeraiop.android.eclipsehome.data.model.DeviceToolsHelper
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import com.adamixeraiop.android.eclipsehome.ui.screens.CreateRoutineOverlay
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class LocalControlAndRoutinesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `lan protocols and endpoint helpers validate IP, MAC, webhooks, and BLE overrides`() {
        assertTrue(LanDeviceClient.isValidIpv4("192.168.1.42"))
        assertFalse(LanDeviceClient.isValidIpv4("999.1.1.1"))
        assertTrue(LanDeviceClient.isValidMac("AA:BB:CC:DD:EE:FF"))
        assertTrue(LanDeviceClient.isValidMac("aa-bb-cc-dd-ee-ff"))
        assertFalse(LanDeviceClient.isValidMac("invalid"))

        assertEquals(38899, LanDeviceClient.parsePortOrDefault("", LanProtocol.WIZ_UDP))
        assertEquals(55443, LanDeviceClient.parsePortOrDefault("", LanProtocol.YEELIGHT_TCP))
        assertEquals(8060, LanDeviceClient.parsePortOrDefault("", LanProtocol.ROKU_TV))
        assertEquals(LanProtocol.SHELLY, LanProtocol.fromId("shelly"))

        val manualDevice = SmartDevice(
            id = "dev_1",
            name = "Imported Lamp",
            deviceType = DeviceType.LIGHT.name,
            connectionKind = "MANUAL",
            toolsStateJson = DeviceToolsHelper.encodeTools(
                mapOf(
                    "bleAddress" to "A4:C1:38:11:22:33",
                    "customOnUrl" to "http://192.168.1.20/on"
                )
            )
        )
        assertEquals("A4:C1:38:11:22:33", manualDevice.effectiveBluetoothAddress)
        assertTrue(manualDevice.isBluetoothLinked)
        assertTrue(manualDevice.hasCustomWebhook)
        assertTrue(manualDevice.hasLocalEndpoint)
    }

    @Test
    fun `routine store round-trips complex if-then and daily routines and matches triggers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val routine = SmartRoutine(
            id = "sr_test_1",
            name = "Evening Arrival",
            kind = RoutineKind.IF_THEN,
            enabled = true,
            conditions = listOf(
                RoutineCondition.TimeSchedule(hour = 19, minute = 30, daysOfWeek = listOf(1, 2, 3, 4, 5)),
                RoutineCondition.DeviceStatus(deviceId = "d1", deviceName = "Porch Light", expectedPowerOn = true),
                RoutineCondition.LocationModeTrigger(mode = HouseholdLocationMode.PRESENT),
                RoutineCondition.SecurityModeTrigger(mode = HouseholdSecurityMode.DISARMED),
                RoutineCondition.WeatherTrigger(condition = WeatherConditionType.RAIN),
                RoutineCondition.MemberLocation(presence = MemberPresenceTrigger.ARRIVE_HOME)
            ),
            actions = listOf(
                RoutineAction.ControlDevice(deviceId = "d1", deviceName = "Porch Light", powerOn = true, numericValue = 80L),
                RoutineAction.Delay(hours = 0, minutes = 1, seconds = 30),
                RoutineAction.NotifyMembers(message = "Welcome home!"),
                RoutineAction.SpeakOnSpeaker(message = "Lights are on"),
                RoutineAction.ConfirmToRun(promptMessage = "Disarm alarm?"),
                RoutineAction.ChangeLocationMode(mode = HouseholdLocationMode.PRESENT),
                RoutineAction.ChangeSecurityMode(mode = HouseholdSecurityMode.DISARMED)
            )
        )

        val daily = SmartRoutine(
            id = "sr_daily_1",
            name = "Daily Schedule",
            kind = RoutineKind.DAILY,
            enabled = true,
            dailySlots = listOf(
                DailyTimeSlot(
                    hour = 8,
                    minute = 0,
                    actions = listOf(RoutineAction.ChangeLocationMode(mode = HouseholdLocationMode.PRESENT))
                ),
                DailyTimeSlot(
                    hour = 20,
                    minute = 0,
                    actions = listOf(RoutineAction.ChangeSecurityMode(mode = HouseholdSecurityMode.ARMED_STAY))
                )
            )
        )

        LocalRoutineStore.saveRoutines(context, "test_uid", listOf(routine, daily))
        val loaded = LocalRoutineStore.loadRoutines(context, "test_uid")
        assertEquals(2, loaded.size)
        assertEquals(7, loaded[0].actions.size)
        assertEquals("00:01:30", (loaded[0].actions[1] as RoutineAction.Delay).formattedDuration())
        assertEquals(90_000L, (loaded[0].actions[1] as RoutineAction.Delay).totalMillis)

        // Trigger matching checks
        assertNotNull(RoutineTriggerMatcher.matchesTime(loaded[0], 19, 30, 3))
        assertNull(RoutineTriggerMatcher.matchesTime(loaded[0], 19, 30, 7)) // Sunday not in Mon-Fri
        assertTrue(RoutineTriggerMatcher.matchesDeviceChange(loaded[0], "d1", true, 80L))
        assertFalse(RoutineTriggerMatcher.matchesDeviceChange(loaded[0], "d1", false, 0L))
        assertTrue(RoutineTriggerMatcher.matchesLocationMode(loaded[0], HouseholdLocationMode.PRESENT))
        assertTrue(RoutineTriggerMatcher.matchesSecurityMode(loaded[0], HouseholdSecurityMode.DISARMED))
        assertTrue(RoutineTriggerMatcher.matchesWeather(loaded[0], WeatherConditionType.RAIN))
        assertTrue(RoutineTriggerMatcher.matchesMemberPresence(loaded[0], arrivedHome = true))

        // Daily slot trigger check
        val slot8 = RoutineTriggerMatcher.matchesTime(loaded[1], 8, 0, 1)
        assertEquals(1, slot8?.size)
        assertTrue(slot8?.first() is RoutineAction.ChangeLocationMode)
        val slot20 = RoutineTriggerMatcher.matchesTime(loaded[1], 20, 0, 1)
        assertTrue(slot20?.first() is RoutineAction.ChangeSecurityMode)
        assertNull(RoutineTriggerMatcher.matchesTime(loaded[1], 14, 0, 1))
    }

    @Test
    fun `bilingual resources provide English and French SmartThings-matching routine strings`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enConfig = Configuration(baseContext.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val frConfig = Configuration(baseContext.resources.configuration).apply { setLocale(Locale.FRENCH) }
        val enCtx = baseContext.createConfigurationContext(enConfig)
        val frCtx = baseContext.createConfigurationContext(frConfig)

        assertEquals("Create routine", enCtx.getString(R.string.routines_create_title))
        assertEquals("If", enCtx.getString(R.string.routines_section_if))
        assertEquals("Then", enCtx.getString(R.string.routines_section_then))
        assertEquals("Delay", enCtx.getString(R.string.act_delay_title))

        assertEquals("Création d'une routine", frCtx.getString(R.string.routines_create_title))
        assertEquals("Si", frCtx.getString(R.string.routines_section_if))
        assertEquals("Alors", frCtx.getString(R.string.routines_section_then))
        assertEquals("Temporiser", frCtx.getString(R.string.act_delay_title))
        assertEquals("Routine quotidienne", frCtx.getString(R.string.routines_daily_title))
        assertEquals("Présent", frCtx.getString(R.string.mode_location_present))
        assertEquals("Absent", frCtx.getString(R.string.mode_location_away))
        assertEquals("Urgent", frCtx.getString(R.string.mode_location_urgent))
    }

    @Test
    fun `create routine overlay lets user add If condition, Then delay and mode action, and save`() {
        var saved: SmartRoutine? = null
        val sampleDevices = listOf(
            SmartDevice(id = "lamp_1", name = "Living Lamp", room = "Living Room", deviceType = DeviceType.LIGHT.name)
        )

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                CreateRoutineOverlay(
                    devices = sampleDevices,
                    admins = emptyList(),
                    existingRoutines = emptyList(),
                    onCancel = {},
                    onSave = { saved = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("create_routine_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("routine_name_input").performTextInput("Night Lock")

        // Add If -> Manually run
        composeTestRule.onNodeWithTag("add_condition_pill").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("if_opt_manual").performScrollTo().performClick()

        // Add Then -> Delay
        composeTestRule.onNodeWithTag("add_action_pill").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("then_opt_delay").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("delay_s_val").assertIsDisplayed()
        composeTestRule.onNodeWithTag("routine_pill_confirm").performClick()

        // Add Then -> Change Location Mode -> Away
        composeTestRule.onNodeWithTag("add_action_pill").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("then_opt_location_mode").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("loc_mode_AWAY").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("routine_pill_confirm").performClick()

        // Save routine
        composeTestRule.onNodeWithTag("routine_pill_confirm").performClick()

        assertNotNull(saved)
        assertEquals("Night Lock", saved?.name)
        assertEquals(1, saved?.conditions?.size)
        assertEquals(2, saved?.actions?.size)
        assertTrue(saved?.actions?.get(0) is RoutineAction.Delay)
        assertEquals(
            HouseholdLocationMode.AWAY,
            (saved?.actions?.get(1) as RoutineAction.ChangeLocationMode).mode
        )
    }
}
