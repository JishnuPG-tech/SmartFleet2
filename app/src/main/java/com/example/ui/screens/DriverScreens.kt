package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ShipmentEntity
import com.example.data.local.ShipmentEventEntity
import com.example.data.local.UserEntity
import com.example.hardware.GpsReading
import com.example.i18n.LocalAppStrings
import com.example.ui.components.CorridorTelemetryMap
import com.example.ui.components.ShipmentAuditTimeline
import com.example.ui.components.VahanButton
import com.example.ui.components.VahanButtonStyle
import com.example.ui.components.VahanCard
import com.example.ui.components.VahanKpiTile
import com.example.ui.components.VahanStatusChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors

@Composable
fun DriverActiveTripScreen(
    driver: UserEntity,
    activeShipment: ShipmentEntity?,
    events: List<ShipmentEventEntity>,
    liveGps: GpsReading?,
    isTrackingGps: Boolean,
    hasLocationPermission: Boolean,
    pendingOutboxCount: Int,
    onPermissionResult: () -> Unit,
    onStartGps: (String) -> Unit,
    onAdvanceMilestone: (String, String, String, String?) -> Unit,
    onStartPodWizard: (String) -> Unit,
    onTriggerSos: (ShipmentEntity?) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var showDeclineDialog by remember { mutableStateOf(false) }
    var declineReason by remember { mutableStateOf("") }
    var showSosDialog by remember { mutableStateOf(false) }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        onPermissionResult()
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted && activeShipment != null) {
            onStartGps(activeShipment.id)
        } else {
            onMessage("Location permission denied. Highway telemetry remains offline.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Driver Header Strip
        item {
            VahanCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(driver.name, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                        Text(
                            text = "${driver.vehiclePlate.ifBlank { "UNASSIGNED" }} · ${driver.licenseNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = colors.inkMuted,
                        )
                    }
                    VahanStatusChip(
                        label = if (pendingOutboxCount > 0) "$pendingOutboxCount QUEUED" else driver.status,
                        tone = if (pendingOutboxCount > 0) "queued" else driver.status,
                    )
                }
            }
        }

        if (activeShipment == null) {
            item {
                VahanCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = colors.brand,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(strings.noActiveLoadTitle, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                        Text(strings.noActiveLoadBody, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    }
                }
            }
        } else {
            // Active Corridor & Native Vector Telemetry Map
            item {
                VahanCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeShipment.id,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = colors.brand,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${activeShipment.originCode} → ${activeShipment.destCode}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.inkPrimary,
                            )
                        }
                        VahanStatusChip(label = activeShipment.status, tone = activeShipment.status)
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${activeShipment.cargoTitle} · ${activeShipment.weightTons} T · ₹${activeShipment.allowanceAmount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Consignee: ${activeShipment.receiverName} (${activeShipment.receiverPhone})",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkMuted,
                    )
                    if (activeShipment.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = activeShipment.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.statusInfo,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    CorridorTelemetryMap(
                        shipment = activeShipment,
                        liveGps = liveGps,
                        isTrackingGps = isTrackingGps,
                        onMapError = onMessage,
                    )

                    // Just-in-Time Contextual GPS Permission Prompt
                    if (!isTrackingGps) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceSubtle,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(strings.gpsPermissionTitle, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text(strings.gpsPermissionBody, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                                VahanButton(
                                    text = strings.enableLiveGps,
                                    icon = Icons.Filled.GpsFixed,
                                    style = VahanButtonStyle.OUTLINE,
                                    onClick = {
                                        if (hasLocationPermission) {
                                            onStartGps(activeShipment.id)
                                        } else {
                                            gpsPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                ),
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("driver_enable_gps_button"),
                                )
                            }
                        }
                    }
                }
            }

            // Primary High-Visibility Milestone Action Controls
            item {
                VahanCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (activeShipment.status) {
                            "assigned" -> {
                                VahanButton(
                                    text = strings.acceptLoad,
                                    icon = Icons.Filled.CheckCircle,
                                    onClick = {
                                        onAdvanceMilestone(
                                            activeShipment.id,
                                            "accepted",
                                            "Driver accepted load assignment and confirmed dispatch manifest.",
                                            null,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_accept_load_button"),
                                )
                                VahanButton(
                                    text = strings.declineLoad,
                                    style = VahanButtonStyle.OUTLINE,
                                    onClick = { showDeclineDialog = true },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_decline_load_button"),
                                )
                            }
                            "accepted" -> {
                                VahanButton(
                                    text = strings.startLoading,
                                    icon = Icons.Filled.LocalShipping,
                                    onClick = {
                                        onAdvanceMilestone(
                                            activeShipment.id,
                                            "loading",
                                            "Cargo loading & dock sealing started at ${activeShipment.originCode}.",
                                            null,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_start_loading_button"),
                                )
                            }
                            "loading" -> {
                                VahanButton(
                                    text = strings.startTransit,
                                    icon = Icons.Filled.PlayArrow,
                                    onClick = {
                                        onAdvanceMilestone(
                                            activeShipment.id,
                                            "transit",
                                            "Departed ${activeShipment.originCode} on freight corridor.",
                                            null,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_start_transit_button"),
                                )
                            }
                            "transit" -> {
                                VahanButton(
                                    text = strings.markArriving,
                                    icon = Icons.Filled.GpsFixed,
                                    style = VahanButtonStyle.WARNING,
                                    onClick = {
                                        onAdvanceMilestone(
                                            activeShipment.id,
                                            "arriving",
                                            "Approaching destination terminal ${activeShipment.destCode}.",
                                            null,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_mark_arriving_button"),
                                )
                                VahanButton(
                                    text = strings.completePod,
                                    icon = Icons.Filled.VerifiedUser,
                                    onClick = { onStartPodWizard(activeShipment.id) },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_open_pod_button"),
                                )
                            }
                            "arriving" -> {
                                VahanButton(
                                    text = strings.completePod,
                                    icon = Icons.Filled.VerifiedUser,
                                    onClick = { onStartPodWizard(activeShipment.id) },
                                    modifier = Modifier.fillMaxWidth().testTag("driver_open_pod_button"),
                                )
                            }
                        }
                    }
                }
            }

            // Audit Milestone Log
            if (events.isNotEmpty()) {
                item {
                    VahanCard {
                        Text(
                            text = "Trip Audit Log",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        ShipmentAuditTimeline(events = events)
                    }
                }
            }
        }

        // Deliberate Confirm Emergency SOS Bar
        item {
            VahanButton(
                text = strings.sosButtonLabel,
                icon = Icons.Filled.Warning,
                style = VahanButtonStyle.DANGER,
                onClick = { showSosDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_sos_button"),
            )
        }
    }

    if (showDeclineDialog && activeShipment != null) {
        AlertDialog(
            onDismissRequest = { showDeclineDialog = false },
            title = { Text(strings.declineLoad) },
            text = {
                OutlinedTextField(
                    value = declineReason,
                    onValueChange = { declineReason = it },
                    label = { Text("Reason (mandatory for audit)") },
                    modifier = Modifier.fillMaxWidth().testTag("decline_reason_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (declineReason.trim().length >= 4) {
                            onAdvanceMilestone(
                                activeShipment.id,
                                "declined",
                                "Driver declined load: ${declineReason.trim()}",
                                declineReason.trim(),
                            )
                            declineReason = ""
                            showDeclineDialog = false
                        }
                    },
                ) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeclineDialog = false }) { Text(strings.cancelLabel) }
            },
        )
    }

    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.statusDanger) },
            title = { Text(strings.sosConfirmTitle) },
            text = { Text(strings.sosConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSosDialog = false
                        onTriggerSos(activeShipment)
                    },
                    modifier = Modifier.testTag("confirm_sos_broadcast_button"),
                ) {
                    Text(strings.sosSendNow, color = colors.statusDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSosDialog = false }) { Text(strings.cancelLabel) }
            },
        )
    }
}

@Composable
fun DriverEarningsScreen(
    driver: UserEntity,
    shipments: List<ShipmentEntity>,
) {
    val colors = LocalVahanColors.current
    val myShipments = shipments.filter { it.driverId == driver.id }
    val delivered = myShipments.filter { it.status == "delivered" }
    val totalAllowance = delivered.sumOf { it.allowanceAmount }
    val totalDistance = delivered.sumOf { it.totalDistanceKm }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VahanKpiTile(
                    title = "Settled Trips",
                    value = "${driver.totalTripsCompleted + delivered.size}",
                    icon = Icons.Filled.CheckCircle,
                    accentColor = colors.statusSuccess,
                    modifier = Modifier.weight(1f),
                )
                VahanKpiTile(
                    title = "Allowances",
                    value = "₹$totalAllowance",
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = colors.brand,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            VahanCard {
                Text("Logged Corridor Distance", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$totalDistance KM verified in current ledger",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = colors.inkPrimary,
                )
            }
        }

        items(myShipments, key = { it.id }) { shp ->
            VahanCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${shp.id} · ${shp.originCode} → ${shp.destCode}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                        )
                        Text(
                            text = "${shp.cargoTitle} · ${shp.totalDistanceKm} KM",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${shp.allowanceAmount}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = colors.brand,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        VahanStatusChip(label = shp.status, tone = shp.status)
                    }
                }
            }
        }
    }
}
