package com.adamixeraiop.android.eclipsehome

import com.adamixeraiop.android.eclipsehome.core.HpsSecurityEngine
import com.adamixeraiop.android.eclipsehome.core.SecurityRiskLevel
import com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HpsSecurityAgentTest {

    @Test
    fun hpsModelMetadata_isFullPremiumUnlimitedBackedByGeminiHeliumUnbranded() {
        val hps = EclipseAiModel.HPS_4_5
        assertEquals("hps_4_5", hps.id)
        assertEquals("Eclipse AI 4.5 H.P.S", hps.displayName)
        assertEquals("4.5 H.P.S", hps.shortTitle)
        assertEquals(EclipseTier.PREMIUM_FULL, hps.minimumTier)
        assertNull(hps.maxCurrencyTokens)
        assertFalse(hps.usesSharedFreePool)
        assertEquals("gemini-helium", hps.backendModelName)
        assertTrue(hps.requiresPremium)
        assertFalse(hps.displayName.contains("gemini", ignoreCase = true))
        assertFalse(hps.subtitle.contains("gemini", ignoreCase = true))
        assertFalse(hps.statedCapacityBadge.contains("gemini", ignoreCase = true))
        assertEquals("", hps.displayEngineBadge)
        assertEquals(hps, EclipseAiModel.fromId("hps_4_5"))
    }

    @Test
    fun extractFirstUrl_parsesHttpsHttpAndWwwLinks() {
        assertEquals(
            "https://example.com/login",
            HpsSecurityEngine.extractFirstUrl("Please check https://example.com/login now.")
        )
        assertEquals(
            "http://192.168.1.1/admin",
            HpsSecurityEngine.extractFirstUrl("Open http://192.168.1.1/admin")
        )
        assertEquals(
            "www.paypal-verify.xyz/reset",
            HpsSecurityEngine.extractFirstUrl("Tap www.paypal-verify.xyz/reset!")
        )
        assertNull(HpsSecurityEngine.extractFirstUrl("Just a normal sentence with no link"))
    }

    @Test
    fun phishingHeuristics_flagsLookalikeScamAndLureMessagesAsCritical() {
        val scam = HpsSecurityEngine.analyzePhishingHeuristics(
            "URGENT: Your PayPal account is suspended! Verify your account immediately at http://paypal-security-check.xyz/login and enter your OTP code."
        )
        assertEquals(SecurityRiskLevel.CRITICAL, scam.riskLevel)
        assertTrue(scam.heuristicFlags.isNotEmpty())
        assertTrue(scam.extractedUrl.startsWith("http://"))

        val safeMsg = HpsSecurityEngine.analyzePhishingHeuristics(
            "Hey, are we still meeting for dinner at 7pm?"
        )
        assertEquals(SecurityRiskLevel.SAFE, safeMsg.riskLevel)
        assertTrue(safeMsg.heuristicFlags.isEmpty())
    }

    @Test
    fun phishingHeuristics_flagsRawIpAndShortenerAndPunycode() {
        val rawIp = HpsSecurityEngine.analyzePhishingHeuristics("http://203.0.113.10/auth")
        assertTrue(rawIp.riskLevel.rank >= SecurityRiskLevel.HIGH.rank)

        val shortener = HpsSecurityEngine.analyzePhishingHeuristics("Check https://bit.ly/3xyzabc")
        assertTrue(shortener.heuristicFlags.any { it.contains("shortener", ignoreCase = true) })

        val punycode = HpsSecurityEngine.analyzePhishingHeuristics("https://xn--pypal-4ve.com/signin")
        assertTrue(punycode.heuristicFlags.any { it.contains("punycode", ignoreCase = true) })
    }

    @Test
    fun homeSecurityAudit_detectsUnlockedLockOfflineCameraAndDisarmedMode() {
        val devices = listOf(
            SmartDevice(id = "l1", name = "Front Door Lock", deviceType = DeviceType.LOCK.name, powerOn = false, statusText = "ONLINE"),
            SmartDevice(id = "c1", name = "Driveway Cam", deviceType = DeviceType.CAMERA.name, powerOn = true, statusText = "OFFLINE")
        )
        val sensors = listOf(
            HomeSensor(id = "s1", name = "Patio Door Contact", sensorType = "DOOR", readingValue = 1.0, alertLevel = "ALERT")
        )

        val armedAudit = HpsSecurityEngine.evaluateHomeSecurityAudit(devices, sensors, HouseholdSecurityMode.ARMED_AWAY)
        assertEquals(SecurityRiskLevel.CRITICAL, armedAudit.overallRisk)
        assertEquals(1, armedAudit.lockCount)
        assertEquals(1, armedAudit.unlockedCount)
        assertEquals(1, armedAudit.cameraCount)
        assertEquals(1, armedAudit.offlineSecurityCount)
        assertTrue(armedAudit.score < 50)
        assertTrue(armedAudit.findings.any { it.recommendedAction == ThreatQuickAction.LOCK_ALL_DOORS })

        val healthyDevices = listOf(
            SmartDevice(id = "l1", name = "Front Door Lock", deviceType = DeviceType.LOCK.name, powerOn = true, statusText = "ONLINE"),
            SmartDevice(id = "c1", name = "Driveway Cam", deviceType = DeviceType.CAMERA.name, powerOn = true, statusText = "ONLINE")
        )
        val healthyAudit = HpsSecurityEngine.evaluateHomeSecurityAudit(healthyDevices, emptyList(), HouseholdSecurityMode.ARMED_STAY)
        assertEquals(100, healthyAudit.score)
        assertEquals(SecurityRiskLevel.SAFE, healthyAudit.overallRisk)
    }

    @Test
    fun activeThreatAlerts_prioritizesCriticalUnlockedLockDuringArmedAway() {
        val devices = listOf(
            SmartDevice(id = "l1", name = "Front Door", deviceType = DeviceType.LOCK.name, powerOn = false, statusText = "ONLINE")
        )
        val alerts = HpsSecurityEngine.evaluateActiveThreatAlerts(devices, emptyList(), HouseholdSecurityMode.ARMED_AWAY)
        assertNotNull(alerts.firstOrNull())
        assertEquals(SecurityRiskLevel.CRITICAL, alerts.first().severity)
        assertEquals(ThreatQuickAction.LOCK_ALL_DOORS, alerts.first().quickAction)

        val disarmedAlerts = HpsSecurityEngine.evaluateActiveThreatAlerts(
            listOf(SmartDevice(id = "l1", name = "Front Door", deviceType = DeviceType.LOCK.name, powerOn = true, statusText = "ONLINE")),
            emptyList(),
            HouseholdSecurityMode.DISARMED
        )
        assertEquals(ThreatQuickAction.ARM_STAY, disarmedAlerts.first().quickAction)
    }
}
