package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.AppLanguageManager
import com.adamixeraiop.android.eclipsehome.core.AppLanguageUiState
import com.adamixeraiop.android.eclipsehome.core.GoogleTranslateLanguages
import com.adamixeraiop.android.eclipsehome.ui.components.AppLanguagePickerDialog
import com.adamixeraiop.android.eclipsehome.ui.components.AppLanguageSettingsCard
import com.adamixeraiop.android.eclipsehome.ui.screens.WHATS_NEW_HIGHLIGHTS
import com.adamixeraiop.android.eclipsehome.ui.screens.WhatsNewDialog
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
class AppLanguageAndWhatsNewTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `catalog contains 240 plus unique Google Translate languages with accurate RTL detection`() {
        assertTrue(
            "Expected at least 240 languages, found ${GoogleTranslateLanguages.ALL.size}",
            GoogleTranslateLanguages.ALL.size >= 240
        )

        val uniqueCodes = GoogleTranslateLanguages.ALL.map { it.code.lowercase() }.toSet()
        assertEquals(
            "All language codes must be unique case-insensitively",
            GoogleTranslateLanguages.ALL.size,
            uniqueCodes.size
        )

        assertTrue(GoogleTranslateLanguages.isRtlCode("ar"))
        assertTrue(GoogleTranslateLanguages.isRtlCode("he"))
        assertTrue(GoogleTranslateLanguages.isRtlCode("fa"))
        assertTrue(GoogleTranslateLanguages.isRtlCode("ur"))
        assertFalse(GoogleTranslateLanguages.isRtlCode("en"))
        assertFalse(GoogleTranslateLanguages.isRtlCode("fr"))
        assertFalse(GoogleTranslateLanguages.isRtlCode("ja"))
    }

    @Test
    fun `language search matches English name native name and ISO code`() {
        val byEnglish = GoogleTranslateLanguages.search("Arabic")
        assertTrue(byEnglish.any { it.code == "ar" })

        val byNative = GoogleTranslateLanguages.search("العربية")
        assertTrue(byNative.any { it.code == "ar" })

        val byCode = GoogleTranslateLanguages.search("ja")
        assertTrue(byCode.any { it.englishName.equals("Japanese", ignoreCase = true) })
    }

    @Test
    fun `language manager parses indexed JSON translations persists selection and falls back to English`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_app_lang_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val manager = AppLanguageManager.createForTesting(prefs)
        val keys = listOf("Home", "Devices", "Settings")
        val parsed = manager.parseIndexedTranslations(
            """{"items":[{"id":0,"text":"Accueil"},{"id":2,"text":"Paramètres"},{"id":99,"text":"Ignore"}]}""",
            keys
        )

        assertEquals("Accueil", parsed["Home"])
        assertEquals("Paramètres", parsed["Settings"])
        assertFalse(parsed.containsKey("Devices"))

        val french = GoogleTranslateLanguages.findByCode("fr")
        val uiState = AppLanguageUiState(language = french, translations = parsed)
        assertEquals("Accueil", uiState.tr("Home"))
        assertEquals("Devices", uiState.tr("Devices"))

        manager.selectLanguage("en")
        assertEquals("en", manager.state.value.language.code)
        assertFalse(manager.state.value.isRtl)
        assertEquals("Home", manager.state.value.tr("Home"))
    }

    @Test
    fun `app version is 1_1_1 build 4 and whats new displays every post-1_1 highlight`() {
        assertEquals("1.1.1", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)
        assertEquals(8, WHATS_NEW_HIGHLIGHTS.size)

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                WhatsNewDialog(
                    versionName = BuildConfig.VERSION_NAME,
                    onStartTutorial = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("whats_new_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("VERSION 1.1.1").assertIsDisplayed()
        composeTestRule.onNodeWithText("All 240+ Google Translate Languages").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Microphone & Voice Input Fix").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Max (×3) & Ultra (×5) Thinking Warnings").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Liquid-Glass AI Popovers").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Quota Limit Reached Alert").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Per-Model Token Quotas & 24h/8h Resets").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Eclipse AI 4.5 H.P.S & 30-Min Malware Guard").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Default & Plan Modes + Chat UI Redesign").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `language settings card and picker dialog filter languages and invoke selection callback`() {
        var openedPicker = false
        var selectedCode: String? = null
        val english = GoogleTranslateLanguages.findByCode("en")
        val state = AppLanguageUiState(language = english, cachedLanguageCodes = setOf("ar"))
        val showPicker = androidx.compose.runtime.mutableStateOf(false)

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                AppLanguageSettingsCard(
                    state = state,
                    onOpenPicker = {
                        openedPicker = true
                        showPicker.value = true
                    },
                    onRetry = {}
                )
                if (showPicker.value) {
                    AppLanguagePickerDialog(
                        state = state,
                        onSelectLanguage = { selectedCode = it.code },
                        onDismiss = { showPicker.value = false }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("settings_language_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_language_change_button").assertIsDisplayed().performClick()
        assertTrue(openedPicker)

        composeTestRule.onNodeWithTag("language_picker_search_input").performTextReplacement("Arabic")
        composeTestRule.onNodeWithTag("lang_option_ar").assertIsDisplayed().performClick()
        assertEquals("ar", selectedCode)
    }
}
