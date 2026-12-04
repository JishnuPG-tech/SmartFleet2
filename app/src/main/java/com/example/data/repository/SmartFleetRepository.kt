package com.example.data.repository

import com.example.data.local.AlertEntity
import com.example.data.local.HubEntity
import com.example.data.local.KeralaCorridors
import com.example.data.local.KeralaHub
import com.example.data.local.PodRecordEntity
import com.example.data.local.ShipmentEntity
import com.example.data.local.ShipmentEventEntity
import com.example.data.local.SmartFleetDao
import com.example.data.local.SmartFleetSeedData
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TelemetryLogEntity
import com.example.data.local.UserEntity
import com.example.data.remote.BackendConnectionMode
import com.example.data.remote.FleetRemoteDataSource
import com.example.data.remote.PodUploadDto
import com.example.data.remote.RegisterDriverRequestDto
import com.example.data.remote.ShipmentStatusPatchDto
import com.example.data.remote.SosAlertDto
import com.example.data.remote.TelemetryPingDto
import com.example.domain.ApiResult
import com.example.domain.DomainValidators
import com.example.domain.ShipmentStateMachine
import com.example.security.CredentialHasher
import com.example.security.KeystoreSessionVault
import com.example.security.SecureSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

data class OtpVerificationResult(
    val verified: Boolean,
    val locked: Boolean,
    val remainingAttempts: Int,
)

data class SyncFlushReport(
    val flushedCount: Int,
    val remainingCount: Int,
    val lastError: String? = null,
)

/**
 * Offline-First Single Source of Truth repository uniting Room, durable SyncOutboxEntity,
 * KeystoreSessionVault, PBKDF2 hashing, domain state-machine guards, and FleetRemoteDataSource.
 */
class SmartFleetRepository(
    private val dao: SmartFleetDao,
    private val remoteDataSource: FleetRemoteDataSource,
    private val sessionVault: KeystoreSessionVault,
) {
    val connectionMode: BackendConnectionMode get() = remoteDataSource.connectionMode
    val endpointSummary: String get() = remoteDataSource.endpointSummary

    val usersFlow: Flow<List<UserEntity>> = dao.observeAllUsers()
    val shipmentsFlow: Flow<List<ShipmentEntity>> = dao.observeAllShipments()
    val eventsFlow: Flow<List<ShipmentEventEntity>> = dao.observeAllEvents()
    val podRecordsFlow: Flow<List<PodRecordEntity>> = dao.observeAllPodRecords()
    val alertsFlow: Flow<List<AlertEntity>> = dao.observeAlerts()
    val hubsFlow: Flow<List<HubEntity>> = dao.observeAllHubs()
    val outboxFlow: Flow<List<SyncOutboxEntity>> = dao.observeOutbox()

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val isSandbox = connectionMode == BackendConnectionMode.OFFLINE_SANDBOX
        SmartFleetSeedData.seedHubsAndSandboxIfEmpty(dao, includeSandboxProfiles = isSandbox)
    }

    fun getActiveSession(): SecureSession? = sessionVault.readSession()

    suspend fun getUserById(userId: String): UserEntity? = withContext(Dispatchers.IO) {
        dao.getUserById(userId)
    }

    suspend fun authenticate(identifierInput: String, passwordInput: String): ApiResult<UserEntity> =
        withContext(Dispatchers.IO) {
            val cleanIdentifier = identifierInput.trim()
            val cleanPassword = passwordInput.trim()
            if (cleanIdentifier.isEmpty() || cleanPassword.isEmpty()) {
                return@withContext ApiResult.ValidationError("Enter your credentials to sign in.")
            }

            val isEmail = cleanIdentifier.contains("@")
            if (isEmail && !DomainValidators.isValidEmail(cleanIdentifier)) {
                return@withContext ApiResult.ValidationError("Enter a valid corporate email address.")
            }
            if (!isEmail && !DomainValidators.isValidPhone(cleanIdentifier)) {
                return@withContext ApiResult.ValidationError("Enter a valid 10-digit Indian mobile number.")
            }

            // 1. Live Enterprise REST backend path
            if (connectionMode == BackendConnectionMode.REST_LIVE) {
                val remoteResult = if (isEmail) {
                    remoteDataSource.loginAdmin(cleanIdentifier.lowercase(), cleanPassword)
                } else {
                    remoteDataSource.loginDriver(DomainValidators.normalizePhone(cleanIdentifier), cleanPassword)
                }

                when (remoteResult) {
                    is ApiResult.Success -> {
                        val dto = remoteResult.data
                        val remoteUser = dto.user
                        val token = dto.accessToken
                        if (remoteUser == null || token.isNullOrBlank()) {
                            return@withContext ApiResult.ServerError(500, "Server returned incomplete session token.")
                        }
                        val normalizedRole = if (remoteUser.role in listOf("super_admin", "dispatcher", "admin")) {
                            "admin"
                        } else {
                            "driver"
                        }
                        val mappedStatus = mapRemoteStatus(remoteUser.status)
                        if (mappedStatus == "blocked") {
                            return@withContext ApiResult.Unauthorized("Account suspended. Contact fleet administration.")
                        }

                        // Hash locally via PBKDF2 ONLY for offline continuity; never store plaintext password
                        val mappedUser = UserEntity(
                            id = remoteUser.id,
                            role = normalizedRole,
                            name = remoteUser.name,
                            phone = DomainValidators.normalizePhone(remoteUser.phone),
                            email = remoteUser.email,
                            credentialHash = CredentialHasher.hash(cleanPassword),
                            company = if (normalizedRole == "admin") "SmartFleet Vahan Enterprise" else "",
                            hub = if (normalizedRole == "admin") "Kochi Marine Terminal" else "",
                            vehiclePlate = remoteUser.plate.orEmpty(),
                            licenseNumber = remoteUser.license.orEmpty(),
                            status = mappedStatus,
                            online = mappedStatus != "pending",
                        )
                        dao.upsertUser(mappedUser)

                        val now = System.currentTimeMillis()
                        val ttlMs = (dto.expiresIn ?: 86_400L) * 1000L
                        sessionVault.saveSession(
                            SecureSession(
                                userId = mappedUser.id,
                                role = mappedUser.role,
                                accessToken = token,
                                issuedAtMs = now,
                                expiresAtMs = now + ttlMs,
                            ),
                        )
                        return@withContext ApiResult.Success(mappedUser)
                    }
                    is ApiResult.Unauthorized -> return@withContext remoteResult
                    is ApiResult.ValidationError -> return@withContext remoteResult
                    is ApiResult.Conflict -> return@withContext remoteResult
                    is ApiResult.ServerError -> return@withContext remoteResult
                    is ApiResult.NetworkError -> {
                        // Fall through to salted PBKDF2 offline verification ONLY if already provisioned locally
                    }
                }
            }

            // 2. Offline / Local Sandbox PBKDF2 verification (ZERO plaintext comparison)
            val localUser = if (isEmail) {
                dao.getUserByEmail(cleanIdentifier.lowercase())
            } else {
                dao.getUserByPhone(DomainValidators.normalizePhone(cleanIdentifier))
            } ?: return@withContext ApiResult.Unauthorized("Invalid credentials or account not registered.")

            if (localUser.status == "blocked") {
                return@withContext ApiResult.Unauthorized("Account suspended. Contact fleet administration.")
            }

            if (!CredentialHasher.verify(cleanPassword, localUser.credentialHash)) {
                return@withContext ApiResult.Unauthorized("Invalid credentials.")
            }

            val now = System.currentTimeMillis()
            sessionVault.saveSession(
                SecureSession(
                    userId = localUser.id,
                    role = localUser.role,
                    accessToken = "offline_session_${UUID.randomUUID()}",
                    issuedAtMs = now,
                    expiresAtMs = now + 24L * 60L * 60L * 1000L,
                ),
            )
            ApiResult.Success(localUser)
        }

    suspend fun registerDriver(
        fullName: String,
        phone: String,
        vehiclePlate: String,
        licenseNumber: String,
        password: String,
    ): ApiResult<UserEntity> = withContext(Dispatchers.IO) {
        val cleanName = fullName.trim()
        val cleanPhone = DomainValidators.normalizePhone(phone)
        val cleanPlate = DomainValidators.normalizeVehiclePlate(vehiclePlate)
        val cleanLicense = DomainValidators.normalizeLicense(licenseNumber)

        if (cleanName.length < 2) return@withContext ApiResult.ValidationError("Enter driver full name.")
        if (!DomainValidators.isValidPhone(cleanPhone)) return@withContext ApiResult.ValidationError("Enter a valid 10-digit mobile number.")
        if (!DomainValidators.isValidVehiclePlate(cleanPlate)) return@withContext ApiResult.ValidationError("Use valid vehicle plate format (e.g. KL-07-CD-5678).")
        if (!DomainValidators.isValidLicense(cleanLicense)) return@withContext ApiResult.ValidationError("Enter a valid driving license number.")
        if (!DomainValidators.isValidPassword(password)) return@withContext ApiResult.ValidationError("Password must be 8+ characters with letters and numbers.")

        // Duplicate checks locally
        if (dao.getUserByPhone(cleanPhone) != null) {
            return@withContext ApiResult.Conflict("Mobile number is already registered.")
        }
        if (dao.getUserByPlate(cleanPlate) != null) {
            return@withContext ApiResult.Conflict("Vehicle registration plate is already registered.")
        }
        if (dao.getUserByLicense(cleanLicense) != null) {
            return@withContext ApiResult.Conflict("Driving license number is already registered.")
        }

        var resolvedId = "drv_${UUID.randomUUID().toString().take(8)}"
        var sessionToken = "offline_pending_${UUID.randomUUID()}"

        if (connectionMode == BackendConnectionMode.REST_LIVE) {
            val remote = remoteDataSource.registerDriver(
                RegisterDriverRequestDto(
                    fullName = cleanName,
                    phone = cleanPhone,
                    password = password.trim(),
                    vehicleReg = cleanPlate,
                    licenceNo = cleanLicense,
                ),
            )
            when (remote) {
                is ApiResult.Success -> {
                    remote.data.user?.id?.takeIf { it.isNotBlank() }?.let { resolvedId = it }
                    remote.data.accessToken?.takeIf { it.isNotBlank() }?.let { sessionToken = it }
                }
                is ApiResult.Conflict -> return@withContext remote
                is ApiResult.ValidationError -> return@withContext remote
                is ApiResult.Unauthorized -> return@withContext remote
                is ApiResult.ServerError -> return@withContext remote
                is ApiResult.NetworkError -> return@withContext remote
            }
        }

        val created = UserEntity(
            id = resolvedId,
            role = "driver",
            name = cleanName,
            phone = cleanPhone,
            credentialHash = CredentialHasher.hash(password.trim()),
            vehiclePlate = cleanPlate,
            licenseNumber = cleanLicense,
            status = "pending",
            online = false,
        )
        dao.upsertUser(created)

        dao.upsertAlert(
            AlertEntity(
                id = "ALT-${UUID.randomUUID().toString().take(8)}",
                type = "driver_approval",
                severity = "info",
                title = "Driver Verification Pending",
                message = "$cleanName ($cleanPlate) submitted compliance credentials for review.",
            ),
        )

        val now = System.currentTimeMillis()
        sessionVault.saveSession(
            SecureSession(
                userId = created.id,
                role = created.role,
                accessToken = sessionToken,
                issuedAtMs = now,
                expiresAtMs = now + 24L * 60L * 60L * 1000L,
            ),
        )
        ApiResult.Success(created)
    }

    fun logout() {
        sessionVault.clearSession()
    }

    suspend fun approveDriver(driverId: String, actor: UserEntity): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (actor.role != "admin") {
            return@withContext ApiResult.Unauthorized("Admin role required to approve drivers.")
        }
        val target = dao.getUserById(driverId) ?: return@withContext ApiResult.ValidationError("Driver record not found.")
        dao.updateUser(target.copy(status = "available", online = true, updatedAtMs = System.currentTimeMillis()))

        if (connectionMode == BackendConnectionMode.REST_LIVE) {
            val res = remoteDataSource.approveDriver(driverId)
            if (res is ApiResult.NetworkError) {
                enqueueOutbox("DRIVER_APPROVE", driverId, JSONObject().put("driverId", driverId).toString())
            } else if (res !is ApiResult.Success) {
                return@withContext res
            }
        }
        ApiResult.Success(Unit)
    }

    suspend fun setDriverBlocked(driverId: String, blocked: Boolean, actor: UserEntity): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            if (actor.role != "admin") {
                return@withContext ApiResult.Unauthorized("Admin role required to update compliance status.")
            }
            val target = dao.getUserById(driverId) ?: return@withContext ApiResult.ValidationError("Driver record not found.")
            val nextStatus = if (blocked) "blocked" else "available"
            dao.updateUser(target.copy(status = nextStatus, online = !blocked, updatedAtMs = System.currentTimeMillis()))

            if (connectionMode == BackendConnectionMode.REST_LIVE && blocked) {
                val res = remoteDataSource.rejectDriver(driverId)
                if (res is ApiResult.NetworkError) {
                    enqueueOutbox("DRIVER_BLOCK", driverId, JSONObject().put("driverId", driverId).toString())
                }
            }
            ApiResult.Success(Unit)
        }

    suspend fun dispatchNewLoad(
        origin: KeralaHub,
        destination: KeralaHub,
        cargoTitle: String,
        weightTons: Double,
        receiverName: String,
        receiverPhone: String,
        driver: UserEntity,
        notes: String,
        actor: UserEntity,
        offlineSimulation: Boolean,
    ): ApiResult<ShipmentEntity> = withContext(Dispatchers.IO) {
        if (actor.role != "admin") return@withContext ApiResult.Unauthorized("Admin role required to dispatch loads.")
        if (origin.code == destination.code) return@withContext ApiResult.ValidationError("Origin and destination hubs must differ.")
        if (cargoTitle.trim().length < 3) return@withContext ApiResult.ValidationError("Enter a valid cargo description.")
        if (!DomainValidators.isValidWeightTons(weightTons)) return@withContext ApiResult.ValidationError("Cargo weight must be between 0.5 and 60 tons.")
        if (receiverName.trim().length < 2) return@withContext ApiResult.ValidationError("Enter consignee receiver name.")
        if (!DomainValidators.isValidPhone(receiverPhone)) return@withContext ApiResult.ValidationError("Enter a valid 10-digit consignee phone.")
        if (driver.status != "available") return@withContext ApiResult.Conflict("Selected driver is not currently available.")

        val distanceKm = KeralaCorridors.estimateHighwayDistanceKm(origin, destination)
        val allowance = KeralaCorridors.calculateDriverAllowanceInr(distanceKm, weightTons)
        val serial = (100..999).random().toString()
        val shipmentId = "SHP-2026-$serial"
        val otpPlain = if (connectionMode == BackendConnectionMode.OFFLINE_SANDBOX) {
            SmartFleetSeedData.SANDBOX_EVAL_OTP
        } else {
            (1000..9999).random().toString()
        }

        val shipment = ShipmentEntity(
            id = shipmentId,
            code = serial,
            originCity = origin.name,
            originCode = origin.code,
            originLat = origin.lat,
            originLng = origin.lng,
            destCity = destination.name,
            destCode = destination.code,
            destLat = destination.lat,
            destLng = destination.lng,
            cargoTitle = cargoTitle.trim(),
            weightTons = weightTons,
            receiverName = receiverName.trim(),
            receiverPhone = DomainValidators.normalizePhone(receiverPhone),
            notes = notes.trim(),
            driverId = driver.id,
            driverName = driver.name,
            truckPlate = driver.vehiclePlate,
            status = "assigned",
            progress = ShipmentStateMachine.progressForStatus("assigned"),
            totalDistanceKm = distanceKm,
            allowanceAmount = allowance,
            otpHash = CredentialHasher.hash(otpPlain),
            otpHintLastDigit = otpPlain.takeLast(1),
            syncPending = offlineSimulation || connectionMode == BackendConnectionMode.REST_LIVE,
        )

        dao.upsertShipment(shipment)
        dao.updateUser(driver.copy(status = "on_trip", updatedAtMs = System.currentTimeMillis()))
        dao.insertEvent(
            ShipmentEventEntity(
                shipmentId = shipment.id,
                type = "assigned",
                text = "Dispatched ${origin.code} -> ${destination.code} (${weightTons}T) to ${driver.name} (${driver.vehiclePlate})",
                actorName = actor.name,
            ),
        )

        if (offlineSimulation || connectionMode == BackendConnectionMode.REST_LIVE) {
            val payload = JSONObject()
                .put("shipmentId", shipment.id)
                .put("status", shipment.status)
                .toString()
            enqueueOutbox("SHIPMENT_STATUS", shipment.id, payload)
            if (!offlineSimulation && connectionMode == BackendConnectionMode.REST_LIVE) {
                flushOutbox()
            }
        }
        ApiResult.Success(shipment)
    }

    suspend fun transitionShipmentStatus(
        shipmentId: String,
        newStatus: String,
        eventText: String,
        actor: UserEntity,
        declineReason: String? = null,
        offlineSimulation: Boolean = false,
    ): ApiResult<ShipmentEntity> = withContext(Dispatchers.IO) {
        if (!ShipmentStateMachine.canRoleMutate(actor.role, newStatus)) {
            return@withContext ApiResult.Unauthorized("Role '${actor.role}' cannot set status '$newStatus'.")
        }
        val current = dao.getShipmentById(shipmentId)
            ?: return@withContext ApiResult.ValidationError("Shipment not found.")

        if (!ShipmentStateMachine.canTransition(current.status, newStatus)) {
            return@withContext ApiResult.ValidationError("Illegal transition: ${current.status} -> $newStatus")
        }

        val updated = current.copy(
            status = newStatus,
            progress = ShipmentStateMachine.progressForStatus(newStatus),
            declineReason = declineReason ?: current.declineReason,
            syncPending = true,
            updatedAtMs = System.currentTimeMillis(),
        )
        dao.updateShipment(updated)
        dao.insertEvent(
            ShipmentEventEntity(
                shipmentId = shipmentId,
                type = newStatus,
                text = eventText,
                actorName = actor.name,
            ),
        )

        if (newStatus in listOf("declined", "cancelled", "delivered") && current.driverId != null) {
            dao.getUserById(current.driverId)?.let { drv ->
                val trips = if (newStatus == "delivered") drv.totalTripsCompleted + 1 else drv.totalTripsCompleted
                dao.updateUser(drv.copy(status = "available", totalTripsCompleted = trips, updatedAtMs = System.currentTimeMillis()))
            }
        }

        val payload = JSONObject()
            .put("shipmentId", shipmentId)
            .put("status", newStatus)
            .put("reason", declineReason ?: "")
            .toString()

        if (offlineSimulation || connectionMode == BackendConnectionMode.OFFLINE_SANDBOX) {
            if (offlineSimulation) {
                enqueueOutbox("SHIPMENT_STATUS", shipmentId, payload)
            } else {
                dao.updateShipment(updated.copy(syncPending = false))
            }
            return@withContext ApiResult.Success(updated)
        }

        val remote = remoteDataSource.updateShipmentStatus(
            shipmentId = shipmentId,
            patch = ShipmentStatusPatchDto(
                status = newStatus,
                currentMilestone = newStatus,
                reason = declineReason,
            ),
        )
        if (remote is ApiResult.Success) {
            dao.updateShipment(updated.copy(syncPending = false))
        } else {
            enqueueOutbox("SHIPMENT_STATUS", shipmentId, payload)
        }
        ApiResult.Success(updated)
    }

    suspend fun verifyDeliveryOtp(shipmentId: String, enteredOtp: String): OtpVerificationResult =
        withContext(Dispatchers.IO) {
            val shipment = dao.getShipmentById(shipmentId)
                ?: return@withContext OtpVerificationResult(false, false, 0)
            if (shipment.otpLocked) {
                return@withContext OtpVerificationResult(false, true, 0)
            }
            val cleaned = enteredOtp.filter(Char::isDigit)
            if (cleaned.length == 4 && CredentialHasher.verify(cleaned, shipment.otpHash)) {
                OtpVerificationResult(verified = true, locked = false, remainingAttempts = (5 - shipment.otpAttempts).coerceAtLeast(1))
            } else {
                val nextAttempts = shipment.otpAttempts + 1
                val locked = nextAttempts >= 5
                dao.updateShipment(
                    shipment.copy(
                        otpAttempts = nextAttempts,
                        otpLocked = locked,
                        updatedAtMs = System.currentTimeMillis(),
                    ),
                )
                if (locked) {
                    dao.insertEvent(
                        ShipmentEventEntity(
                            shipmentId = shipmentId,
                            type = "otp_locked",
                            text = "Delivery OTP locked after 5 failed attempts · Admin audit override required",
                            actorName = "Security Guard",
                        ),
                    )
                    dao.upsertAlert(
                        AlertEntity(
                            id = "OTP-${UUID.randomUUID().toString().take(8)}",
                            type = "otp_locked",
                            severity = "warning",
                            title = "OTP Lockout · ${shipment.id}",
                            message = "Consignee OTP exceeded 5 attempts for ${shipment.destCode}. Verify consignee and authorize override.",
                            shipmentId = shipment.id,
                        ),
                    )
                }
                OtpVerificationResult(
                    verified = false,
                    locked = locked,
                    remainingAttempts = (5 - nextAttempts).coerceAtLeast(0),
                )
            }
        }

    suspend fun submitProofOfDelivery(
        shipmentId: String,
        photoPath: String,
        signatureSvg: String,
        deliveryLat: Double?,
        deliveryLng: Double?,
        actor: UserEntity,
        offlineSimulation: Boolean,
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val shipment = dao.getShipmentById(shipmentId)
            ?: return@withContext ApiResult.ValidationError("Shipment not found.")
        if (photoPath.isBlank()) return@withContext ApiResult.ValidationError("Dockside cargo photo is required.")
        if (signatureSvg.isBlank()) return@withContext ApiResult.ValidationError("Consignee signature is required.")

        val method = if (connectionMode == BackendConnectionMode.REST_LIVE && !offlineSimulation) {
            "OTP_SERVER"
        } else {
            "OTP_OFFLINE_HASH"
        }

        val pod = PodRecordEntity(
            shipmentId = shipmentId,
            verificationMethod = method,
            photoPath = photoPath,
            signatureSvg = signatureSvg,
            recipientName = shipment.receiverName,
            deliveryLat = deliveryLat,
            deliveryLng = deliveryLng,
            syncPending = offlineSimulation || connectionMode == BackendConnectionMode.REST_LIVE,
        )
        dao.upsertPodRecord(pod)

        val transition = transitionShipmentStatus(
            shipmentId = shipmentId,
            newStatus = "delivered",
            eventText = "Delivered with verified POD (OTP + Dock Photo + Consignee Signature).",
            actor = actor,
            offlineSimulation = offlineSimulation,
        )
        if (transition !is ApiResult.Success) {
            return@withContext ApiResult.ValidationError("Could not finalize delivery state.")
        }

        val payload = JSONObject()
            .put("shipmentId", shipmentId)
            .put("receiverName", shipment.receiverName)
            .put("verificationMethod", method)
            .put("signatureSvg", signatureSvg)
            .toString()

        if (!offlineSimulation && connectionMode == BackendConnectionMode.REST_LIVE) {
            val remote = remoteDataSource.uploadPod(
                shipmentId = shipmentId,
                payload = PodUploadDto(
                    shipmentId = shipmentId,
                    receiverName = shipment.receiverName,
                    verificationMethod = method,
                    signatureSvg = signatureSvg,
                    lat = deliveryLat,
                    lng = deliveryLng,
                ),
            )
            if (remote is ApiResult.Success) {
                dao.upsertPodRecord(pod.copy(syncPending = false))
            } else {
                enqueueOutbox("POD_SUBMIT", shipmentId, payload)
            }
        } else if (offlineSimulation) {
            enqueueOutbox("POD_SUBMIT", shipmentId, payload)
        }
        ApiResult.Success(Unit)
    }

    suspend fun adminOverrideOtp(
        shipmentId: String,
        reason: String,
        actor: UserEntity,
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (actor.role != "admin") return@withContext ApiResult.Unauthorized("Admin role required.")
        val trimmed = reason.trim()
        if (trimmed.length < 6) return@withContext ApiResult.ValidationError("Provide a clear audit reason (6+ chars).")
        val shipment = dao.getShipmentById(shipmentId) ?: return@withContext ApiResult.ValidationError("Shipment not found.")

        dao.updateShipment(
            shipment.copy(
                status = "delivered",
                progress = 1.0f,
                otpLocked = false,
                overrideReason = trimmed,
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
        dao.insertEvent(
            ShipmentEventEntity(
                shipmentId = shipmentId,
                type = "override",
                text = "Admin OTP Override by ${actor.name}: $trimmed",
                actorName = actor.name,
            ),
        )
        shipment.driverId?.let { drvId ->
            dao.getUserById(drvId)?.let { drv ->
                dao.updateUser(drv.copy(status = "available", totalTripsCompleted = drv.totalTripsCompleted + 1))
            }
        }
        ApiResult.Success(Unit)
    }

    suspend fun recordLiveTelemetry(
        shipmentId: String,
        lat: Double,
        lng: Double,
        speedKmh: Double,
        heading: Double,
        accuracyMeters: Float,
        offlineSimulation: Boolean,
    ) = withContext(Dispatchers.IO) {
        val log = TelemetryLogEntity(
            shipmentId = shipmentId,
            latitude = lat,
            longitude = lng,
            speedKmh = speedKmh,
            heading = heading,
            accuracyMeters = accuracyMeters,
            syncPending = offlineSimulation || connectionMode == BackendConnectionMode.REST_LIVE,
        )
        dao.insertTelemetry(log)
        if (!offlineSimulation && connectionMode == BackendConnectionMode.REST_LIVE) {
            remoteDataSource.sendTelemetry(
                TelemetryPingDto(
                    shipmentId = shipmentId,
                    lat = lat,
                    lng = lng,
                    speedKmh = speedKmh,
                    bearing = heading,
                    accuracy = accuracyMeters,
                ),
            )
        }
    }

    suspend fun raiseSosAlert(
        shipment: ShipmentEntity?,
        driver: UserEntity,
        lat: Double?,
        lng: Double?,
        offlineSimulation: Boolean,
    ): AlertEntity = withContext(Dispatchers.IO) {
        val coordText = if (lat != null && lng != null) {
            "GPS %.4f, %.4f".format(lat, lng)
        } else {
            "Last known corridor position"
        }
        val alert = AlertEntity(
            id = "SOS-${UUID.randomUUID().toString().take(8).uppercase()}",
            type = "sos",
            severity = "critical",
            title = "EMERGENCY SOS · ${driver.name} (${driver.vehiclePlate.ifBlank { "UNIT" }})",
            message = "${shipment?.let { "${it.id} (${it.originCode}->${it.destCode})" } ?: "Unassigned unit"} · $coordText",
            shipmentId = shipment?.id,
            latitude = lat,
            longitude = lng,
        )
        dao.upsertAlert(alert)
        val payload = JSONObject()
            .put("shipmentId", shipment?.id ?: "")
            .put("title", alert.title)
            .put("message", alert.message)
            .toString()

        if (!offlineSimulation && connectionMode == BackendConnectionMode.REST_LIVE) {
            val res = remoteDataSource.sendSosAlert(
                SosAlertDto(
                    shipmentId = shipment?.id,
                    title = alert.title,
                    message = alert.message,
                    lat = lat,
                    lng = lng,
                ),
            )
            if (res !is ApiResult.Success) {
                enqueueOutbox("ALERT_SOS", alert.id, payload)
            }
        } else if (offlineSimulation) {
            enqueueOutbox("ALERT_SOS", alert.id, payload)
        }
        alert
    }

    suspend fun resolveAlert(alertId: String, actor: UserEntity) = withContext(Dispatchers.IO) {
        if (actor.role == "admin") {
            dao.resolveAlert(alertId, actor.name)
        }
    }

    suspend fun flushOutbox(offlineSimulation: Boolean = false): SyncFlushReport = withContext(Dispatchers.IO) {
        val pending = dao.getPendingOutbox()
        if (pending.isEmpty()) return@withContext SyncFlushReport(0, 0)
        if (offlineSimulation) {
            return@withContext SyncFlushReport(0, pending.size, "Offline simulation active · mutations queued safely.")
        }

        var flushed = 0
        var lastErr: String? = null
        for (item in pending) {
            if (connectionMode == BackendConnectionMode.OFFLINE_SANDBOX) {
                dao.deleteOutboxItem(item.id)
                dao.getShipmentById(item.entityId)?.let { dao.updateShipment(it.copy(syncPending = false)) }
                flushed++
                continue
            }

            val json = runCatching { JSONObject(item.payloadJson) }.getOrNull()
            val res: ApiResult<Unit> = when (item.entityType) {
                "SHIPMENT_STATUS" -> remoteDataSource.updateShipmentStatus(
                    shipmentId = item.entityId,
                    patch = ShipmentStatusPatchDto(
                        status = json?.optString("status", "transit") ?: "transit",
                        currentMilestone = json?.optString("status", "transit") ?: "transit",
                        reason = json?.optString("reason")?.takeIf { it.isNotBlank() },
                    ),
                )
                "POD_SUBMIT" -> remoteDataSource.uploadPod(
                    shipmentId = item.entityId,
                    payload = PodUploadDto(
                        shipmentId = item.entityId,
                        receiverName = json?.optString("receiverName", "Consignee") ?: "Consignee",
                        verificationMethod = json?.optString("verificationMethod", "OTP_OFFLINE_HASH") ?: "OTP_OFFLINE_HASH",
                        signatureSvg = json?.optString("signatureSvg", "") ?: "",
                    ),
                )
                "ALERT_SOS" -> remoteDataSource.sendSosAlert(
                    SosAlertDto(
                        shipmentId = json?.optString("shipmentId")?.takeIf { it.isNotBlank() },
                        title = json?.optString("title", "SOS Alert") ?: "SOS Alert",
                        message = json?.optString("message", "Emergency alert") ?: "Emergency alert",
                    ),
                )
                "DRIVER_APPROVE" -> remoteDataSource.approveDriver(item.entityId)
                else -> ApiResult.Success(Unit)
            }

            if (res is ApiResult.Success) {
                dao.deleteOutboxItem(item.id)
                dao.getShipmentById(item.entityId)?.let { dao.updateShipment(it.copy(syncPending = false)) }
                flushed++
            } else {
                val err = when (res) {
                    is ApiResult.NetworkError -> res.message
                    is ApiResult.Unauthorized -> res.message
                    is ApiResult.ServerError -> res.message
                    is ApiResult.Conflict -> res.message
                    is ApiResult.ValidationError -> res.message
                    else -> "Sync error"
                }
                lastErr = err
                dao.markOutboxRetry(item.id, err)
            }
        }

        SyncFlushReport(
            flushedCount = flushed,
            remainingCount = dao.getPendingOutbox().size,
            lastError = lastErr,
        )
    }

    private suspend fun enqueueOutbox(entityType: String, entityId: String, payloadJson: String) {
        dao.enqueueOutbox(
            SyncOutboxEntity(
                entityType = entityType,
                entityId = entityId,
                payloadJson = payloadJson,
            ),
        )
    }

    private fun mapRemoteStatus(raw: String): String = when (raw.lowercase()) {
        "pending_verification", "pending" -> "pending"
        "suspended", "blocked", "inactive" -> "blocked"
        "active", "approved" -> "available"
        else -> raw.lowercase()
    }
}
