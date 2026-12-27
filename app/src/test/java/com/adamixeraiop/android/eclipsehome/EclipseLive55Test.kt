package com.adamixeraiop.android.eclipsehome

import com.adamixeraiop.android.eclipsehome.core.EclipseLive55State
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveAudioCodec
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EclipseLive55Test {

    @Test
    fun `LIVE_5_5 metadata and requested Gemini audio model IDs match specification`() {
        val model = EclipseAiModel.LIVE_5_5
        assertEquals("live_5_5", model.id)
        assertEquals("Eclipse AI 5.5 Live", model.displayName)
        assertEquals("gemini-live-1", model.backendModelName)
        assertEquals("gemini-live-1", EclipsePlanLimits.LIVE_5_5_REASONING_MODEL)
        assertEquals("gemini-3.8-flash-tts", EclipsePlanLimits.LIVE_5_5_TTS_MODEL)
        assertEquals("gemini-transcribe-live-1", EclipsePlanLimits.LIVE_5_5_TRANSCRIBE_MODEL)
        assertEquals(EclipseTier.PREMIUM_FULL, model.minimumTier)
        assertEquals(R.drawable.img_ai_logo_live, model.logoRes)
        assertTrue(model.isLiveBetaVariantOnly)
    }

    @Test
    fun `LIVE_5_5 is hidden on stable 1_1_2 and visible on 1_1_3-Beta without hiding graduated models`() {
        val stableModels = EclipseAiModel.availableForBuild(isBetaBuild = true, includeLiveBeta = false)
        assertFalse(stableModels.contains(EclipseAiModel.LIVE_5_5))
        assertTrue(stableModels.contains(EclipseAiModel.OMNIMATER_4_7))
        assertTrue(stableModels.contains(EclipseAiModel.ENERGY_4_9))
        assertEquals(11, stableModels.size)

        val betaModels = EclipseAiModel.availableForBuild(isBetaBuild = true, includeLiveBeta = true)
        assertTrue(betaModels.contains(EclipseAiModel.LIVE_5_5))
        assertEquals(12, betaModels.size)
    }

    @Test
    fun `LIVE_5_5 is strictly Ultra-only with unlimited quota and preselects ULTRA tier`() {
        assertEquals(
            EclipseSubscriptionTier.ULTRA,
            EclipsePlanLimits.betaMinimumSubscriptionTierFor(EclipseAiModel.LIVE_5_5)
        )

        val nonUltraTiers = EclipseSubscriptionTier.entries.filter { it != EclipseSubscriptionTier.ULTRA }
        for (tier in nonUltraTiers) {
            assertFalse(
                "Expected ${tier.id} to be denied LIVE_5_5",
                EclipsePlanLimits.canAccessModel(EclipseAiModel.LIVE_5_5, tier, isBetaBuild = true)
            )
            assertEquals(
                "Expected ${tier.id} cap to be 0 for LIVE_5_5",
                0L,
                EclipsePlanLimits.modelCapFor(EclipseAiModel.LIVE_5_5, tier, isBetaBuild = true)
            )
        }

        assertTrue(
            EclipsePlanLimits.canAccessModel(
                EclipseAiModel.LIVE_5_5,
                EclipseSubscriptionTier.ULTRA,
                isBetaBuild = true
            )
        )
        assertNull(
            EclipsePlanLimits.modelCapFor(
                EclipseAiModel.LIVE_5_5,
                EclipseSubscriptionTier.ULTRA,
                isBetaBuild = true
            )
        )
        assertNull(EclipsePlanLimits.modelCapFor(EclipseAiModel.LIVE_5_5, EclipseTier.PREMIUM_FULL))
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.LIVE_5_5, EclipseTier.PREMIUM_LITE))
        assertEquals(0L, EclipsePlanLimits.modelCapFor(EclipseAiModel.LIVE_5_5, EclipseTier.FREE))
    }

    @Test
    fun `audio codec handles WAV roundtrip sample rate parsing and RMS amplitude`() {
        assertEquals(24_000, EclipseLiveAudioCodec.parseSampleRate("audio/pcm;rate=24000"))
        assertEquals(16_000, EclipseLiveAudioCodec.parseSampleRate("audio/L16; rate=16000"))
        assertEquals(24_000, EclipseLiveAudioCodec.parseSampleRate("audio/wav"))

        val pcm = byteArrayOf(0x00, 0x20, 0x00, 0x20, 0x00, -0x20, 0x00, -0x20)
        val amp = EclipseLiveAudioCodec.computePcm16Amplitude(pcm)
        assertTrue("Expected positive amplitude for non-zero PCM, got $amp", amp > 0f)
        assertEquals(0f, EclipseLiveAudioCodec.computePcm16Amplitude(ByteArray(16)))

        val wav = EclipseLiveAudioCodec.pcm16ToWav(pcm, sampleRateHz = 16_000)
        assertEquals(44 + pcm.size, wav.size)
        val (extractedPcm, extractedRate) = EclipseLiveAudioCodec.extractPcmAndRate(wav, "audio/wav")
        assertEquals(16_000, extractedRate)
        assertEquals(pcm.size, extractedPcm.size)
        assertEquals(pcm.toList(), extractedPcm.toList())
    }

    @Test
    fun `coordinator routes Ultra Beta to LIVE_5_5 and supports explicit endpoint switching`() {
        assertEquals(
            EclipseAiModel.LIVE_5_5,
            EclipseLiveCoordinator.resolveLiveModel(isFullPremium = true, isBetaBuild = true)
        )
        assertEquals(
            EclipseAiModel.URANIUM,
            EclipseLiveCoordinator.resolveLiveModel(isFullPremium = true, isBetaBuild = false)
        )
        assertEquals(
            EclipseAiModel.RADIUM,
            EclipseLiveCoordinator.resolveLiveModel(isFullPremium = false, isBetaBuild = true)
        )

        assertTrue(EclipseLiveAudioCodec.isModelUnavailableError("HTTP 404: Model gemini-live-1 not found"))
        assertFalse(EclipseLiveAudioCodec.isModelUnavailableError("HTTP 403 App Check token invalid"))
        assertEquals(
            EclipsePlanLimits.LIVE_5_5_PREVIEW_FALLBACK_REASONING_MODEL,
            EclipseLiveAudioCodec.suggestedFallbackFor("gemini-live-1")
        )
        assertEquals(
            EclipsePlanLimits.LIVE_5_5_PREVIEW_FALLBACK_TTS_MODEL,
            EclipseLiveAudioCodec.suggestedFallbackFor("gemini-3.8-flash-tts")
        )

        EclipseLiveCoordinator.setLive55State(
            EclipseLive55State.Error(
                message = "404 model not found",
                modelId = "gemini-live-1",
                suggestedFallbackModel = "gemini-4-live"
            )
        )
        EclipseLiveCoordinator.switchLiveReasoningModel("gemini-4-live")
        assertEquals("gemini-4-live", EclipseLiveCoordinator.liveModelConfig.value.reasoningModel)
        assertEquals(EclipseLive55State.Idle, EclipseLiveCoordinator.live55State.value)

        // Reset back to requested default
        EclipseLiveCoordinator.switchLiveReasoningModel(EclipsePlanLimits.LIVE_5_5_REASONING_MODEL)
        assertEquals("gemini-live-1", EclipseLiveCoordinator.liveModelConfig.value.reasoningModel)
    }
}
