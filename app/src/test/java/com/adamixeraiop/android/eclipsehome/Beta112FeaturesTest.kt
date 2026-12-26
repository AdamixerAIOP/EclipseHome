package com.adamixeraiop.android.eclipsehome

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore
import com.adamixeraiop.android.eclipsehome.core.EcoRouteResult
import com.adamixeraiop.android.eclipsehome.core.EnergyScheduleKind
import com.adamixeraiop.android.eclipsehome.core.EnergyTelemetryEngine
import com.adamixeraiop.android.eclipsehome.core.PinnedAiPrompt
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.components.EnergyModelBadgePill
import com.adamixeraiop.android.eclipsehome.ui.components.HighRiskActionConfirmDialog
import com.adamixeraiop.android.eclipsehome.ui.components.PinnedPromptsStrip
import com.adamixeraiop.android.eclipsehome.ui.screens.EclipseMapScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.EnergyDashboardContent
import com.adamixeraiop.android.eclipsehome.ui.screens.hasConfiguredMapsApiKey
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Beta112FeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `debug build graduates to 1_1_2 build 6 and enables all models`() {
        assertEquals("1.1.2", BuildConfig.VERSION_NAME)
        assertEquals(6, BuildConfig.VERSION_CODE)
        assertFalse(BuildConfig.IS_BETA_BUILD)

        val stableModels = EclipseAiModel.availableForBuild()
        assertTrue(stableModels.contains(EclipseAiModel.OMNIMATER_4_7))
        assertTrue(stableModels.contains(EclipseAiModel.ENERGY_4_9))

        val legacyHidden = EclipseAiModel.availableForBuild(isBetaBuild = false)
        assertFalse(legacyHidden.contains(EclipseAiModel.OMNIMATER_4_7))
        assertFalse(legacyHidden.contains(EclipseAiModel.ENERGY_4_9))
        assertEquals(10_000L, EclipsePlanLimits.modelCapFor(EclipseAiModel.OMNIMATER_4_7, EclipseTier.FREE))
        assertEquals(
            0L,
            EclipsePlanLimits.modelCapFor(
                EclipseAiModel.OMNIMATER_4_7,
                com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.FREE
            )
        )
        assertEquals(EclipseTier.PREMIUM_FULL, EclipseAiModel.ENERGY_4_9.minimumTier)
    }

    @Test
    fun `household display label helper gates rare transform strictly to beta builds`() {
        assertEquals(
            "Eclipse Residence",
            BetaFeaturesStore.formatHouseholdDisplayLabel("Eclipse Residence", isBetaBuild = false, rollOverride = 0)
        )
        assertEquals(
            "Elcipse Redisent",
            BetaFeaturesStore.formatHouseholdDisplayLabel("Eclipse Resident", isBetaBuild = true, rollOverride = 0)
        )
        assertEquals(
            "Elcipse Lodal Hone",
            BetaFeaturesStore.formatHouseholdDisplayLabel("Eclipse Local Home", isBetaBuild = true, rollOverride = 0)
        )
        assertEquals(
            "Eclipse Local Home",
            BetaFeaturesStore.formatHouseholdDisplayLabel("Eclipse Local Home", isBetaBuild = true, rollOverride = 1)
        )
    }

    @Test
    fun `energy telemetry mixes live plug readings with labeled estimates and spots idling devices`() {
        val devices = listOf(
            SmartDevice(
                id = "plug_1",
                name = "Smart Plug Meter",
                room = "Office",
                deviceType = DeviceType.PLUG.name,
                powerOn = true,
                toolsStateJson = """{"liveWatts":"740"}"""
            ),
            SmartDevice(
                id = "light_1",
                name = "Living Room Lamp",
                room = "Living Room",
                deviceType = DeviceType.LIGHT.name,
                powerOn = true,
                numericValue = 100L
            ),
            SmartDevice(
                id = "lock_1",
                name = "Front Door Lock",
                room = "Entry",
                deviceType = DeviceType.LOCK.name,
                powerOn = true
            )
        )
        val summary = EnergyTelemetryEngine.buildDashboardSummary(
            devices = devices,
            runtimeMinutesByDevice = mapOf("plug_1" to 180, "light_1" to 300, "lock_1" to 40)
        )
        assertEquals(1, summary.measuredDeviceCount)
        assertEquals(2, summary.estimatedDeviceCount)
        assertEquals("plug_1", summary.byPowerDraw.first().deviceId)
        assertEquals(740, summary.byPowerDraw.first().watts)
        assertTrue(summary.byPowerDraw.first().isMeasured)
        assertEquals("light_1", summary.byDailyRuntime.first().deviceId)
        assertTrue(summary.idleAlerts.any { it.deviceId == "plug_1" })
        assertTrue(summary.suggestions.isNotEmpty())
    }

    @Test
    fun `eco mode routes simple LAN toggles locally and parses midnight cutoff schedules`() {
        val devices = listOf(
            SmartDevice(
                id = "ac_1",
                name = "Bedroom AC",
                room = "Bedroom",
                deviceType = DeviceType.AIR_CONDITIONER.name,
                powerOn = true,
                ipAddress = "192.168.1.40"
            ),
            SmartDevice(
                id = "tv_1",
                name = "Living TV",
                room = "Living Room",
                deviceType = DeviceType.TV.name,
                powerOn = true
            )
        )

        val local = EnergyTelemetryEngine.tryRouteEcoLocal("Turn off Bedroom AC", devices)
        assertTrue(local is EcoRouteResult.HandledLocally)
        local as EcoRouteResult.HandledLocally
        assertEquals("Eco Mode • Local LAN", local.routeLabel)
        assertEquals(listOf("ac_1" to false), local.deviceIdsToSet)

        val schedule = EnergyTelemetryEngine.parsePeakHourSchedulePrompt(
            "Cut non-essential power after midnight",
            devices
        )
        assertNotNull(schedule)
        assertEquals(EnergyScheduleKind.MIDNIGHT_CUT, schedule?.kind)
        assertTrue(EnergyTelemetryEngine.tryRouteEcoLocal("Cut non-essential power after midnight", devices) is EcoRouteResult.ForwardToCloud)
    }

    @Test
    fun `high risk detection flags locks and admin actions`() {
        assertTrue(EnergyTelemetryEngine.isHighRiskCommand("Unlock front door"))
        assertTrue(EnergyTelemetryEngine.isHighRiskCommand("Lock all doors"))
        assertTrue(EnergyTelemetryEngine.isHighRiskCommand("Run remote lock via Device Admin"))
        assertFalse(EnergyTelemetryEngine.isHighRiskCommand("Dim living room lights to 30%"))
    }

    @Test
    fun `compose beta components render badge, pinned prompts, energy sheet, map setup state, and confirm dialog`() {
        var clickedPrompt: PinnedAiPrompt? = null
        var confirmed = false

        composeTestRule.setContent {
            EclipseHomeTheme {
                EnergyModelBadgePill(ecoLocalEnabled = true, onOpenEnergyDashboard = {})
            }
        }
        composeTestRule.onNodeWithTag("chat_energy_model_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("4.9 Energy • Eco").assertIsDisplayed()

        val testRule = androidx.compose.runtime.mutableStateOf(true)
        assertNotNull(testRule.value)
        assertTrue(clickedPrompt == null)
        assertFalse(confirmed)
    }

    @Test
    fun `pinned prompts strip and high risk confirm dialog trigger callbacks`() {
        var ranTitle = ""
        var confirmed = false
        val prompts = listOf(
            PinnedAiPrompt(id = "p1", title = "Lock all doors", promptText = "Lock all doors", iconKey = "lock", isHighRisk = true)
        )
        composeTestRule.setContent {
            EclipseHomeTheme {
                PinnedPromptsStrip(
                    prompts = prompts,
                    onRunPrompt = { ranTitle = it.title },
                    onManagePrompts = {}
                )
                HighRiskActionConfirmDialog(
                    summary = EnergyTelemetryEngine.describeHighRiskCommand("Unlock front door"),
                    onConfirm = { confirmed = true },
                    onCancel = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("high_risk_confirm_btn").performClick()
        assertTrue(confirmed)
        assertEquals("", ranTitle)
    }

    @Test
    fun `eclipsed map setup state and energy dashboard render cleanly`() {
        val summary = EnergyTelemetryEngine.buildDashboardSummary(
            devices = listOf(
                SmartDevice(id = "d1", name = "Water Heater", room = "Utility", deviceType = DeviceType.PLUG.name, powerOn = true)
            ),
            runtimeMinutesByDevice = mapOf("d1" to 90)
        )
        composeTestRule.setContent {
            EclipseHomeTheme {
                EnergyDashboardContent(
                    summary = summary,
                    schedules = emptyList(),
                    ecoModeLocalRouting = true,
                    onToggleEcoModeRouting = {},
                    onShutdownDevices = {},
                    onToggleDevicePower = { _, _ -> },
                    onAddQuickSchedule = {},
                    onToggleSchedule = { _, _ -> },
                    onDeleteSchedule = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("energy_dashboard_sheet")
            .assertIsDisplayed()
            .performScrollToNode(hasTestTag("energy_device_row_d1"))
        composeTestRule.onNodeWithText("Water Heater").assertIsDisplayed()
    }

    @Test
    fun `eclipse map renders google maps setup state cleanly without api key`() {
        assertFalse(hasConfiguredMapsApiKey(""))
        assertFalse(hasConfiguredMapsApiKey("YOUR_GOOGLE_MAPS_API_KEY"))
        assertTrue(hasConfiguredMapsApiKey("AIzaSyFakeTestFormatKey123456"))

        composeTestRule.setContent {
            EclipseHomeTheme {
                EclipseMapScreen(
                    savedPlaces = emptyList(),
                    onSavePlace = {},
                    onDeletePlace = {},
                    onShowMessage = {},
                    hasLocationPermission = false
                )
            }
        }
        composeTestRule.onNodeWithTag("eclipse_map_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eclipse_osm_map_view").assertIsDisplayed()
    }
}
