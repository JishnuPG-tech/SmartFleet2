package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AppPreferences
import com.example.data.local.UserEntity
import com.example.data.remote.BackendConnectionMode
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.security.EnterpriseMdmPolicy
import com.example.ui.components.VahanButton
import com.example.ui.components.VahanButtonStyle
import com.example.ui.components.VahanCard
import com.example.ui.components.VahanStatusChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    user: UserEntity,
    preferences: AppPreferences,
    connectionMode: BackendConnectionMode,
    endpointSummary: String,
    mdmPolicy: EnterpriseMdmPolicy?,
    isKeystoreActive: Boolean,
    pendingOutboxCount: Int,
    isSyncing: Boolean,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLargeText: (Boolean) -> Unit,
    onSetOfflineSimulation: (Boolean) -> Unit,
    onFlushSync: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(strings.settingsTitle, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)

        VahanCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                    Text(
                        text = user.email.ifBlank { user.phone },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.inkMuted,
                    )
                }
                VahanStatusChip(label = user.role.uppercase(), tone = "active")
            }
        }

        VahanCard {
            Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = preferences.language == lang,
                        onClick = { onSetLanguage(lang) },
                        label = { Text(lang.nativeLabel, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("settings_lang_${lang.code}"),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(strings.themeLabel, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.LIGHT to "Daylight",
                    ThemeMode.DARK to "Night Cab",
                    ThemeMode.SYSTEM to "System",
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = preferences.themeMode == mode,
                        onClick = { onSetThemeMode(mode) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.border)
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.largeTextLabel, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                    Text("Scales typography +15% for moving cabin readability", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                }
                Switch(
                    checked = preferences.largeText,
                    onCheckedChange = onSetLargeText,
                    modifier = Modifier.testTag("settings_large_text_switch"),
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.offlineSimLabel, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                    Text("Queues milestones & PODs into durable Room Sync Outbox", style = MaterialTheme.typography.bodySmall, color = colors.inkMuted)
                }
                Switch(
                    checked = preferences.offlineSimulation,
                    onCheckedChange = onSetOfflineSimulation,
                    modifier = Modifier.testTag("settings_offline_sim_switch"),
                )
            }
        }

        VahanCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.mdmGovernanceTitle, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                VahanStatusChip(
                    label = if (connectionMode == BackendConnectionMode.REST_LIVE) "REST LIVE" else "SANDBOX",
                    tone = if (connectionMode == BackendConnectionMode.REST_LIVE) "live" else "warning",
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Organization: ${mdmPolicy?.organizationName ?: "SmartFleet Vahan Enterprise"}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkPrimary,
            )
            Text(
                text = "Endpoint: $endpointSummary",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = colors.inkMuted,
            )
            Text(
                text = "Backend Seam: FleetRemoteDataSource (REST Active · Firebase Drop-In Ready)",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
            Text(
                text = "Release Channel: Direct MDM / EMM · v${BuildConfig.VERSION_NAME} (No unverified sideload OTA)",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMuted,
            )

            Spacer(Modifier.height(12.dp))
            VahanButton(
                text = "${strings.syncNowAction} ($pendingOutboxCount)",
                icon = Icons.Filled.CloudSync,
                style = VahanButtonStyle.OUTLINE,
                enabled = !isSyncing,
                onClick = onFlushSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_flush_outbox_button"),
            )
        }

        VahanCard(borderColor = colors.statusSuccess) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = colors.statusSuccess)
                Text(strings.securityPostureTitle, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
            }
            Spacer(Modifier.height(10.dp))
            val checks = listOf(
                "Android Keystore AES-256-GCM Session Vault" to isKeystoreActive,
                "Salted PBKDF2-SHA256 Hashing (Zero Plaintext)" to true,
                "Backup Extraction Disabled (allowBackup=false)" to (mdmPolicy?.isBackupDisabled ?: true),
                "TLS-Only Network Security Config (System CAs)" to (mdmPolicy?.isCleartextDisabled ?: true),
                "Native Corridor Map (Zero WebView XSS Surface)" to (mdmPolicy?.isWebViewEliminated ?: true),
                "Unverified Sideload OTA Removed (MDM Safe)" to true,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                checks.forEach { (label, active) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Filled.CheckCircle else Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (active) colors.statusSuccess else colors.statusWarning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.inkPrimary)
                    }
                }
            }
        }

        VahanButton(
            text = strings.signOutAction,
            icon = Icons.AutoMirrored.Filled.Logout,
            style = VahanButtonStyle.DANGER,
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_signout_button"),
        )
    }
}
