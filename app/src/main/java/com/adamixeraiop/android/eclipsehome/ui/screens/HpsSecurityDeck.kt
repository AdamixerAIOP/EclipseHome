package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.ActiveThreatAlert
import com.adamixeraiop.android.eclipsehome.core.EncryptedHpsThread
import com.adamixeraiop.android.eclipsehome.core.FileMalwareScanReport
import com.adamixeraiop.android.eclipsehome.core.FileMalwareVerdict
import com.adamixeraiop.android.eclipsehome.core.PhishingScanResult
import com.adamixeraiop.android.eclipsehome.core.SecurityAuditReport
import com.adamixeraiop.android.eclipsehome.core.SecurityRiskLevel
import com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HpsTitanium = Color(0xFFCBD5E1)
private val HpsGhostViolet = Color(0xFFA78BFA)

private fun riskColor(level: SecurityRiskLevel): Color = when (level) {
    SecurityRiskLevel.SAFE -> EmeraldSafe
    SecurityRiskLevel.LOW -> HpsTitanium
    SecurityRiskLevel.MEDIUM -> AmberWarning
    SecurityRiskLevel.HIGH, SecurityRiskLevel.CRITICAL -> CrimsonSos
}

@Composable
fun HpsSecurityStrip(
    ghostModeEnabled: Boolean,
    vaultCount: Int,
    securityMode: HouseholdSecurityMode,
    alerts: List<ActiveThreatAlert>,
    onToggleGhostMode: () -> Unit,
    onOpenVault: () -> Unit,
    onRunAudit: () -> Unit,
    onOpenScamScanner: () -> Unit,
    onOpenFileInspector: () -> Unit = {},
    onOpenBackgroundGuard: () -> Unit = {},
    bgGuardEnabled: Boolean = false,
    onQuickAction: (ThreatQuickAction) -> Unit,
    onSetSecurityMode: (HouseholdSecurityMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val accent = if (ghostModeEnabled) HpsGhostViolet else HpsTitanium
    val modeLabel = when (securityMode) {
        HouseholdSecurityMode.ARMED_AWAY -> "Armed Away"
        HouseholdSecurityMode.ARMED_STAY -> "Armed Stay"
        HouseholdSecurityMode.DISARMED -> "Disarmed"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (ghostModeEnabled) {
                HpsGhostViolet.copy(alpha = 0.12f)
            } else {
                palette.cardColor.copy(alpha = 0.72f)
            },
            border = BorderStroke(
                1.dp,
                if (ghostModeEnabled) HpsGhostViolet.copy(alpha = 0.55f) else palette.hairline
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AiModelLogoAvatar(model = EclipseAiModel.HPS_4_5, size = 34.dp)
                        Column {
                            Text(
                                text = if (ghostModeEnabled) "GHOST MODE • ZERO HISTORY" else "ENCRYPTED LOCAL VAULT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (ghostModeEnabled) {
                                    "Not saved to disk or cloud"
                                } else {
                                    "AES-256 on-device • $modeLabel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Ghost",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Switch(
                            checked = ghostModeEnabled,
                            onCheckedChange = { onToggleGhostMode() },
                            modifier = Modifier.testTag("hps_ghost_mode_switch")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onRunAudit,
                            label = { Text("Home Audit") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_quick_audit_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenScamScanner,
                            label = { Text("Scan Link / Scam") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Phishing, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_quick_scan_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenFileInspector,
                            label = { Text("Inspect File") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_quick_file_scan_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = bgGuardEnabled,
                            onClick = onOpenBackgroundGuard,
                            label = { Text(if (bgGuardEnabled) "Guard On" else "BG Guard") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_quick_bg_guard_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onOpenVault,
                            label = { Text("Vault ($vaultCount)") },
                            leadingIcon = {
                                Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_open_vault_chip")
                        )
                    }
                    item {
                        val nextMode = if (securityMode == HouseholdSecurityMode.ARMED_AWAY) {
                            HouseholdSecurityMode.DISARMED
                        } else {
                            HouseholdSecurityMode.ARMED_AWAY
                        }
                        FilterChip(
                            selected = securityMode == HouseholdSecurityMode.ARMED_AWAY,
                            onClick = { onSetSecurityMode(nextMode) },
                            label = {
                                Text(if (securityMode == HouseholdSecurityMode.ARMED_AWAY) "Disarm" else "Arm Away")
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hps_arm_toggle_chip")
                        )
                    }
                }
            }
        }

        val topAlert = alerts.firstOrNull()
        AnimatedVisibility(visible = topAlert != null) {
            if (topAlert != null) {
                val color = riskColor(topAlert.severity)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = color.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hps_threat_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when (topAlert.severity) {
                                SecurityRiskLevel.CRITICAL, SecurityRiskLevel.HIGH -> Icons.Rounded.GppBad
                                SecurityRiskLevel.MEDIUM -> Icons.Rounded.GppMaybe
                                else -> Icons.Rounded.Security
                            },
                            contentDescription = topAlert.severity.label,
                            tint = color,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topAlert.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = topAlert.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (topAlert.quickAction != ThreatQuickAction.NONE && topAlert.quickActionLabel.isNotBlank()) {
                            Button(
                                onClick = { onQuickAction(topAlert.quickAction) },
                                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.Black),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hps_alert_action_btn")
                            ) {
                                Text(topAlert.quickActionLabel, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HpsSecurityAuditCard(
    report: SecurityAuditReport,
    onQuickAction: (ThreatQuickAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val accent = riskColor(report.overallRisk)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardColor.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hps_audit_report_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (report.overallRisk == SecurityRiskLevel.SAFE) {
                            Icons.Rounded.GppGood
                        } else {
                            Icons.Rounded.GppMaybe
                        },
                        contentDescription = report.overallRisk.label,
                        tint = accent
                    )
                    Text(
                        text = "Home Security Audit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "${report.score}/100 • ${report.overallRisk.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary
            )
            Text(
                text = "Mode: ${report.securityModeLabel} • Locks: ${report.lockCount} (${report.unlockedCount} open) • Cameras: ${report.cameraCount}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )

            report.findings.take(4).forEach { finding ->
                val fColor = riskColor(finding.severity)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = fColor.copy(alpha = 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = finding.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = fColor
                            )
                            Text(
                                text = finding.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        if (finding.recommendedAction != ThreatQuickAction.NONE) {
                            val label = when (finding.recommendedAction) {
                                ThreatQuickAction.LOCK_ALL_DOORS -> "Lock All"
                                ThreatQuickAction.ARM_STAY -> "Arm Stay"
                                ThreatQuickAction.ARM_AWAY -> "Arm Away"
                                else -> "Fix"
                            }
                            TextButton(
                                onClick = { onQuickAction(finding.recommendedAction) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(label, color = fColor)
                            }
                        }
                    }
                }
            }

            if (report.aiGuidance.isNotBlank()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = report.aiGuidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
            }
        }
    }
}

@Composable
fun HpsPhishingScanCard(
    scan: PhishingScanResult,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val accent = riskColor(scan.riskLevel)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardColor.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hps_phishing_scan_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when (scan.riskLevel) {
                            SecurityRiskLevel.SAFE -> Icons.Rounded.GppGood
                            SecurityRiskLevel.CRITICAL, SecurityRiskLevel.HIGH -> Icons.Rounded.GppBad
                            else -> Icons.Rounded.GppMaybe
                        },
                        contentDescription = scan.riskLevel.label,
                        tint = accent
                    )
                    Text(
                        text = scan.verdictTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (scan.usedAi) scan.riskLevel.label else "${scan.riskLevel.label} • Local",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (scan.extractedUrl.isNotBlank()) {
                Text(
                    text = "URL: ${scan.extractedUrl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HpsTitanium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = scan.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary
            )

            if (scan.heuristicFlags.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = "DETECTED SIGNALS",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                scan.heuristicFlags.forEach { flag ->
                    Text(
                        text = "• $flag",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            if (scan.safetyTips.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                scan.safetyTips.forEach { tip ->
                    Text(
                        text = "✓ $tip",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun HpsFileMalwareScanCard(
    report: FileMalwareScanReport,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val accent = riskColor(report.riskLevel)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardColor.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hps_file_malware_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when (report.verdict) {
                            FileMalwareVerdict.SAFE -> Icons.Rounded.GppGood
                            FileMalwareVerdict.MALICIOUS, FileMalwareVerdict.CRITICAL -> Icons.Rounded.GppBad
                            else -> Icons.Rounded.GppMaybe
                        },
                        contentDescription = report.verdict.label,
                        tint = accent
                    )
                    Column {
                        Text(
                            text = report.verdict.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${report.fileName} • ${report.displaySize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (report.usedAi) {
                            "Risk ${report.riskScore}/100"
                        } else {
                            "${report.riskScore}/100 • Local"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary
            )

            Text(
                text = "SHA-256: ${report.shortSha256} • Entropy: ${String.format(Locale.US, "%.2f", report.entropy)}/8.0" +
                    if (report.archiveEntriesInspected > 0) " • ${report.archiveEntriesInspected} entries scanned" else "",
                style = MaterialTheme.typography.labelSmall,
                color = HpsTitanium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (report.dangerousPermissions.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = "SENSITIVE ANDROID PERMISSIONS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = report.dangerousPermissions.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }

            if (report.flags.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = "PLAY PROTECT-STYLE FINDINGS (${report.flags.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                report.flags.take(6).forEach { flag ->
                    val fColor = riskColor(flag.severity)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = fColor.copy(alpha = 0.09f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "${flag.severity.label.uppercase(Locale.US)} • ${flag.title}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = fColor
                            )
                            Text(
                                text = flag.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }

            if (report.suspiciousUrls.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = "SUSPICIOUS EMBEDDED LINKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                report.suspiciousUrls.forEach { url ->
                    Text(
                        text = "• $url",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (report.aiAnalysis.isNotBlank()) {
                HorizontalDivider(color = palette.hairline)
                Text(
                    text = report.aiAnalysis,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
            }

            if (report.recommendations.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                report.recommendations.forEach { tip ->
                    Text(
                        text = "✓ $tip",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun HpsScamScannerDialog(
    isScanning: Boolean,
    onDismiss: () -> Unit,
    onScan: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isScanning) onDismiss() },
        icon = { Icon(Icons.Rounded.Phishing, contentDescription = null, tint = HpsTitanium) },
        title = { Text("Scan Link, SMS, or Email") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a suspicious URL, text message, or email excerpt. Eclipse AI 4.5 H.P.S checks domain spoofing, insecure links, and scam lures.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("e.g. https://paypa1-verify.xyz/login urgent OTP...") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isScanning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hps_scan_input")
                )
                if (isScanning) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Text("Scanning with H.P.S…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onScan(input.trim()) },
                enabled = !isScanning && input.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("hps_scan_confirm_btn")
            ) {
                Text("Analyze")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isScanning,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HpsVaultBottomSheet(
    threads: List<EncryptedHpsThread>,
    ghostModeEnabled: Boolean,
    onDismiss: () -> Unit,
    onSelectThread: (EncryptedHpsThread) -> Unit,
    onDeleteThread: (String) -> Unit,
    onShredAll: () -> Unit
) {
    val palette = EclipseTheme.palette
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    var confirmShred by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, tint = EmeraldSafe)
                    Column {
                        Text(
                            text = "Encrypted Local Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "AES-256-GCM • Never synced to cloud",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                if (threads.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { confirmShred = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hps_vault_shred_all_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shred All")
                    }
                }
            }

            if (ghostModeEnabled) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HpsGhostViolet.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = HpsGhostViolet, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Ghost Mode is ON. Opening a vaulted chat turns Ghost Mode off.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary
                        )
                    }
                }
            }

            if (threads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No encrypted H.P.S chats stored on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(threads, key = { it.id }) { thread ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.cardColor.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectThread(thread)
                                    onDismiss()
                                }
                                .testTag("hps_vault_item_${thread.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = thread.preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fmt.format(Date(thread.updatedAtMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = HpsTitanium
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteThread(thread.id) },
                                    modifier = Modifier.testTag("hps_vault_delete_${thread.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete encrypted chat",
                                        tint = CrimsonSos
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (confirmShred) {
        AlertDialog(
            onDismissRequest = { confirmShred = false },
            icon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = CrimsonSos) },
            title = { Text("Shred Encrypted Vault?") },
            text = {
                Text("This permanently erases all locally encrypted Eclipse AI 4.5 H.P.S conversations from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmShred = false
                        onShredAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonSos),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hps_vault_shred_confirm_btn")
                ) {
                    Text("Shred All")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmShred = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
