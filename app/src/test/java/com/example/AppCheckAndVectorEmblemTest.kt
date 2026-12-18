package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppCheckProviderMode
import com.example.core.SvgVectorRenderer
import com.example.core.VectorEmblemMotif
import com.example.core.VectorEmblemPalette
import com.example.core.VectorEmblemRenderer
import com.example.core.VectorEmblemSpec
import com.example.core.configureAppCheck
import com.example.core.getAppCheckStatus
import com.example.ui.screens.DualLogoCreatorCard
import com.example.ui.theme.DarkEclipsePalette
import com.example.ui.theme.EclipseHomeTheme
import com.example.ui.viewmodel.GeneratedAiSvgLogoState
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
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class AppCheckAndVectorEmblemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `svg sanitizer strips unsafe content and renderer draws visible 512px emblem`() {
        val unsafeSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" onload="alert(1)">
              <script>window.location='https://evil.example'</script>
              <foreignObject width="100" height="100"><div>bad</div></foreignObject>
              <defs>
                <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
                  <stop offset="0%" stop-color="#0B1120"/>
                  <stop offset="100%" stop-color="#1E3A8A"/>
                </linearGradient>
                <radialGradient id="halo" cx="50%" cy="50%" r="45%">
                  <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.9"/>
                  <stop offset="100%" stop-color="#38BDF8" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect x="0" y="0" width="512" height="512" rx="112" fill="url(#bg)"/>
              <circle cx="256" cy="256" r="180" fill="url(#halo)"/>
              <path d="M256,96 L360,256 L256,416 L152,256 Z" fill="#F7C670" fill-opacity="0.85" stroke="#FFFFFF" stroke-width="6"/>
              <text x="256" y="274" font-size="72" font-weight="bold" text-anchor="middle" fill="#0B1120">EH</text>
              <image href="https://evil.example/tracker.png" width="10" height="10"/>
            </svg>
        """.trimIndent()

        val clean = SvgVectorRenderer.sanitizeSvg(unsafeSvg)
        assertFalse(clean.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("foreignObject", ignoreCase = true))
        assertFalse(clean.contains("onload=", ignoreCase = true))
        assertFalse(clean.contains("evil.example", ignoreCase = true))

        val result = SvgVectorRenderer.renderSvgWithMetrics(clean, 512)
        assertEquals(512, result.bitmap.width)
        assertEquals(512, result.bitmap.height)
        assertEquals(4, result.drawnElements) // rect, circle, path, text
        assertEquals(2, result.gradientCount) // linearGradient bg, radialGradient halo
    }

    @Test
    fun `vector emblem renderer renders valid 512px bitmap across all motifs and palettes`() {
        VectorEmblemMotif.entries.forEach { motif ->
            val spec = VectorEmblemSpec(
                motif = motif,
                palette = VectorEmblemPalette.URANIUM_CYAN,
                initials = "EH",
                showGlowRing = true
            )
            val bmp = VectorEmblemRenderer.renderToBitmap(spec, 512)
            assertNotNull(bmp)
            assertEquals(512, bmp.width)
            assertEquals(512, bmp.height)
        }
    }

    @Test
    fun `vector emblem prompt inference maps keywords to motifs palettes and initials`() {
        val spec1 = VectorEmblemRenderer.suggestSpecFromPrompt("sleek cyan shield with EH initials")
        assertEquals(VectorEmblemMotif.SMART_SHIELD, spec1.motif)
        assertEquals(VectorEmblemPalette.URANIUM_CYAN, spec1.palette)
        assertEquals("EH", spec1.initials)

        val spec2 = VectorEmblemRenderer.suggestSpecFromPrompt("obsidian gold celestial star")
        assertEquals(VectorEmblemMotif.OBSIDIAN_STAR, spec2.motif)
        assertEquals(VectorEmblemPalette.OBSIDIAN_GOLD, spec2.palette)

        val spec3 = VectorEmblemRenderer.suggestSpecFromPrompt("emerald green crystal prism")
        assertEquals(VectorEmblemMotif.COSMIC_PRISM, spec3.motif)
        assertEquals(VectorEmblemPalette.EMERALD_PULSE, spec3.palette)
    }

    @Test
    fun `dual logo creator card supports ai svg free tab, blaze billing switch, and vector studio`() {
        var appliedSpec: VectorEmblemSpec? = null
        var appliedAiSvg = false
        var generatedAiSvgPrompt: String? = null
        val previewBmp = VectorEmblemRenderer.renderToBitmap(VectorEmblemSpec(), 128)
        val fakeSvgState = GeneratedAiSvgLogoState(
            title = "Cobalt Eclipse",
            rationale = "Layered cobalt arc with gold core",
            svgMarkup = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"><circle cx=\"256\" cy=\"256\" r=\"160\" fill=\"#38BDF8\"/></svg>",
            bitmap = previewBmp,
            svgFilePath = null,
            pngFilePath = null
        )

        composeTestRule.setContent {
            EclipseHomeTheme(palette = DarkEclipsePalette) {
                DualLogoCreatorCard(
                    isPremium = true,
                    isGeneratingLogo = false,
                    logoErrorMessage = "Nano Banana requires the Firebase Blaze pay-as-you-go billing plan.",
                    onDismissLogoError = {},
                    onGenerateCustomLogoPrompt = {},
                    onApplyVectorEmblem = { appliedSpec = it },
                    generatedAiSvgLogo = fakeSvgState,
                    onGenerateAiSvgLogo = { generatedAiSvgPrompt = it },
                    onApplyGeneratedAiSvgLogo = { appliedAiSvg = true }
                )
            }
        }

        // Default tab is AI SVG (Free) with all three tabs visible
        composeTestRule.onNodeWithTag("tab_logo_ai_svg").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_logo_vector_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_logo_uranium_ai").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_svg_preview_card").assertIsDisplayed()

        // Apply AI SVG badge
        composeTestRule.onNodeWithTag("btn_apply_ai_svg_logo").performClick()
        assertTrue(appliedAiSvg)

        // Switch to Blaze AI tab and verify transparent billing error + switch to AI SVG (Free)
        composeTestRule.onNodeWithTag("tab_logo_uranium_ai").performClick()
        composeTestRule.onNodeWithTag("logo_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_switch_to_vector_studio").performClick()
        assertNotNull(generatedAiSvgPrompt)

        // Switch to manual Vector Studio tab and apply offline emblem
        composeTestRule.onNodeWithTag("tab_logo_vector_studio").performClick()
        composeTestRule.onNodeWithTag("motif_chip_cosmic_prism").performClick()
        composeTestRule.onNodeWithTag("palette_chip_uranium_cyan").performClick()
        composeTestRule.onNodeWithTag("btn_apply_vector_emblem").performClick()

        assertNotNull(appliedSpec)
        assertEquals(VectorEmblemMotif.COSMIC_PRISM, appliedSpec?.motif)
        assertEquals(VectorEmblemPalette.URANIUM_CYAN, appliedSpec?.palette)
    }

    @Test
    fun `app check status helper reports active attestation mode`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        configureAppCheck(context, null)
        val status = getAppCheckStatus()
        assertNotNull(status)
        assertTrue(status.mode != AppCheckProviderMode.UNINITIALIZED)
        assertTrue(status.summary.isNotBlank())
    }
}
