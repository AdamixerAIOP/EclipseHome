package com.adamixeraiop.android.eclipsehome

import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory
import com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState
import com.adamixeraiop.android.eclipsehome.ui.components.VoiceCaptureFeedbackPill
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
class MicrophoneFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun mergeDictationIntoDraft_appendsWithoutClobberingExistingText() {
        assertEquals("Turn on the porch light", SafeSpeechRecognizerFactory.mergeDictationIntoDraft("", "Turn on the porch light"))
        assertEquals(
            "Hello there turn on the porch light",
            SafeSpeechRecognizerFactory.mergeDictationIntoDraft("Hello there", "  turn on the porch light  ")
        )
        assertEquals("Keep me", SafeSpeechRecognizerFactory.mergeDictationIntoDraft("Keep me", "   "))
    }

    @Test
    fun errorClassification_rotatesOnProviderFailureAndRetriesOnSilence() {
        assertTrue(SafeSpeechRecognizerFactory.isProviderFailureError(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(SafeSpeechRecognizerFactory.isProviderFailureError(SpeechRecognizer.ERROR_AUDIO))
        assertTrue(SafeSpeechRecognizerFactory.isProviderFailureError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertTrue(SafeSpeechRecognizerFactory.isProviderFailureError(SafeSpeechRecognizerFactory.ERROR_SERVER_DISCONNECTED))
        assertFalse(SafeSpeechRecognizerFactory.isProviderFailureError(SpeechRecognizer.ERROR_NO_MATCH))

        assertTrue(SafeSpeechRecognizerFactory.isRetryableSilenceError(SpeechRecognizer.ERROR_NO_MATCH))
        assertTrue(SafeSpeechRecognizerFactory.isRetryableSilenceError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertFalse(SafeSpeechRecognizerFactory.isRetryableSilenceError(SpeechRecognizer.ERROR_CLIENT))

        assertTrue(SafeSpeechRecognizerFactory.describeError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS).contains("permission", ignoreCase = true))
        assertTrue(SafeSpeechRecognizerFactory.describeError(SpeechRecognizer.ERROR_AUDIO).contains("microphone", ignoreCase = true))
    }

    @Test
    fun buildRecognizeSpeechIntent_setsExpectedExtras() {
        val intent = SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
            prompt = "Speak your command",
            preferPartialResults = true,
            callingPackage = "com.adamixeraiop.android.eclipsehome",
            continuousSilenceHints = true
        )
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals(RecognizerIntent.LANGUAGE_MODEL_FREE_FORM, intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL))
        assertEquals("Speak your command", intent.getStringExtra(RecognizerIntent.EXTRA_PROMPT))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        assertEquals("com.adamixeraiop.android.eclipsehome", intent.getStringExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE))
        assertEquals(1400L, intent.getLongExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 0L))
    }

    @Test
    fun feedbackPill_listening_showsPartialTextAndTriggersStop() {
        var stopped = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                VoiceCaptureFeedbackPill(
                    state = VoiceCaptureState.Listening("turn on bedroom lights"),
                    onStopListening = { stopped = true },
                    onRetryPermission = {},
                    onOpenSettings = {},
                    onOpenSystemDialog = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("voice_capture_feedback_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("turn on bedroom lights").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_pill_stop_button").performClick()
        assertTrue(stopped)
    }

    @Test
    fun feedbackPill_errorWithFallback_triggersSystemVoiceDialog() {
        var openedDialog = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                VoiceCaptureFeedbackPill(
                    state = VoiceCaptureState.Error(
                        message = "Voice service disconnected.",
                        canOpenSystemDialog = true
                    ),
                    onStopListening = {},
                    onRetryPermission = {},
                    onOpenSettings = {},
                    onOpenSystemDialog = { openedDialog = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Voice service disconnected.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_pill_dialog_fallback_button").performClick()
        assertTrue(openedDialog)
    }

    @Test
    fun feedbackPill_permanentDenial_showsSettingsButton() {
        var openedSettings = false
        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                VoiceCaptureFeedbackPill(
                    state = VoiceCaptureState.PermissionDenied(
                        permanentlyDenied = true,
                        message = "Microphone access is blocked."
                    ),
                    onStopListening = {},
                    onRetryPermission = {},
                    onOpenSettings = { openedSettings = true },
                    onOpenSystemDialog = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Microphone access is blocked.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_pill_settings_button").performClick()
        assertTrue(openedSettings)
    }
}
