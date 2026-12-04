package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val role: String, // "admin" | "driver"
    val name: String,
    val phone: String,
    val email: String = "",
    val credentialHash: String = "", // PBKDF2-HMAC-SHA256 only; never plaintext
    val company: String = "",
    val hub: String = "",
    val vehiclePlate: String = "",
    val licenseNumber: String = "",
    val status: String = "available", // "pending" | "available" | "on_trip" | "blocked" | "active"
    val online: Boolean = false,
    val totalTripsCompleted: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shipments")
data class ShipmentEntity(
    @PrimaryKey val id: String,
    val code: String,
    val originCity: String,
    val originCode: String,
    val originLat: Double,
    val originLng: Double,
    val destCity: String,
    val destCode: String,
    val destLat: Double,
    val destLng: Double,
    val cargoTitle: String,
    val weightTons: Double,
    val receiverName: String,
    val receiverPhone: String,
    val notes: String = "",
    val driverId: String? = null,
    val driverName: String? = null,
    val truckPlate: String? = null,
    val status: String = "assigned",
    val progress: Float = 0.05f,
    val totalDistanceKm: Int = 180,
    val allowanceAmount: Int = 2400,
    val isPaid: Boolean = false,
    val otpHash: String = "", // Salted PBKDF2 hash of consignee OTP (never plaintext)
    val otpHintLastDigit: String = "", // Display-safe audit suffix only
    val otpAttempts: Int = 0,
    val otpLocked: Boolean = false,
    val declineReason: String? = null,
    val overrideReason: String? = null,
    val syncPending: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shipment_events")
data class ShipmentEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shipmentId: String,
    val type: String,
    val text: String,
    val actorName: String = "System",
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pod_records")
data class PodRecordEntity(
    @PrimaryKey val shipmentId: String,
    val verificationMethod: String, // "OTP_SERVER" | "OTP_OFFLINE_HASH" | "ADMIN_OVERRIDE"
    val photoPath: String,
    val signatureSvg: String,
    val recipientName: String,
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncPending: Boolean = true,
)

@Entity(tableName = "telemetry_logs")
data class TelemetryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shipmentId: String,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val heading: Double,
    val accuracyMeters: Float,
    val recordedAtMs: Long = System.currentTimeMillis(),
    val syncPending: Boolean = true,
)

@Entity(tableName = "operational_alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    val type: String, // "sos" | "otp_locked" | "driver_approval" | "sync_error"
    val severity: String, // "critical" | "warning" | "info"
    val title: String,
    val message: String,
    val shipmentId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isResolved: Boolean = false,
    val resolvedBy: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "hubs")
data class HubEntity(
    @PrimaryKey val code: String,
    val name: String,
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val isActive: Boolean = true,
)

/**
 * Durable offline mutation outbox ensuring zero lost milestones, PODs, or alerts in highway dead zones.
 */
@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // "SHIPMENT_CREATE" | "SHIPMENT_STATUS" | "POD_SUBMIT" | "ALERT_SOS" | "DRIVER_APPROVE"
    val entityId: String,
    val payloadJson: String,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class KeralaHub(
    val code: String,
    val name: String,
    val district: String,
    val lat: Double,
    val lng: Double,
)

object KeralaCorridors {
    val defaultHubs: List<KeralaHub> = listOf(
        KeralaHub("COK", "Kochi Marine Terminal", "Ernakulam", 9.9312, 76.2673),
        KeralaHub("KKD", "Kozhikode Freight Hub", "Kozhikode", 11.2588, 75.7804),
        KeralaHub("TRV", "Vizhinjam Port Depot", "Thiruvananthapuram", 8.5241, 76.9366),
        KeralaHub("TCR", "Thrissur NH-544 Yard", "Thrissur", 10.5276, 76.2144),
        KeralaHub("PKD", "Palakkad Walayar Gate", "Palakkad", 10.7867, 76.6548),
        KeralaHub("KNR", "Kannur Coastal Hub", "Kannur", 11.8745, 75.3704),
        KeralaHub("KLM", "Kollam Port Logistics", "Kollam", 8.8932, 76.6141),
        KeralaHub("BLR", "Bengaluru Whitefield EPIP", "Bengaluru", 12.9698, 77.7500),
    )

    fun estimateHighwayDistanceKm(origin: KeralaHub, dest: KeralaHub): Int {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(dest.lat - origin.lat)
        val dLng = Math.toRadians(dest.lng - origin.lng)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(origin.lat)) * cos(Math.toRadians(dest.lat)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val straightKm = earthRadiusKm * c
        // NH-66 / NH-544 road tortuosity factor (~1.28x straight-line distance)
        return (straightKm * 1.28).roundToInt().coerceAtLeast(18)
    }

    fun calculateDriverAllowanceInr(distanceKm: Int, weightTons: Double): Int {
        val baseRate = 900
        val distanceRate = distanceKm * 8
        val tonnageBonus = (weightTons * 25).roundToInt()
        return ((baseRate + distanceRate + tonnageBonus) / 50) * 50
    }
}
