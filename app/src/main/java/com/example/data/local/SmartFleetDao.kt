package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SmartFleetDao {
    // Users
    @Query("SELECT * FROM users ORDER BY role ASC, name ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    @Query("SELECT * FROM users WHERE UPPER(vehiclePlate) = UPPER(:plate) LIMIT 1")
    suspend fun getUserByPlate(plate: String): UserEntity?

    @Query("SELECT * FROM users WHERE UPPER(licenseNumber) = UPPER(:license) LIMIT 1")
    suspend fun getUserByLicense(license: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUserCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsers(users: List<UserEntity>)

    @Update
    suspend fun updateUser(user: UserEntity)

    // Shipments
    @Query("SELECT * FROM shipments ORDER BY updatedAtMs DESC")
    fun observeAllShipments(): Flow<List<ShipmentEntity>>

    @Query("SELECT * FROM shipments WHERE id = :id LIMIT 1")
    suspend fun getShipmentById(id: String): ShipmentEntity?

    @Query("SELECT COUNT(*) FROM shipments")
    suspend fun getShipmentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShipment(shipment: ShipmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShipments(shipments: List<ShipmentEntity>)

    @Update
    suspend fun updateShipment(shipment: ShipmentEntity)

    // Events
    @Query("SELECT * FROM shipment_events ORDER BY timestampMs ASC")
    fun observeAllEvents(): Flow<List<ShipmentEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: ShipmentEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<ShipmentEventEntity>)

    // POD Records
    @Query("SELECT * FROM pod_records")
    fun observeAllPodRecords(): Flow<List<PodRecordEntity>>

    @Query("SELECT * FROM pod_records WHERE shipmentId = :shipmentId LIMIT 1")
    suspend fun getPodRecord(shipmentId: String): PodRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPodRecord(pod: PodRecordEntity)

    // Telemetry
    @Query("SELECT * FROM telemetry_logs WHERE shipmentId = :shipmentId ORDER BY recordedAtMs DESC LIMIT 30")
    fun observeRecentTelemetryForShipment(shipmentId: String): Flow<List<TelemetryLogEntity>>

    @Query("SELECT * FROM telemetry_logs WHERE syncPending = 1 ORDER BY recordedAtMs ASC LIMIT 50")
    suspend fun getPendingTelemetry(): List<TelemetryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTelemetry(log: TelemetryLogEntity)

    @Query("UPDATE telemetry_logs SET syncPending = 0 WHERE id IN (:ids)")
    suspend fun markTelemetrySynced(ids: List<Long>)

    // Operational Alerts
    @Query("SELECT * FROM operational_alerts ORDER BY isResolved ASC, createdAtMs DESC")
    fun observeAlerts(): Flow<List<AlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: AlertEntity)

    @Query("UPDATE operational_alerts SET isResolved = 1, resolvedBy = :resolvedBy WHERE id = :alertId")
    suspend fun resolveAlert(alertId: String, resolvedBy: String)

    // Hubs
    @Query("SELECT * FROM hubs WHERE isActive = 1 ORDER BY name ASC")
    fun observeAllHubs(): Flow<List<HubEntity>>

    @Query("SELECT COUNT(*) FROM hubs")
    suspend fun getHubCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHubs(hubs: List<HubEntity>)

    // Durable Sync Outbox
    @Query("SELECT * FROM sync_outbox ORDER BY createdAtMs ASC")
    fun observeOutbox(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT * FROM sync_outbox ORDER BY createdAtMs ASC")
    suspend fun getPendingOutbox(): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutbox(item: SyncOutboxEntity): Long

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteOutboxItem(id: Long)

    @Query("UPDATE sync_outbox SET retryCount = retryCount + 1, lastError = :error WHERE id = :id")
    suspend fun markOutboxRetry(id: Long, error: String)
}
