package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.AppLanguageManager
import com.adamixeraiop.android.eclipsehome.core.AppLanguageUiState
import com.adamixeraiop.android.eclipsehome.core.GoogleTranslateLanguages
import com.adamixeraiop.android.eclipsehome.core.LocalAppLanguageManager
import com.adamixeraiop.android.eclipsehome.core.LocalAppLanguageState
import com.adamixeraiop.android.eclipsehome.core.TranslationPhase
import com.adamixeraiop.android.eclipsehome.core.shouldTranslateUiString
import com.adamixeraiop.android.eclipsehome.ui.components.AppTranslationProgressPill
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text as LocalizedText
import com.adamixeraiop.android.eclipsehome.ui.screens.whatsNewAndTutorialSeedStrings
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
class FullAppTranslationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `smart filter skips numbers metrics emails urls paths and short format tokens while allowing UI and room labels`() {
        assertTrue(shouldTranslateUiString("Living Room"))
        assertTrue(shouldTranslateUiString("Smart Thermostats"))
        assertTrue(shouldTranslateUiString("Welcome to EclipseHome"))
        assertTrue(shouldTranslateUiString("What's New in EclipseHome"))
        assertTrue(shouldTranslateUiString("Kitchen Lamp"))

        assertFalse(shouldTranslateUiString(""))
        assertFalse(shouldTranslateUiString("1.1.1"))
        assertFalse(shouldTranslateUiString("v1.1.1"))
        assertFalse(shouldTranslateUiString("24°C"))
        assertFalse(shouldTranslateUiString("85%"))
        assertFalse(shouldTranslateUiString("×5"))
        assertFalse(shouldTranslateUiString("12:30 PM"))
        assertFalse(shouldTranslateUiString("user@example.com"))
        assertFalse(shouldTranslateUiString("https://example.com/path"))
        assertFalse(shouldTranslateUiString("192.168.1.1"))
        assertFalse(shouldTranslateUiString("APK"))
        assertFalse(shouldTranslateUiString("PDF"))
        assertFalse(shouldTranslateUiString("/sdcard/Download/app.apk"))
    }

    @Test
    fun `priority screen queue always drains ahead of background queue and promotes seeded strings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_full_app_lang_queue", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val manager = AppLanguageManager.createForTesting(prefs, autoPumpEnabled = false)
        val seeds = whatsNewAndTutorialSeedStrings()
        assertTrue(seeds.any { it.contains("All 240+ Google Translate Languages") })
        assertTrue(seeds.any { it.contains("Welcome to EclipseHome") })

        manager.seedBackgroundStrings(seeds)
        manager.selectLanguage("fr")

        val (_, bgAfterSelect) = manager.queueSnapshotForTesting()
        assertTrue(bgAfterSelect.contains("Welcome to EclipseHome"))

        // Request a visible room label and promote an already-seeded string to priority
        manager.requestTranslation("My Cozy Patio Lamp")
        manager.requestTranslation("Welcome to EclipseHome")

        val (priority, bgAfterPromote) = manager.queueSnapshotForTesting()
        assertEquals(listOf("My Cozy Patio Lamp", "Welcome to EclipseHome"), priority)
        assertFalse(bgAfterPromote.contains("Welcome to EclipseHome"))

        val (phase, batch) = manager.takeNextBatchForTesting(maxBatchSize = 10)
        assertEquals(TranslationPhase.TRANSLATING_SCREEN, phase)
        assertEquals(listOf("My Cozy Patio Lamp", "Welcome to EclipseHome"), batch)

        val (bgPhase, bgBatch) = manager.takeNextBatchForTesting(maxBatchSize = 5)
        assertEquals(TranslationPhase.TRANSLATING_BACKGROUND, bgPhase)
        assertEquals(5, bgBatch.size)
    }

    @Test
    fun `localized Text translates cached phrases ignores English and does not re-queue already translated outputs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_localized_text_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putString(
                "ui_cache_fr",
                """{"Living Room":"Salon","Welcome to EclipseHome":"Bienvenue dans EclipseHome"}"""
            )
            .commit()

        val manager = AppLanguageManager.createForTesting(prefs, autoPumpEnabled = false)
        manager.selectLanguage("fr")

        val state = manager.state.value.copy(
            phase = TranslationPhase.TRANSLATING_SCREEN,
            pendingCount = 2,
            isTranslating = true
        )

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                CompositionLocalProvider(
                    LocalAppLanguageState provides state,
                    LocalAppLanguageManager provides manager
                ) {
                    LocalizedText("Living Room")
                    LocalizedText("Welcome to EclipseHome")
                    LocalizedText("Custom Garage Opener")
                    AppTranslationProgressPill(state = state)
                }
            }
        }

        composeTestRule.onNodeWithText("Salon").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bienvenue dans EclipseHome").assertIsDisplayed()
        composeTestRule.onNodeWithText("Custom Garage Opener").assertIsDisplayed()
        composeTestRule.onNodeWithTag("translation_progress_pill").assertIsDisplayed()

        val (priority, _) = manager.queueSnapshotForTesting()
        assertTrue(priority.contains("Custom Garage Opener"))

        // Already-translated values must never be re-queued as English keys
        manager.requestTranslation("Salon")
        val (priorityAfter, _) = manager.queueSnapshotForTesting()
        assertFalse(priorityAfter.contains("Salon"))
    }
}
