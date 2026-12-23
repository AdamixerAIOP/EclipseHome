package com.adamixeraiop.android.eclipsehome.core

import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import kotlinx.serialization.Serializable
import java.net.URI
import java.util.Locale

@Serializable
enum class SecurityRiskLevel(val label: String, val rank: Int) {
    SAFE("Safe", 0),
    LOW("Low Risk", 1),
    MEDIUM("Suspicious", 2),
    HIGH("High Risk", 3),
    CRITICAL("Critical Threat", 4);

    companion object {
        fun fromRaw(raw: String?): SecurityRiskLevel = when (raw?.trim()?.uppercase(Locale.US)) {
            "SAFE" -> SAFE
            "LOW", "LOW RISK" -> LOW
            "MEDIUM", "SUSPICIOUS" -> MEDIUM
            "HIGH", "HIGH RISK" -> HIGH
            "CRITICAL", "CRITICAL THREAT", "LIKELY SCAM", "SCAM" -> CRITICAL
            else -> MEDIUM
        }
    }
}

@Serializable
enum class ThreatQuickAction {
    NONE,
    LOCK_ALL_DOORS,
    ARM_AWAY,
    ARM_STAY,
    DISARM,
    RUN_AUDIT
}

@Serializable
data class SecurityFinding(
    val title: String,
    val detail: String,
    val severity: SecurityRiskLevel,
    val targetName: String = "",
    val recommendedAction: ThreatQuickAction = ThreatQuickAction.NONE
)

@Serializable
data class SecurityAuditReport(
    val score: Int,
    val overallRisk: SecurityRiskLevel,
    val summary: String,
    val securityModeLabel: String,
    val lockCount: Int,
    val unlockedCount: Int,
    val cameraCount: Int,
    val offlineSecurityCount: Int,
    val findings: List<SecurityFinding> = emptyList(),
    val aiGuidance: String = "",
    val generatedAtMs: Long = 0L,
    val usedAi: Boolean = false
)

@Serializable
data class PhishingScanResult(
    val inputPreview: String,
    val extractedUrl: String = "",
    val riskLevel: SecurityRiskLevel,
    val verdictTitle: String,
    val heuristicFlags: List<String> = emptyList(),
    val explanation: String = "",
    val safetyTips: List<String> = emptyList(),
    val usedAi: Boolean = false,
    val scannedAtMs: Long = 0L
)

@Serializable
data class ActiveThreatAlert(
    val id: String,
    val title: String,
    val detail: String,
    val severity: SecurityRiskLevel,
    val quickAction: ThreatQuickAction = ThreatQuickAction.NONE,
    val quickActionLabel: String = ""
)

object HpsSecurityEngine {

    private val URL_REGEX = Regex(
        """(https?://[^\s<>"'\)\]]+|(?:www\.)?[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+(?:/[^\s<>"'\)\]]*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val IPV4_REGEX = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")

    private val SUSPICIOUS_TLDS = setOf(
        "zip", "mov", "xyz", "top", "click", "gq", "tk", "ml", "cf", "ga",
        "work", "support", "rest", "cam", "buzz", "cfd", "sbs", "icu", "ru"
    )

    private val URL_SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "cutt.ly", "shorturl.at", "ow.ly"
    )

    private val LURE_KEYWORDS = listOf(
        "urgent", "suspended", "verify your account", "confirm your identity",
        "unusual activity", "password expired", "reset immediately", "24 hours",
        "gift card", "wire transfer", "crypto", "seed phrase", "recovery phrase",
        "bank account locked", "one-time code", "otp", "claim your prize",
        "won a", "click below", "act now", "final notice", "tax refund", "customs fee"
    )

    private val BRAND_IMPERSONATION_HINTS = listOf(
        "paypal", "apple", "icloud", "google", "microsoft", "amazon",
        "netflix", "bank", "chase", "wellsfargo", "dhl", "fedex", "usps", "steam", "coinbase"
    )

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('.', ',', ';', '!', '?')
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    fun extractFirstUrl(text: String): String? {
        val match = URL_REGEX.find(text) ?: return null
        val candidate = match.value.trimEnd('.', ',', ';', '!', '?')
        if ('@' in candidate && !candidate.startsWith("http", ignoreCase = true)) return null
        val hostPart = candidate.removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':')
        if (!hostPart.contains('.') || hostPart.endsWith('.')) return null
        val tld = hostPart.substringAfterLast('.').lowercase(Locale.US)
        val isIpv4 = IPV4_REGEX.matches(hostPart)
        if (!isIpv4 && (tld.length < 2 || tld.all { it.isDigit() })) return null
        return candidate
    }

    fun analyzePhishingHeuristics(rawInput: String, nowMs: Long = 0L): PhishingScanResult {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return PhishingScanResult(
                inputPreview = "",
                riskLevel = SecurityRiskLevel.LOW,
                verdictTitle = "No content provided",
                explanation = "Paste a URL, SMS, or email message to scan for phishing and scam patterns.",
                safetyTips = listOf("Never open unknown links before checking the sender and domain."),
                usedAi = false,
                scannedAtMs = nowMs
            )
        }

        val flags = mutableListOf<String>()
        var score = 0
        val extracted = extractFirstUrl(trimmed).orEmpty()
        val lowerText = trimmed.lowercase(Locale.US)

        if (extracted.isNotBlank()) {
            if (extracted.startsWith("http://", ignoreCase = true)) {
                flags.add("Unencrypted HTTP link (not HTTPS)")
                score += 2
            }
            if (extracted.contains("@")) {
                flags.add("Embedded '@' character can disguise the real destination")
                score += 3
            }
            val parsedHost = try {
                URI(normalizeUrl(extracted)).host?.lowercase(Locale.US).orEmpty()
            } catch (_: Exception) {
                ""
            }
            if (parsedHost.isNotBlank()) {
                if (IPV4_REGEX.matches(parsedHost)) {
                    flags.add("Uses a raw IP address instead of a verified domain name")
                    score += 3
                }
                if (parsedHost.contains("xn--")) {
                    flags.add("Contains punycode (IDN lookalike characters)")
                    score += 3
                }
                if (parsedHost in URL_SHORTENERS) {
                    flags.add("Uses a URL shortener that hides the true destination")
                    score += 2
                }
                val tld = parsedHost.substringAfterLast('.')
                if (tld in SUSPICIOUS_TLDS) {
                    flags.add("High-risk domain ending (.$tld)")
                    score += 2
                }
                val labels = parsedHost.split('.')
                if (labels.size >= 4) {
                    flags.add("Excessive subdomains (${labels.size} levels) often used to spoof brands")
                    score += 2
                }
                if (parsedHost.count { it == '-' } >= 2) {
                    flags.add("Multiple hyphens inside domain name")
                    score += 1
                }
                val matchedBrand = BRAND_IMPERSONATION_HINTS.firstOrNull { brand ->
                    parsedHost.contains(brand) && !parsedHost.endsWith("$brand.com") && !parsedHost.endsWith(".$brand.com")
                }
                if (matchedBrand != null) {
                    flags.add("Possible impersonation of '$matchedBrand' on an unrelated domain")
                    score += 3
                }
            }
        }

        val matchedLures = LURE_KEYWORDS.filter { lowerText.contains(it) }
        if (matchedLures.isNotEmpty()) {
            flags.add("Social-engineering lure wording detected (${matchedLures.take(3).joinToString(", ")})")
            score += minOf(4, matchedLures.size * 2)
        }
        if (lowerText.contains("otp") || lowerText.contains("one-time") || lowerText.contains("seed phrase") || lowerText.contains("recovery phrase")) {
            flags.add("Requests sensitive authentication code or wallet recovery phrase")
            score += 3
        }

        val risk = when {
            score >= 6 -> SecurityRiskLevel.CRITICAL
            score >= 4 -> SecurityRiskLevel.HIGH
            score >= 2 -> SecurityRiskLevel.MEDIUM
            extracted.isNotBlank() && flags.isEmpty() -> SecurityRiskLevel.SAFE
            flags.isEmpty() -> SecurityRiskLevel.SAFE
            else -> SecurityRiskLevel.LOW
        }

        val verdictTitle = when (risk) {
            SecurityRiskLevel.CRITICAL -> "Likely Scam / Phishing"
            SecurityRiskLevel.HIGH -> "High Risk — Do Not Interact"
            SecurityRiskLevel.MEDIUM -> "Suspicious — Verify Carefully"
            SecurityRiskLevel.LOW -> "Minor Caution"
            SecurityRiskLevel.SAFE -> "No Obvious Local Threats"
        }

        val tips = when (risk) {
            SecurityRiskLevel.CRITICAL, SecurityRiskLevel.HIGH -> listOf(
                "Do not click the link, reply, or enter passwords or OTP codes.",
                "Contact the organization only through its official app or website you type manually.",
                "Block and report the sender immediately."
            )
            SecurityRiskLevel.MEDIUM -> listOf(
                "Double-check the exact domain spelling before opening anything.",
                "Verify the message directly with the sender on a separate channel."
            )
            else -> listOf(
                "Local checks found no strong scam indicators; still verify unexpected requests.",
                "Never share passwords, one-time codes, or recovery phrases."
            )
        }

        return PhishingScanResult(
            inputPreview = trimmed.take(180),
            extractedUrl = extracted,
            riskLevel = risk,
            verdictTitle = verdictTitle,
            heuristicFlags = flags,
            explanation = if (flags.isEmpty()) {
                "Instant on-device inspection found no lookalike domain, insecure link, or urgency lure patterns."
            } else {
                "On-device inspection flagged ${flags.size} warning signal(s): ${flags.take(2).joinToString(" • ")}."
            },
            safetyTips = tips,
            usedAi = false,
            scannedAtMs = nowMs
        )
    }

    fun evaluateHomeSecurityAudit(
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        securityMode: HouseholdSecurityMode,
        nowMs: Long = 0L
    ): SecurityAuditReport {
        val findings = mutableListOf<SecurityFinding>()
        val locks = devices.filter { it.parsedType == DeviceType.LOCK }
        val cameras = devices.filter { it.parsedType == DeviceType.CAMERA }
        val securitySensors = sensors.filter { s ->
            val t = s.sensorType.lowercase(Locale.US)
            val n = s.name.lowercase(Locale.US)
            t.contains("motion") || t.contains("door") || t.contains("contact") ||
                t.contains("smoke") || t.contains("gas") || t.contains("leak") ||
                n.contains("door") || n.contains("window") || n.contains("motion") || n.contains("alarm")
        }

        var score = 100
        var unlockedCount = 0
        var offlineSecurityCount = 0

        if (devices.isEmpty() && sensors.isEmpty()) {
            findings.add(
                SecurityFinding(
                    title = "No security devices linked",
                    detail = "Add smart locks, cameras, or contact/motion sensors to enable full home protection.",
                    severity = SecurityRiskLevel.LOW
                )
            )
            score -= 10
        }

        locks.forEach { lock ->
            val online = !lock.statusText.equals("OFFLINE", ignoreCase = true)
            if (!online) {
                offlineSecurityCount++
                score -= 15
                findings.add(
                    SecurityFinding(
                        title = "${lock.name} is offline",
                        detail = "Cannot confirm lock status or send remote lock commands.",
                        severity = SecurityRiskLevel.HIGH,
                        targetName = lock.name
                    )
                )
            } else if (!lock.powerOn) {
                unlockedCount++
                val isCritical = securityMode == HouseholdSecurityMode.ARMED_AWAY
                score -= if (isCritical) 30 else 18
                findings.add(
                    SecurityFinding(
                        title = "${lock.name} is unlocked",
                        detail = if (isCritical) {
                            "Household is Armed Away while this lock is open."
                        } else {
                            "Lock this entry point when unattended."
                        },
                        severity = if (isCritical) SecurityRiskLevel.CRITICAL else SecurityRiskLevel.HIGH,
                        targetName = lock.name,
                        recommendedAction = ThreatQuickAction.LOCK_ALL_DOORS
                    )
                )
            }
        }

        cameras.forEach { cam ->
            val online = !cam.statusText.equals("OFFLINE", ignoreCase = true)
            if (!online) {
                offlineSecurityCount++
                score -= 15
                findings.add(
                    SecurityFinding(
                        title = "${cam.name} is offline",
                        detail = "Camera feed is unreachable and may miss security events.",
                        severity = SecurityRiskLevel.HIGH,
                        targetName = cam.name
                    )
                )
            } else if (!cam.powerOn) {
                score -= 12
                findings.add(
                    SecurityFinding(
                        title = "${cam.name} is powered off",
                        detail = if (securityMode != HouseholdSecurityMode.DISARMED) {
                            "Security mode is active while this camera is turned off."
                        } else {
                            "Turn camera on when leaving home or sleeping."
                        },
                        severity = if (securityMode == HouseholdSecurityMode.ARMED_AWAY) {
                            SecurityRiskLevel.HIGH
                        } else {
                            SecurityRiskLevel.MEDIUM
                        },
                        targetName = cam.name
                    )
                )
            }
        }

        if (securityMode == HouseholdSecurityMode.DISARMED && (locks.isNotEmpty() || cameras.isNotEmpty())) {
            score -= 8
            findings.add(
                SecurityFinding(
                    title = "Household security is Disarmed",
                    detail = "Switch to Armed Stay at night or Armed Away when leaving for proactive alerts.",
                    severity = SecurityRiskLevel.LOW,
                    recommendedAction = ThreatQuickAction.ARM_STAY
                )
            )
        }

        securitySensors.forEach { sensor ->
            val isTriggered = !sensor.alertLevel.equals("NORMAL", ignoreCase = true)
            if (isTriggered) {
                val isCritical = securityMode != HouseholdSecurityMode.DISARMED
                score -= if (isCritical) 25 else 10
                findings.add(
                    SecurityFinding(
                        title = "Sensor alert: ${sensor.name}",
                        detail = "Reading: ${sensor.readingValue}${if (sensor.unit.isNotBlank()) " ${sensor.unit}" else ""} (${sensor.alertLevel}).",
                        severity = if (isCritical) SecurityRiskLevel.CRITICAL else SecurityRiskLevel.MEDIUM,
                        targetName = sensor.name
                    )
                )
            }
        }

        val clampedScore = score.coerceIn(0, 100)
        val overallRisk = when {
            findings.any { it.severity == SecurityRiskLevel.CRITICAL } -> SecurityRiskLevel.CRITICAL
            findings.any { it.severity == SecurityRiskLevel.HIGH } -> SecurityRiskLevel.HIGH
            findings.any { it.severity == SecurityRiskLevel.MEDIUM } -> SecurityRiskLevel.MEDIUM
            findings.any { it.severity == SecurityRiskLevel.LOW } -> SecurityRiskLevel.LOW
            else -> SecurityRiskLevel.SAFE
        }

        val modeLabel = when (securityMode) {
            HouseholdSecurityMode.ARMED_AWAY -> "Armed Away"
            HouseholdSecurityMode.ARMED_STAY -> "Armed Stay"
            HouseholdSecurityMode.DISARMED -> "Disarmed"
        }

        val summary = when {
            findings.isEmpty() -> "All linked security devices look healthy under $modeLabel."
            unlockedCount > 0 -> "$unlockedCount lock(s) unlocked and ${findings.size} total finding(s) under $modeLabel."
            offlineSecurityCount > 0 -> "$offlineSecurityCount security device(s) offline under $modeLabel."
            else -> "${findings.size} item(s) to review under $modeLabel."
        }

        return SecurityAuditReport(
            score = clampedScore,
            overallRisk = overallRisk,
            summary = summary,
            securityModeLabel = modeLabel,
            lockCount = locks.size,
            unlockedCount = unlockedCount,
            cameraCount = cameras.size,
            offlineSecurityCount = offlineSecurityCount,
            findings = findings.sortedByDescending { it.severity.rank },
            generatedAtMs = nowMs,
            usedAi = false
        )
    }

    fun evaluateActiveThreatAlerts(
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        securityMode: HouseholdSecurityMode
    ): List<ActiveThreatAlert> {
        val alerts = mutableListOf<ActiveThreatAlert>()
        val unlockedLocks = devices.filter { it.parsedType == DeviceType.LOCK && !it.powerOn }
        if (unlockedLocks.isNotEmpty() && securityMode == HouseholdSecurityMode.ARMED_AWAY) {
            alerts.add(
                ActiveThreatAlert(
                    id = "armed_away_unlocked_${unlockedLocks.size}",
                    title = "${unlockedLocks.size} Door Lock(s) Unlocked",
                    detail = "${unlockedLocks.joinToString(", ") { it.name }} left unlocked while Armed Away.",
                    severity = SecurityRiskLevel.CRITICAL,
                    quickAction = ThreatQuickAction.LOCK_ALL_DOORS,
                    quickActionLabel = "Lock All"
                )
            )
        } else if (unlockedLocks.isNotEmpty()) {
            alerts.add(
                ActiveThreatAlert(
                    id = "unlocked_locks_${unlockedLocks.size}",
                    title = "${unlockedLocks.size} Lock(s) Open",
                    detail = "Unlocked: ${unlockedLocks.joinToString(", ") { it.name }}.",
                    severity = SecurityRiskLevel.MEDIUM,
                    quickAction = ThreatQuickAction.LOCK_ALL_DOORS,
                    quickActionLabel = "Lock All"
                )
            )
        }

        val triggeredSensors = sensors.filter { !it.alertLevel.equals("NORMAL", ignoreCase = true) }
        if (triggeredSensors.isNotEmpty()) {
            alerts.add(
                ActiveThreatAlert(
                    id = "triggered_sensors_${triggeredSensors.size}",
                    title = "${triggeredSensors.size} Active Sensor Alert(s)",
                    detail = "Alerting: ${triggeredSensors.joinToString(", ") { it.name }}.",
                    severity = if (securityMode != HouseholdSecurityMode.DISARMED) {
                        SecurityRiskLevel.CRITICAL
                    } else {
                        SecurityRiskLevel.HIGH
                    },
                    quickAction = ThreatQuickAction.RUN_AUDIT,
                    quickActionLabel = "Audit Now"
                )
            )
        }

        val offlineCameras = devices.filter {
            it.parsedType == DeviceType.CAMERA && it.statusText.equals("OFFLINE", ignoreCase = true)
        }
        if (offlineCameras.isNotEmpty()) {
            alerts.add(
                ActiveThreatAlert(
                    id = "offline_cameras_${offlineCameras.size}",
                    title = "${offlineCameras.size} Camera(s) Offline",
                    detail = "Check power or Wi-Fi on ${offlineCameras.joinToString(", ") { it.name }}.",
                    severity = SecurityRiskLevel.HIGH,
                    quickAction = ThreatQuickAction.RUN_AUDIT,
                    quickActionLabel = "Run Audit"
                )
            )
        }

        if (alerts.isEmpty() && securityMode == HouseholdSecurityMode.DISARMED &&
            devices.any { it.parsedType == DeviceType.LOCK || it.parsedType == DeviceType.CAMERA }
        ) {
            alerts.add(
                ActiveThreatAlert(
                    id = "home_disarmed_notice",
                    title = "Home Security Disarmed",
                    detail = "Enable Armed Stay or Armed Away for active protection.",
                    severity = SecurityRiskLevel.LOW,
                    quickAction = ThreatQuickAction.ARM_STAY,
                    quickActionLabel = "Arm Stay"
                )
            )
        }

        return alerts.sortedByDescending { it.severity.rank }
    }
}
