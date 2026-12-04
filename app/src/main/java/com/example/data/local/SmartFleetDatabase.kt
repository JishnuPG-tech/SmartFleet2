package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.security.CredentialHasher

@Database(
    entities = [
        UserEntity::class,
        ShipmentEntity::class,
        ShipmentEventEntity::class,
        PodRecordEntity::class,
        TelemetryLogEntity::class,
        AlertEntity::class,
        HubEntity::class,
        SyncOutboxEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SmartFleetDatabase : RoomDatabase() {
    abstract fun dao(): SmartFleetDao

    companion object {
        @Volatile
        private var instance: SmartFleetDatabase? = null

        fun getInstance(context: Context): SmartFleetDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartFleetDatabase::class.java,
                    "smartfleet_vahan_enterprise.db",
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

/**
 * Populates regional freight hubs and clearly separated local sandbox evaluation profiles
 * ONLY when operating without a live corporate backend endpoint. Zero plaintext credentials.
 */
object SmartFleetSeedData {
    // Sandbox-only evaluation OTP documented exclusively for offline UI testing
    const val SANDBOX_EVAL_OTP = "4829"

    suspend fun seedHubsAndSandboxIfEmpty(dao: SmartFleetDao, includeSandboxProfiles: Boolean) {
        if (dao.getHubCount() == 0) {
            dao.upsertHubs(
                KeralaCorridors.defaultHubs.map {
                    HubEntity(
                        code = it.code,
                        name = it.name,
                        district = it.district,
                        latitude = it.lat,
                        longitude = it.lng,
                    )
                },
            )
        }

        if (!includeSandboxProfiles) return

        if (dao.getUserCount() == 0) {
            val now = System.currentTimeMillis()
            val sandboxUsers = listOf(
                UserEntity(
                    id = "admin-dispatch-01",
                    role = "admin",
                    name = "Arjun Menon",
                    phone = "9847001001",
                    email = "dispatch@vahan.local",
                    credentialHash = CredentialHasher.hash("Dispatch#2026"),
                    company = "SmartFleet Vahan Enterprise",
                    hub = "Kochi Marine Terminal",
                    status = "active",
                    online = true,
                    updatedAtMs = now,
                ),
                UserEntity(
                    id = "driver-nh66-01",
                    role = "driver",
                    name = "Raju Krishnan",
                    phone = "9847002002",
                    email = "raju.driver@vahan.local",
                    credentialHash = CredentialHasher.hash("Driver#2026"),
                    vehiclePlate = "KL-07-CD-5678",
                    licenseNumber = "KL07-2022004192",
                    status = "on_trip",
                    online = true,
                    totalTripsCompleted = 42,
                    updatedAtMs = now,
                ),
                UserEntity(
                    id = "driver-nh544-02",
                    role = "driver",
                    name = "Abdul Latheef",
                    phone = "9847003003",
                    email = "abdul.driver@vahan.local",
                    credentialHash = CredentialHasher.hash("Driver#2026"),
                    vehiclePlate = "KL-09-EF-4410",
                    licenseNumber = "KL09-2021008814",
                    status = "available",
                    online = true,
                    totalTripsCompleted = 31,
                    updatedAtMs = now,
                ),
                UserEntity(
                    id = "driver-pending-03",
                    role = "driver",
                    name = "Suresh Babu",
                    phone = "9847004004",
                    email = "suresh.driver@vahan.local",
                    credentialHash = CredentialHasher.hash("Driver#2026"),
                    vehiclePlate = "KL-11-GH-7721",
                    licenseNumber = "KL11-2024001129",
                    status = "pending",
                    online = false,
                    totalTripsCompleted = 0,
                    updatedAtMs = now,
                ),
            )
            dao.upsertUsers(sandboxUsers)
        }

        if (dao.getShipmentCount() == 0) {
            val now = System.currentTimeMillis()
            val hashedOtp = CredentialHasher.hash(SANDBOX_EVAL_OTP)
            val shipments = listOf(
                ShipmentEntity(
                    id = "SHP-2026-101",
                    code = "101",
                    originCity = "Kochi Marine Terminal",
                    originCode = "COK",
                    originLat = 9.9312,
                    originLng = 76.2673,
                    destCity = "Kozhikode Freight Hub",
                    destCode = "KKD",
                    destLat = 11.2588,
                    destLng = 75.7804,
                    cargoTitle = "Industrial Switchgear & Cold-Chain Panels",
                    weightTons = 18.5,
                    receiverName = "Meera Nair (KKD Yard)",
                    receiverPhone = "9847009100",
                    notes = "Priority NH-66 Express Corridor · Seal #KL882",
                    driverId = "driver-nh66-01",
                    driverName = "Raju Krishnan",
                    truckPlate = "KL-07-CD-5678",
                    status = "transit",
                    progress = 0.56f,
                    totalDistanceKm = 188,
                    allowanceAmount = 2850,
                    isPaid = false,
                    otpHash = hashedOtp,
                    otpHintLastDigit = "9",
                    updatedAtMs = now - 900_000L,
                ),
                ShipmentEntity(
                    id = "SHP-2026-102",
                    code = "102",
                    originCity = "Thrissur NH-544 Yard",
                    originCode = "TCR",
                    originLat = 10.5276,
                    originLng = 76.2144,
                    destCity = "Palakkad Walayar Gate",
                    destCode = "PKD",
                    destLat = 10.7867,
                    destLng = 76.6548,
                    cargoTitle = "Precision Auto Components",
                    weightTons = 14.0,
                    receiverName = "Vinod Thomas",
                    receiverPhone = "9847009200",
                    notes = "Dock Gate B reporting before 18:00 IST",
                    driverId = "driver-nh544-02",
                    driverName = "Abdul Latheef",
                    truckPlate = "KL-09-EF-4410",
                    status = "assigned",
                    progress = 0.05f,
                    totalDistanceKm = 68,
                    allowanceAmount = 1800,
                    isPaid = false,
                    otpHash = hashedOtp,
                    otpHintLastDigit = "9",
                    updatedAtMs = now - 300_000L,
                ),
            )
            dao.upsertShipments(shipments)

            dao.insertEvents(
                listOf(
                    ShipmentEventEntity(
                        shipmentId = "SHP-2026-101",
                        type = "assigned",
                        text = "Dispatched from Kochi Marine Terminal to Raju Krishnan (KL-07-CD-5678)",
                        actorName = "Arjun Menon",
                        timestampMs = now - 14_400_000L,
                    ),
                    ShipmentEventEntity(
                        shipmentId = "SHP-2026-101",
                        type = "loading",
                        text = "Cargo manifest sealed (18.5 T) and weighed at Gate 4",
                        actorName = "Raju Krishnan",
                        timestampMs = now - 10_800_000L,
                    ),
                    ShipmentEventEntity(
                        shipmentId = "SHP-2026-101",
                        type = "transit",
                        text = "Departed via NH-66 Freight Corridor · Telemetry active",
                        actorName = "Raju Krishnan",
                        timestampMs = now - 3_600_000L,
                    ),
                    ShipmentEventEntity(
                        shipmentId = "SHP-2026-102",
                        type = "assigned",
                        text = "Assigned to Abdul Latheef (KL-09-EF-4410) · Awaiting driver acceptance",
                        actorName = "Arjun Menon",
                        timestampMs = now - 300_000L,
                    ),
                ),
            )
        }
    }
}
