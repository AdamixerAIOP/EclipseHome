package com.adamixeraiop.android.eclipsehome

import com.adamixeraiop.android.eclipsehome.core.classifyAppCheckError
import com.adamixeraiop.android.eclipsehome.core.formatAppCheckErrorGuidance
import com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenErrorMessage
import com.adamixeraiop.android.eclipsehome.core.isPlaceholderSiteKey
import com.adamixeraiop.android.eclipsehome.core.resolveConfiguredSiteKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckDiagnosticsTest {

    @Test
    fun `isPlaceholderSiteKey rejects blank and template placeholders`() {
        assertTrue(isPlaceholderSiteKey(null))
        assertTrue(isPlaceholderSiteKey(""))
        assertTrue(isPlaceholderSiteKey("   "))
        assertTrue(isPlaceholderSiteKey("YOUR_RECAPTCHA_ENTERPRISE_SITE_KEY"))
        assertTrue(isPlaceholderSiteKey("PLACEHOLDER"))
        assertTrue(isPlaceholderSiteKey("null"))
        assertFalse(isPlaceholderSiteKey("6LdyKk8uAAAAAAAHYfYyHCmbvJY_A9FIYXLKSmnf"))
    }

    @Test
    fun `resolveConfiguredSiteKey prefers valid BuildConfig override and falls back to XML`() {
        val fromOverride = resolveConfiguredSiteKey(
            buildConfigOverride = "6LoverrideKey123",
            xmlFallback = "6LxmlFallback456"
        )
        assertEquals("6LoverrideKey123", fromOverride.first)
        assertEquals("BuildConfig Override", fromOverride.second)

        val fromFallback = resolveConfiguredSiteKey(
            buildConfigOverride = "YOUR_RECAPTCHA_ENTERPRISE_SITE_KEY",
            xmlFallback = "6LxmlFallback456"
        )
        assertEquals("6LxmlFallback456", fromFallback.first)
        assertEquals("firebase_applet_config.xml", fromFallback.second)

        val missingBoth = resolveConfiguredSiteKey(
            buildConfigOverride = "  ",
            xmlFallback = "PLACEHOLDER"
        )
        assertEquals("", missingBoth.first)
        assertEquals("None", missingBoth.second)
    }

    @Test
    fun `isAppCheckTokenErrorMessage matches token failures and skips billing or quota`() {
        assertTrue(isAppCheckTokenErrorMessage("Firebase App Check token is invalid"))
        assertTrue(isAppCheckTokenErrorMessage("HTTP 403 Forbidden from firebase AI endpoint"))
        assertTrue(isAppCheckTokenErrorMessage("reCAPTCHA attestation failed"))
        assertTrue(isAppCheckTokenErrorMessage("UNAUTHENTICATED: invalid token"))

        assertFalse(isAppCheckTokenErrorMessage("HTTP 429 quota exceeded"))
        assertFalse(isAppCheckTokenErrorMessage("Blaze billing plan required"))
        assertFalse(isAppCheckTokenErrorMessage("Request timed out after 30s"))
    }

    @Test
    fun `classifyAppCheckError produces targeted diagnoses`() {
        assertTrue(classifyAppCheckError("INVALID_KEY: site key mismatch").contains("site key", ignoreCase = true))
        assertTrue(classifyAppCheckError("SHA-1 certificate fingerprint mismatch").contains("SHA-1", ignoreCase = true))
        assertTrue(classifyAppCheckError("reCAPTCHA Enterprise API is not enabled").contains("API", ignoreCase = true))
        assertTrue(classifyAppCheckError("Unable to resolve host firebaseappcheck.googleapis.com").contains("internet", ignoreCase = true))
        assertTrue(classifyAppCheckError("HTTP 403 invalid app check token").contains("403", ignoreCase = true))
    }

    @Test
    fun `formatAppCheckErrorGuidance includes package SHA-1 and recovery steps`() {
        val guidance = formatAppCheckErrorGuidance("HTTP 403: Firebase token check is invalid")
        assertTrue(guidance.contains("com.adamixeraiop.android.eclipsehome"))
        assertTrue(guidance.contains("Refresh Token & Retry"))
        assertTrue(guidance.contains("App Check Diagnostics"))
        assertTrue(guidance.contains("HTTP 403: Firebase token check is invalid"))
    }

    @Test
    fun `hasPersistedInjectedDebugToken requires both flag and non-blank secret`() {
        assertTrue(
            com.adamixeraiop.android.eclipsehome.core.hasPersistedInjectedDebugToken(
                hasInjectedFlag = true,
                savedSecret = "11111111-2222-3333-4444-555555555555"
            )
        )
        assertFalse(
            com.adamixeraiop.android.eclipsehome.core.hasPersistedInjectedDebugToken(
                hasInjectedFlag = false,
                savedSecret = "11111111-2222-3333-4444-555555555555"
            )
        )
        assertFalse(
            com.adamixeraiop.android.eclipsehome.core.hasPersistedInjectedDebugToken(
                hasInjectedFlag = true,
                savedSecret = "   "
            )
        )
        assertFalse(
            com.adamixeraiop.android.eclipsehome.core.hasPersistedInjectedDebugToken(
                hasInjectedFlag = true,
                savedSecret = null
            )
        )
    }
}
