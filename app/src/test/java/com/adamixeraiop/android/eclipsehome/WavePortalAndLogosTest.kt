package com.adamixeraiop.android.eclipsehome

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumCreationMode
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.ui.screens.AiModelLogoAvatar
import com.adamixeraiop.android.eclipsehome.ui.screens.PortalVisualStudioDeck
import com.adamixeraiop.android.eclipsehome.ui.screens.WaveAudioStudioDeck
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WavePortalAndLogosTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all 9 AI models have unique valid logo resources and correct Wave and Portal metadata`() {
        assertEquals(9, EclipseAiModel.entries.size)
        val logoIds = EclipseAiModel.entries.map { it.logoRes }.toSet()
        assertEquals("Every AI model must have a distinct logo drawable", 9, logoIds.size)
        assertTrue(logoIds.all { it != 0 })

        assertEquals(EclipseTier.PREMIUM_LITE, EclipseAiModel.WAVE_3_7.minimumTier)
        assertEquals("", EclipseAiModel.WAVE_3_7.displayEngineBadge)
        assertEquals("gemini-4-hydrogen", EclipseAiModel.WAVE_3_7.backendModelName)
        assertTrue(EclipseAiModel.WAVE_3_7.isCreativeLiteModel)

        assertEquals(EclipseTier.PREMIUM_LITE, EclipseAiModel.PORTAL_3_9.minimumTier)
        assertEquals("", EclipseAiModel.PORTAL_3_9.displayEngineBadge)
        assertEquals("gemini-4-hydrogen", EclipseAiModel.PORTAL_3_9.backendModelName)
        assertTrue(EclipseAiModel.PORTAL_3_9.isCreativeLiteModel)
    }

    @Test
    fun `wave and portal have independent 1M Lite caps and unlimited Full Premium`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(context)

        // Free tier blocks both
        val freeState = store.loadForUser("uid_wp_free", "free.wp@example.com", true)
        assertFalse(freeState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertFalse(freeState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertTrue(store.tryReserveTokensForModel(EclipseAiModel.WAVE_3_7, 100).isFailure)
        assertTrue(store.tryReserveTokensForModel(EclipseAiModel.PORTAL_3_9, 100).isFailure)

        // Upgrade to Premium-Lite
        store.mergeWithCloudWallet(
            cloudCoins = 300,
            cloudStreakDays = 0,
            cloudLastStreakEpochDay = 0L,
            cloudGoogleBonusClaimed = true,
            cloudPremiumLiteUnlocked = false,
            cloudPremiumUnlocked = false,
            cloudLifetimeOwner = false,
            cloudFreeTokensRemaining = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
            cloudLastRefillEpochMs = System.currentTimeMillis(),
            cloudServerTimestampMs = System.currentTimeMillis()
        )
        val liteState = store.redeemPremiumLiteWithCoins().getOrThrow()
        assertTrue(liteState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertTrue(liteState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertEquals(EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP, liteState.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP, liteState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))

        val afterWave = store.tryReserveTokensForModel(EclipseAiModel.WAVE_3_7, 750).getOrThrow()
        assertEquals(EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP - 750L, afterWave.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP, afterWave.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP, afterWave.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

        val afterPortal = store.tryReserveTokensForModel(EclipseAiModel.PORTAL_3_9, 400).getOrThrow()
        assertEquals(EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP - 400L, afterPortal.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP - 750L, afterPortal.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))

        val afterRefund = store.refundReservedTokensForModel(EclipseAiModel.WAVE_3_7, 250)
        assertEquals(EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP - 500L, afterRefund.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))

        // Full Premium owner has unlimited access
        val owner = store.loadForUser("uid_wp_owner", EclipsePlanLimits.OWNER_LIFETIME_EMAIL, true)
        assertNull(owner.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertNull(owner.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
    }

    @Test
    fun `legacy create image and music modes are removed and skills map cleanly`() {
        val modeNames = UraniumCreationMode.entries.map { it.name }.toSet()
        assertFalse("IMAGE_OR_LOGO must be removed", modeNames.contains("IMAGE_OR_LOGO"))
        assertFalse("MUSIC must be removed", modeNames.contains("MUSIC"))
        assertEquals(
            setOf("AUTO_CHAT", "DEEP_RESEARCH", "GUIDED_LEARNING", "AI_SVG", "VEO_VIDEO", "LYRIA_MUSIC", "FILE_STUDIO"),
            modeNames
        )

        assertEquals(AiSkill.WAVE_AUDIO_STUDIO, AiSkill.fromId("music_gen"))
        assertEquals(AiSkill.PORTAL_VISUAL_STUDIO, AiSkill.fromId("image_logo_gen"))
        assertEquals(AiSkill.WAVE_AUDIO_STUDIO, AiSkill.fromId("wave_audio_studio"))
        assertEquals(AiSkill.PORTAL_VISUAL_STUDIO, AiSkill.fromId("portal_visual_studio"))
    }

    @Test
    fun `wave and portal studio decks and all 8 model logos render cleanly`() {
        var pickedAudio = false
        var launchedCamera = false
        composeTestRule.setContent {
            EclipseHomeTheme {
                Row {
                    EclipseAiModel.entries.forEach { model ->
                        AiModelLogoAvatar(model = model)
                    }
                }
                WaveAudioStudioDeck(
                    onPickAudioFile = { pickedAudio = true },
                    onAttachRecordedAudio = { _, _ -> },
                    onUsePrompt = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("wave_studio_deck").assertIsDisplayed()
        composeTestRule.onNodeWithText("Audio & music editing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wave_record_btn").assertIsEnabled()
        composeTestRule.onNodeWithTag("wave_pick_audio_btn").performClick()
        assertTrue(pickedAudio)
    }

    @Test
    fun `portal studio deck exposes camera photo picker and edit actions`() {
        var cameraClicked = false
        var pickerClicked = false
        composeTestRule.setContent {
            EclipseHomeTheme {
                PortalVisualStudioDeck(
                    attachments = emptyList(),
                    onLaunchCamera = { cameraClicked = true },
                    onPickPhoto = { pickerClicked = true },
                    onAttachEditedBitmap = { _, _ -> },
                    onUsePrompt = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("portal_studio_deck").assertIsDisplayed()
        composeTestRule.onNodeWithText("Create AI SVG art, camera coach & edit").assertIsDisplayed()
        composeTestRule.onNodeWithTag("portal_camera_btn").performClick()
        composeTestRule.onNodeWithTag("portal_pick_photo_btn").performClick()
        composeTestRule.onNodeWithTag("portal_edit_photo_btn").assertIsEnabled()
        assertTrue(cameraClicked)
        assertTrue(pickerClicked)
    }
}
