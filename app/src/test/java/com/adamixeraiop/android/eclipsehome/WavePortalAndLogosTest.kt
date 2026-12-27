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
    fun `all 12 AI models have unique valid logo resources and correct Wave and Portal metadata`() {
        assertEquals(12, EclipseAiModel.entries.size)
        val logoIds = EclipseAiModel.entries.map { it.logoRes }.toSet()
        assertEquals("Every AI model must have a distinct logo drawable", 12, logoIds.size)
        assertTrue(logoIds.all { it != 0 })
        assertEquals(11, EclipseAiModel.availableForBuild(isBetaBuild = true, includeLiveBeta = false).size)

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
    fun `portal wave and light enforce cumulative tier locks with 10K base multiplier caps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EncryptedWalletStore(context)

        // Free tier blocks Portal, Wave, and Light
        val freeState = store.loadForUser("uid_wp_free", "free.wp@example.com", true)
        assertFalse(freeState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertFalse(freeState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertFalse(freeState.canAccessModel(EclipseAiModel.LIGHT_3_5))
        assertEquals(0L, freeState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(0L, freeState.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(0L, freeState.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))
        assertTrue(store.tryReserveTokensForModel(EclipseAiModel.PORTAL_3_9, 100).isFailure)
        assertTrue(store.tryReserveTokensForModel(EclipseAiModel.WAVE_3_7, 100).isFailure)
        assertTrue(store.tryReserveTokensForModel(EclipseAiModel.LIGHT_3_5, 100).isFailure)

        // Upgrade to Lite (2x = 20,000): Portal unlocked, Wave & Light locked
        store.mergeWithCloudWallet(
            cloudCoins = 1000,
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
        assertTrue(liteState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertFalse(liteState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertFalse(liteState.canAccessModel(EclipseAiModel.LIGHT_3_5))
        assertEquals(20_000L, liteState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(0L, liteState.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(0L, liteState.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

        val afterPortalLite = store.tryReserveTokensForModel(EclipseAiModel.PORTAL_3_9, 400).getOrThrow()
        assertEquals(20_000L - 400L, afterPortalLite.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))

        // Upgrade to Essential (3x = 30,000): Portal & Wave unlocked, Light locked
        val essentialState = store.redeemSubscriptionTier(
            com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.ESSENTIAL
        ).getOrThrow()
        assertTrue(essentialState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertTrue(essentialState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertFalse(essentialState.canAccessModel(EclipseAiModel.LIGHT_3_5))
        assertEquals(30_000L, essentialState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(30_000L, essentialState.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(0L, essentialState.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

        val afterWave = store.tryReserveTokensForModel(EclipseAiModel.WAVE_3_7, 750).getOrThrow()
        assertEquals(30_000L - 750L, afterWave.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(30_000L, afterWave.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))

        val afterRefund = store.refundReservedTokensForModel(EclipseAiModel.WAVE_3_7, 250)
        assertEquals(30_000L - 500L, afterRefund.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))

        // Upgrade to Pro (5x = 50,000): Portal, Wave, and Light all unlocked with reset usage
        val proState = store.redeemSubscriptionTier(
            com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.PRO
        ).getOrThrow()
        assertTrue(proState.canAccessModel(EclipseAiModel.PORTAL_3_9))
        assertTrue(proState.canAccessModel(EclipseAiModel.WAVE_3_7))
        assertTrue(proState.canAccessModel(EclipseAiModel.LIGHT_3_5))
        assertEquals(50_000L, proState.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertEquals(50_000L, proState.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertEquals(50_000L, proState.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))

        // Full Premium owner has unlimited access
        val owner = store.loadForUser("uid_wp_owner", EclipsePlanLimits.OWNER_LIFETIME_EMAIL, true)
        assertNull(owner.effectiveRemainingFor(EclipseAiModel.WAVE_3_7))
        assertNull(owner.effectiveRemainingFor(EclipseAiModel.PORTAL_3_9))
        assertNull(owner.effectiveRemainingFor(EclipseAiModel.LIGHT_3_5))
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
