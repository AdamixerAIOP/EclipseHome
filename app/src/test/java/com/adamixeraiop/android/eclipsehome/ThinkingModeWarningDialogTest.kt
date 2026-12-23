package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.AppExperiencePrefsStore
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel
import com.adamixeraiop.android.eclipsehome.ui.components.ThinkingModeWarningDialog
import com.adamixeraiop.android.eclipsehome.ui.components.shouldShowThinkingWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ThinkingModeWarningDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun shouldShowThinkingWarning_skipsCarbonAndLowerLevelsAndAlreadySelected() {
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.MIN, EclipseThinkingLevel.MED, EclipseAiModel.RADIUM, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.MED, EclipseThinkingLevel.HIGH, EclipseAiModel.RADIUM, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.HIGH, EclipseThinkingLevel.MED, EclipseAiModel.RADIUM, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.MAX, EclipseThinkingLevel.MED, EclipseAiModel.CARBON, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.ULTRA, EclipseThinkingLevel.MED, EclipseAiModel.CARBON, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.MAX, EclipseThinkingLevel.MAX, EclipseAiModel.RADIUM, false))
        assertFalse(shouldShowThinkingWarning(EclipseThinkingLevel.MAX, EclipseThinkingLevel.MED, EclipseAiModel.RADIUM, true))

        assertTrue(shouldShowThinkingWarning(EclipseThinkingLevel.MAX, EclipseThinkingLevel.MED, EclipseAiModel.RADIUM, false))
        assertTrue(shouldShowThinkingWarning(EclipseThinkingLevel.ULTRA, EclipseThinkingLevel.MED, EclipseAiModel.HYDROGEN, false))
    }

    @Test
    fun prefsStore_persistsMaxAndUltraDismissalIndependently() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("thinking_warning_test_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = AppExperiencePrefsStore(prefs)

        assertFalse(store.isThinkingWarningDismissed(EclipseThinkingLevel.MAX))
        assertFalse(store.isThinkingWarningDismissed(EclipseThinkingLevel.ULTRA))

        store.setThinkingWarningDismissed(EclipseThinkingLevel.MAX, true)
        assertTrue(store.isThinkingWarningDismissed(EclipseThinkingLevel.MAX))
        assertFalse(store.isThinkingWarningDismissed(EclipseThinkingLevel.ULTRA))

        store.setThinkingWarningDismissed(EclipseThinkingLevel.ULTRA, true)
        assertTrue(store.isThinkingWarningDismissed(EclipseThinkingLevel.ULTRA))
    }

    @Test
    fun maxDialog_displaysAmberContentAndReturnsCheckboxAndCancel() {
        var canceled = false
        var confirmedFlag: Boolean? = null

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                ThinkingModeWarningDialog(
                    level = EclipseThinkingLevel.MAX,
                    onCancel = { canceled = true },
                    onConfirm = { confirmedFlag = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("thinking_warning_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("×3 TOKENS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Entering Max Mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("×3").assertIsDisplayed()
        composeTestRule.onNodeWithText("Enable Max (3× tokens)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("thinking_warning_dont_show_checkbox").performClick()
        composeTestRule.onNodeWithTag("thinking_warning_enable_button").performClick()
        assertEquals(true, confirmedFlag)

        composeTestRule.onNodeWithTag("thinking_warning_cancel_button").performClick()
        assertTrue(canceled)
    }

    @Test
    fun ultraDialog_displaysCrimsonContentAndConfirmsWithoutCheckboxByDefault() {
        var confirmedFlag: Boolean? = null

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                ThinkingModeWarningDialog(
                    level = EclipseThinkingLevel.ULTRA,
                    onCancel = {},
                    onConfirm = { confirmedFlag = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("thinking_warning_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("×5 TOKENS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Entering Ultra Mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("×5").assertIsDisplayed()
        composeTestRule.onNodeWithText("5× TOKEN MULTIPLIER").assertIsDisplayed()
        composeTestRule.onNodeWithText("Enable Ultra (5× tokens)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("thinking_warning_enable_button").performClick()
        assertEquals(false, confirmedFlag)
    }
}
