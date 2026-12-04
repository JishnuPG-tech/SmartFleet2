package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertEntity
import com.example.data.local.KeralaCorridors
import com.example.data.local.KeralaHub
import com.example.data.local.ShipmentEntity
import com.example.data.local.ShipmentEventEntity
import com.example.data.local.UserEntity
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
fun AdminFleetCommandScreen(
    shipments: List<ShipmentEntity>,
    eventsByShipment: Map<String, List<ShipmentEventEntity>>,
    users: List<UserEntity>,
    alerts: List<AlertEntity>,
    pendingOutboxCount: Int,
    onResolveAlert: (String) -> Unit,
    onAdminOverrideOtp: (String, String, () -> Unit) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var selectedFilter by remember { mutableStateOf("all") }
    var inspectedShipment by remember { mutableStateOf<ShipmentEntity?>(null) }
    var overrideReason by remember { mutableStateOf("") }

    val activeLoads = shipments.count { it.status in listOf("assigned", "accepted", "loading", "transit", "arriving") }
    val pendingDrivers = users.count { it.role == "driver" && it.status == "pending" }
    val openAlerts = alerts.filter { !it.isResolved }
    val openSosCount = openAlerts.count { it.type == "sos" }

    val filteredShipments = remember(shipments, selectedFilter) {
        when (selectedFilter) {
            "active" -> shipments.filter { it.status in listOf("assigned", "accepted", "loading", "transit", "arriving") }
            "delivered" -> shipments.filter { it.status == "delivered" }
            "issues" -> shipments.filter { it.otpLocked || it.status in listOf("declined", "cancelled") }
            else -> shipments
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VahanKpiTile(
                        title = strings.kpiActiveLoads,
                        value = "$activeLoads",
                        icon = Icons.Filled.LocalShipping,
                        accentColor = colors.brand,
                        modifier = Modifier.weight(1f),
                    )
                    VahanKpiTile(
                        title = strings.kpiPendingDrivers,
                        value = "$pendingDrivers",
                        icon = Icons.Filled.PendingActions,
                        accentColor = colors.statusWarning,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VahanKpiTile(
                        title = strings.kpiOpenSos,
                        value = "$openSosCount",
                        icon = Icons.Filled.Warning,
                        accentColor = if (openSosCount > 0) colors.statusDanger else colors.inkMuted,
                        modifier = Modifier.weight(1f),
                    )
                    VahanKpiTile(
                        title = strings.kpiSyncQueue,
                        value = "$pendingOutboxCount",
                        icon = Icons.Filled.CloudQueue,
                        accentColor = if (pendingOutboxCount > 0) colors.statusWarning else colors.statusSuccess,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (openAlerts.isNotEmpty()) {
            items(openAlerts, key = { it.id }) { alert ->
                val isCritical = alert.severity == "critical"
                VahanCard(borderColor = if (isCritical) colors.statusDanger else colors.statusWarning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VahanStatusChip(
                            label = alert.type,
                            tone = if (isCritical) "sos" else "warning",
                        )
                        TextButton(
                            onClick = { onResolveAlert(alert.id) },
                            modifier = Modifier.testTag("resolve_alert_${alert.id}"),
                        ) {
                            Text(strings.resolveSosAction, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(alert.title, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                    Text(alert.message, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All (${shipments.size})",
                    "active" to "Active ($activeLoads)",
                    "delivered" to "Delivered",
                    "issues" to "Locked / Declined",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("filter_chip_$key"),
                    )
                }
            }
        }

        items(filteredShipments, key = { it.id }) { shp ->
            VahanCard(
                modifier = Modifier
                    .clickable { inspectedShipment = shp }
                    .testTag("shipment_card_${shp.id}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${shp.id} · ${shp.originCode} → ${shp.destCode}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary,
                        )
                        Text(
                            text = "${shp.cargoTitle} · ${shp.weightTons}T",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    VahanStatusChip(
                        label = if (shp.otpLocked) "OTP LOCKED" else shp.status,
                        tone = if (shp.otpLocked) "otp_locked" else shp.status,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${shp.driverName ?: "Unassigned"} · ${shp.truckPlate ?: "--"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.inkMuted,
                    )
                    Text(
                        text = "${shp.totalDistanceKm} KM · ₹${shp.allowanceAmount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.brand,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    inspectedShipment?.let { shp ->
        val latest = shipments.firstOrNull { it.id == shp.id } ?: shp
        val events = eventsByShipment[latest.id].orEmpty()
        AlertDialog(
            onDismissRequest = { inspectedShipment = null },
            title = { Text("${latest.id} · ${latest.originCode} → ${latest.destCode}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CorridorTelemetryMap(
                        shipment = latest,
                        liveGps = null,
                        isTrackingGps = latest.status == "transit",
                        onMapError = onMessage,
                    )
                    Text(
                        text = "${latest.cargoTitle} (${latest.weightTons} T) · Consignee: ${latest.receiverName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkPrimary,
                    )
                    if (latest.otpLocked) {
                        OutlinedTextField(
                            value = overrideReason,
                            onValueChange = { overrideReason = it },
                            label = { Text("Audited OTP Override Reason") },
                            modifier = Modifier.fillMaxWidth().testTag("admin_override_reason_input"),
                        )
                        VahanButton(
                            text = "Authorize Audited Override",
                            style = VahanButtonStyle.WARNING,
                            onClick = {
                                onAdminOverrideOtp(latest.id, overrideReason) {
                                    overrideReason = ""
                                    inspectedShipment = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("admin_override_submit_button"),
                        )
                    }
                    if (events.isNotEmpty()) {
                        ShipmentAuditTimeline(events = events)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedShipment = null }) { Text("Close") }
            },
        )
    }
}

@Composable
fun AdminDispatchScreen(
    drivers: List<UserEntity>,
    onDispatchLoad: (
        origin: KeralaHub,
        destination: KeralaHub,
        cargoTitle: String,
        weightTons: Double,
        receiverName: String,
        receiverPhone: String,
        driver: UserEntity,
        notes: String,
        onSuccess: () -> Unit,
    ) -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current
    val hubs = KeralaCorridors.defaultHubs
    val availableDrivers = drivers.filter { it.role == "driver" && it.status == "available" }

    var origin by remember { mutableStateOf(hubs[0]) }
    var destination by remember { mutableStateOf(hubs[1]) }
    var cargoTitle by remember { mutableStateOf("") }
    var weightInput by remember { mutableStateOf("16.0") }
    var receiverName by remember { mutableStateOf("") }
    var receiverPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDriver by remember(availableDrivers) { mutableStateOf(availableDrivers.firstOrNull()) }

    val estDistance = KeralaCorridors.estimateHighwayDistanceKm(origin, destination)
    val estAllowance = KeralaCorridors.calculateDriverAllowanceInr(estDistance, weightInput.toDoubleOrNull() ?: 12.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(strings.dispatchNewLoadTitle, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)

        VahanCard {
            Text("Origin Hub", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                hubs.forEach { hub ->
                    FilterChip(
                        selected = origin.code == hub.code,
                        onClick = { origin = hub },
                        label = { Text("${hub.code} · ${hub.district}") },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Destination Hub", style = MaterialTheme.typography.labelMedium, color = colors.inkMuted)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                hubs.forEach { hub ->
                    FilterChip(
                        selected = destination.code == hub.code,
                        onClick = { destination = hub },
                        label = { Text("${hub.code} · ${hub.district}") },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.brandContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${origin.code} → ${destination.code} · $estDistance KM",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Est. Allowance: ₹$estAllowance",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.brand,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        VahanCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = cargoTitle,
                    onValueChange = { cargoTitle = it },
                    label = { Text("Cargo Manifest Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_cargo_input"),
                )
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it },
                    label = { Text("Weight (Metric Tons, 0.5 - 60)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_weight_input"),
                )
                OutlinedTextField(
                    value = receiverName,
                    onValueChange = { receiverName = it },
                    label = { Text("Consignee Receiver Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_receiver_name_input"),
                )
                OutlinedTextField(
                    value = receiverPhone,
                    onValueChange = { receiverPhone = it.filter(Char::isDigit).take(10) },
                    label = { Text("Consignee 10-Digit Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_receiver_phone_input"),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Seal Number / Gate Reporting Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("dispatch_notes_input"),
                )
            }
        }

        VahanCard {
            Text(
                text = "Assign Verified Available Driver (${availableDrivers.size})",
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary,
            )
            Spacer(Modifier.height(8.dp))
            if (availableDrivers.isEmpty()) {
                Text(
                    text = "No verified drivers are currently available. Approve pending drivers in the Drivers tab or await trip completion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.statusWarning,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableDrivers.forEach { drv ->
                        val isSelected = selectedDriver?.id == drv.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colors.brandContainer else colors.surfaceSubtle,
                            border = BorderStroke(1.5.dp, if (isSelected) colors.brand else colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDriver = drv }
                                .testTag("select_driver_${drv.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(drv.name, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                    Text(
                                        text = "${drv.vehiclePlate} · ${drv.phone}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = colors.inkSecondary,
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.brand)
                                }
                            }
                        }
                    }
                }
            }
        }

        VahanButton(
            text = strings.dispatchSubmitAction,
            icon = Icons.Filled.AddCircle,
            enabled = selectedDriver != null,
            onClick = {
                val drv = selectedDriver ?: return@VahanButton
                onDispatchLoad(
                    origin,
                    destination,
                    cargoTitle,
                    weightInput.toDoubleOrNull() ?: 0.0,
                    receiverName,
                    receiverPhone,
                    drv,
                    notes,
                ) {
                    cargoTitle = ""
                    receiverName = ""
                    receiverPhone = ""
                    notes = ""
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dispatch_submit_button"),
        )
    }
}

@Composable
fun AdminDriversComplianceScreen(
    drivers: List<UserEntity>,
    onApprove: (String) -> Unit,
    onSetBlocked: (String, Boolean) -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current
    val roster = drivers.filter { it.role == "driver" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(roster, key = { it.id }) { drv ->
            VahanCard(
                borderColor = when (drv.status) {
                    "pending" -> colors.statusWarning
                    "blocked" -> colors.statusDanger
                    else -> colors.border
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(drv.name, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                        Text(
                            text = "${drv.vehiclePlate} · ${drv.licenseNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = colors.inkSecondary,
                        )
                        Text(
                            text = "Mobile: ${drv.phone} · Trips: ${drv.totalTripsCompleted}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkMuted,
                        )
                    }
                    VahanStatusChip(label = drv.status, tone = drv.status)
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (drv.status) {
                        "pending" -> {
                            VahanButton(
                                text = strings.approveDriverAction,
                                icon = Icons.Filled.VerifiedUser,
                                onClick = { onApprove(drv.id) },
                                modifier = Modifier.weight(1f).testTag("approve_driver_${drv.id}"),
                            )
                            VahanButton(
                                text = strings.suspendDriverAction,
                                icon = Icons.Filled.Block,
                                style = VahanButtonStyle.DANGER,
                                onClick = { onSetBlocked(drv.id, true) },
                                modifier = Modifier.weight(1f).testTag("reject_driver_${drv.id}"),
                            )
                        }
                        "blocked" -> {
                            VahanButton(
                                text = strings.reactivateDriverAction,
                                style = VahanButtonStyle.OUTLINE,
                                onClick = { onSetBlocked(drv.id, false) },
                                modifier = Modifier.fillMaxWidth().testTag("reactivate_driver_${drv.id}"),
                            )
                        }
                        else -> {
                            VahanButton(
                                text = strings.suspendDriverAction,
                                icon = Icons.Filled.Block,
                                style = VahanButtonStyle.OUTLINE,
                                onClick = { onSetBlocked(drv.id, true) },
                                modifier = Modifier.fillMaxWidth().testTag("suspend_driver_${drv.id}"),
                            )
                        }
                    }
                }
            }
        }
    }
}
