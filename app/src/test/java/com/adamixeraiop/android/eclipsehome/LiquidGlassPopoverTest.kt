package com.adamixeraiop.android.eclipsehome

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassMenuRow
import com.adamixeraiop.android.eclipsehome.ui.components.LiquidGlassPopover
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.LightEclipsePalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class LiquidGlassPopoverTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun popover_expandedDarkTheme_displaysRowsAndHandlesSelection() {
        var clickedItem: String? = null

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                Box {
                    Button(onClick = {}) { Text("Trigger") }
                    LiquidGlassPopover(
                        expanded = true,
                        onDismissRequest = {},
                        modifier = Modifier.testTag("test_glass_popover")
                    ) {
                        LiquidGlassMenuRow(
                            selected = true,
                            onClick = { clickedItem = "med" },
                            modifier = Modifier.testTag("row_med")
                        ) {
                            Text("Med (Default)")
                        }
                        LiquidGlassMenuRow(
                            selected = false,
                            onClick = { clickedItem = "high" },
                            modifier = Modifier.testTag("row_high")
                        ) {
                            Text("High")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("test_glass_popover").assertIsDisplayed()
        composeTestRule.onNodeWithText("Med (Default)").assertIsDisplayed()
        composeTestRule.onNodeWithText("High").assertIsDisplayed()

        composeTestRule.onNodeWithTag("row_high").performClick()
        assertEquals("high", clickedItem)
    }

    @Test
    fun popover_expandedLightTheme_displaysRowsAndHandlesSelection() {
        var clickedItem: String? = null

        composeTestRule.setContent {
            EclipseHomeTheme(palette = LightEclipsePalette) {
                Box {
                    Button(onClick = {}) { Text("Trigger") }
                    LiquidGlassPopover(
                        expanded = true,
                        onDismissRequest = {},
                        modifier = Modifier.testTag("test_glass_popover_light")
                    ) {
                        LiquidGlassMenuRow(
                            selected = true,
                            onClick = { clickedItem = "carbon" },
                            modifier = Modifier.testTag("row_carbon")
                        ) {
                            Text("Eclipse AI 1 Carbon")
                        }
                        LiquidGlassMenuRow(
                            selected = false,
                            onClick = { clickedItem = "hydrogen" },
                            modifier = Modifier.testTag("row_hydrogen")
                        ) {
                            Text("Eclipse AI 3 Hydrogen")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("test_glass_popover_light").assertIsDisplayed()
        composeTestRule.onNodeWithTag("row_carbon").performClick()
        assertEquals("carbon", clickedItem)
    }

    @Test
    fun popover_collapsed_doesNotDisplayContent() {
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                Box {
                    Button(onClick = {}) { Text("Trigger") }
                    LiquidGlassPopover(
                        expanded = false,
                        onDismissRequest = {},
                        modifier = Modifier.testTag("collapsed_glass_popover")
                    ) {
                        LiquidGlassMenuRow(
                            selected = true,
                            onClick = {}
                        ) {
                            Text("Hidden Option")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("collapsed_glass_popover").assertDoesNotExist()
        composeTestRule.onNodeWithText("Hidden Option").assertDoesNotExist()
    }
}
