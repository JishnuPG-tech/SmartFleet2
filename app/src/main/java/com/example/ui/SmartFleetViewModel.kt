package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertEntity
import com.example.data.local.AppPreferences
import com.example.data.local.HubEntity
import com.example.data.local.KeralaHub
import com.example.data.local.PodRecordEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ShipmentEntity
import com.example.data.local.ShipmentEventEntity
import com.example.data.local.SmartFleetDatabase
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.UserEntity
import com.example.data.remote.BackendConnectionMode
import com.example.data.remote.RestFleetRemoteDataSource
import com.example.data.repository.OtpVerificationResult
import com.example.data.repository.SmartFleetRepository
import com.example.domain.ApiResult
import com.example.hardware.GpsReading
import com.example.hardware.LocationTracker
import com.example.i18n.AppLanguage
import com.example.notifications.SmartFleetNotificationManager
import com.example.security.EnterpriseMdmPolicy
import com.example.security.KeystoreSessionVault
import com.example.security.MdmPolicyManager
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SmartFleetUiState(
    val isInitialized: Boolean = false,
    val preferences: AppPreferences = AppPreferences(),
    val currentUser: UserEntity? = null,
    val users: List<UserEntity> = emptyList(),
    val shipments: List<ShipmentEntity> = emptyList(),
    val eventsByShipment: Map<String, List<ShipmentEventEntity>> = emptyMap(),
    val podByShipment: Map<String, PodRecordEntity> = emptyMap(),
    val alerts: List<AlertEntity> = emptyList(),
    val hubs: List<HubEntity> = emptyList(),
    val outboxItems: List<SyncOutboxEntity> = emptyList(),
    val liveGps: GpsReading? = null,
    val isTrackingGps: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val connectionMode: BackendConnectionMode = BackendConnectionMode.OFFLINE_SANDBOX,
    val endpointSummary: String = "",
    val mdmPolicy: EnterpriseMdmPolicy? = null,
    val isKeystoreActive: Boolean = false,
    val isSyncing: Boolean = false,
    val authError: String? = null,
)

private data class FleetDbBundle(
    val users: List<UserEntity>,
    val shipments: List<ShipmentEntity>,
    val events: Map<String, List<ShipmentEventEntity>>,
    val pods: Map<String, PodRecordEntity>,
    val alerts: List<AlertEntity>,
)

private data class RuntimeStatusBundle(
    val initialized: Boolean,
    val activeUserId: String?,
    val liveGps: GpsReading?,
    val isTrackingGps: Boolean,
    val isSyncing: Boolean,
    val authError: String?,
)

class SmartFleetViewModel(application: Application) : AndroidViewModel(application) {

    private val mdmPolicyManager = MdmPolicyManager(application)
    private val mdmPolicy = mdmPolicyManager.loadPolicy()
    private val sessionVault = KeystoreSessionVault(application)
    private val remoteDataSource = RestFleetRemoteDataSource(mdmPolicy.apiBaseUrl, sessionVault)
    private val db = SmartFleetDatabase.getInstance(application)
    private val repository = SmartFleetRepository(db.dao(), remoteDataSource, sessionVault)
    private val prefsRepository = PreferencesRepository(application)
    private val locationTracker = LocationTracker(application)

    private val _isInitialized = MutableStateFlow(false)
    private val _activeUserId = MutableStateFlow<String?>(null)
    private val _liveGps = MutableStateFlow<GpsReading?>(null)
    private val _isTrackingGps = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _authError = MutableStateFlow<String?>(null)
    private val _hasLocationPermission = MutableStateFlow(locationTracker.hasLocationPermission())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var gpsJob: Job? = null

    private val dbBundleFlow = combine(
        repository.usersFlow,
        repository.shipmentsFlow,
        repository.eventsFlow,
        repository.podRecordsFlow,
        repository.alertsFlow,
    ) { users, shipments, events, pods, alerts ->
        FleetDbBundle(
            users = users,
            shipments = shipments,
            events = events.groupBy { it.shipmentId },
            pods = pods.associateBy { it.shipmentId },
            alerts = alerts,
        )
    }

    private val runtimePart1 = combine(
        _isInitialized,
        _activeUserId,
        _liveGps,
        _isTrackingGps,
        _isSyncing,
    ) { initDone, uid, gps, tracking, syncing ->
        RuntimeStatusBundle(initDone, uid, gps, tracking, syncing, null)
    }

    private val runtimeFlow = combine(runtimePart1, _authError) { base, err ->
        base.copy(authError = err)
    }

    private val metaFlow = combine(
        repository.hubsFlow,
        repository.outboxFlow,
        _hasLocationPermission,
    ) { hubs, outbox, locPerm ->
        Triple(hubs, outbox, locPerm)
    }

    val uiState: StateFlow<SmartFleetUiState> = combine(
        prefsRepository.preferencesFlow,
        dbBundleFlow,
        runtimeFlow,
        metaFlow,
    ) { prefs, data, runtime, meta ->
        val activeUser = runtime.activeUserId?.let { id -> data.users.firstOrNull { it.id == id } }
        SmartFleetUiState(
            isInitialized = runtime.initialized,
            preferences = prefs,
            currentUser = activeUser,
            users = data.users,
            shipments = data.shipments,
            eventsByShipment = data.events,
            podByShipment = data.pods,
            alerts = data.alerts,
            hubs = meta.first,
            outboxItems = meta.second,
            liveGps = runtime.liveGps,
            isTrackingGps = runtime.isTrackingGps,
            hasLocationPermission = meta.third,
            connectionMode = repository.connectionMode,
            endpointSummary = repository.endpointSummary,
            mdmPolicy = mdmPolicy,
            isKeystoreActive = sessionVault.isHardwareKeystoreAvailable,
            isSyncing = runtime.isSyncing,
            authError = runtime.authError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SmartFleetUiState(
            connectionMode = repository.connectionMode,
            endpointSummary = repository.endpointSummary,
            mdmPolicy = mdmPolicy,
            isKeystoreActive = sessionVault.isHardwareKeystoreAvailable,
        ),
    )

    init {
        viewModelScope.launch {
            repository.initialize()
            val restored = repository.getActiveSession()
            if (restored != null) {
                _activeUserId.value = restored.userId
            }
            _isInitialized.value = true
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun refreshLocationPermissionState() {
        _hasLocationPermission.value = locationTracker.hasLocationPermission()
    }

    fun completeOnboarding() = viewModelScope.launch {
        prefsRepository.setOnboardingDone()
    }

    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        prefsRepository.setLanguage(language)
    }

    fun toggleLanguage() {
        val next = if (uiState.value.preferences.language == AppLanguage.EN) AppLanguage.ML else AppLanguage.EN
        setLanguage(next)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefsRepository.setThemeMode(mode)
    }

    fun setLargeText(enabled: Boolean) = viewModelScope.launch {
        prefsRepository.setLargeText(enabled)
    }

    fun setOfflineSimulation(enabled: Boolean) = viewModelScope.launch {
        prefsRepository.setOfflineSimulation(enabled)
        if (!enabled) {
            flushSyncOutbox()
        }
    }

    fun signIn(identifier: String, password: String) = viewModelScope.launch {
        _authError.value = null
        when (val result = repository.authenticate(identifier, password)) {
            is ApiResult.Success -> {
                _activeUserId.value = result.data.id
                emitMessage("Signed in securely as ${result.data.name}")
            }
            is ApiResult.ValidationError -> _authError.value = result.message
            is ApiResult.Unauthorized -> _authError.value = result.message
            is ApiResult.Conflict -> _authError.value = result.message
            is ApiResult.NetworkError -> _authError.value = result.message
            is ApiResult.ServerError -> _authError.value = result.message
        }
    }

    fun registerDriver(
        fullName: String,
        phone: String,
        vehiclePlate: String,
        licenseNumber: String,
        password: String,
    ) = viewModelScope.launch {
        _authError.value = null
        when (val result = repository.registerDriver(fullName, phone, vehiclePlate, licenseNumber, password)) {
            is ApiResult.Success -> {
                _activeUserId.value = result.data.id
                emitMessage("Registration submitted for Fleet Admin verification.")
            }
            is ApiResult.ValidationError -> _authError.value = result.message
            is ApiResult.Conflict -> _authError.value = result.message
            is ApiResult.Unauthorized -> _authError.value = result.message
            is ApiResult.NetworkError -> _authError.value = result.message
            is ApiResult.ServerError -> _authError.value = result.message
        }
    }

    fun signOut() {
        stopGpsTracking()
        repository.logout()
        _activeUserId.value = null
        _authError.value = null
        emitMessage("Session vault wiped & signed out.")
    }

    // Driver Operations
    fun startGpsTracking(shipmentId: String) {
        refreshLocationPermissionState()
        if (!locationTracker.hasLocationPermission()) {
            emitMessage("Grant location permission to stream active trip telemetry.")
            return
        }
        if (gpsJob?.isActive == true) return
        _isTrackingGps.value = true
        val intervalMs = (mdmPolicy.gpsIntervalSeconds * 1000L).coerceAtLeast(5000L)
        gpsJob = viewModelScope.launch {
            locationTracker.trackLiveLocation(intervalMs = intervalMs).collect { reading ->
                _liveGps.value = reading
                repository.recordLiveTelemetry(
                    shipmentId = shipmentId,
                    lat = reading.latitude,
                    lng = reading.longitude,
                    speedKmh = reading.speedKmh,
                    heading = reading.heading,
                    accuracyMeters = reading.accuracyMeters,
                    offlineSimulation = uiState.value.preferences.offlineSimulation,
                )
            }
        }
    }

    fun stopGpsTracking() {
        gpsJob?.cancel()
        gpsJob = null
        _isTrackingGps.value = false
    }

    fun advanceShipmentMilestone(
        shipmentId: String,
        targetStatus: String,
        eventText: String,
        declineReason: String? = null,
    ) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        val result = repository.transitionShipmentStatus(
            shipmentId = shipmentId,
            newStatus = targetStatus,
            eventText = eventText,
            actor = actor,
            declineReason = declineReason,
            offlineSimulation = uiState.value.preferences.offlineSimulation,
        )
        when (result) {
            is ApiResult.Success -> {
                if (targetStatus == "transit" && locationTracker.hasLocationPermission()) {
                    startGpsTracking(shipmentId)
                }
                if (targetStatus in listOf("declined", "cancelled", "delivered")) {
                    stopGpsTracking()
                }
                SmartFleetNotificationManager.notifyDispatchEvent(
                    context = getApplication(),
                    title = "SmartFleet · $shipmentId",
                    message = eventText,
                    tag = "milestone_$shipmentId",
                )
                emitMessage(
                    if (uiState.value.preferences.offlineSimulation) {
                        "Saved locally & queued in Sync Outbox."
                    } else {
                        "Milestone updated: ${targetStatus.uppercase()}"
                    },
                )
            }
            is ApiResult.ValidationError -> emitMessage(result.message)
            is ApiResult.Unauthorized -> emitMessage(result.message)
            else -> emitMessage("Could not update milestone.")
        }
    }

    fun verifyDeliveryOtp(shipmentId: String, otp: String, onResult: (OtpVerificationResult) -> Unit) =
        viewModelScope.launch {
            onResult(repository.verifyDeliveryOtp(shipmentId, otp))
        }

    fun submitProofOfDelivery(
        shipmentId: String,
        photoPath: String,
        signatureSvg: String,
        onComplete: () -> Unit,
    ) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        val gps = _liveGps.value
        val result = repository.submitProofOfDelivery(
            shipmentId = shipmentId,
            photoPath = photoPath,
            signatureSvg = signatureSvg,
            deliveryLat = gps?.latitude,
            deliveryLng = gps?.longitude,
            actor = actor,
            offlineSimulation = uiState.value.preferences.offlineSimulation,
        )
        when (result) {
            is ApiResult.Success -> {
                stopGpsTracking()
                SmartFleetNotificationManager.notifyDispatchEvent(
                    context = getApplication(),
                    title = "POD Sealed · $shipmentId",
                    message = "Delivery verified with OTP, dockside photo, and consignee signature.",
                    tag = "pod_$shipmentId",
                )
                emitMessage("Delivery completed & Proof of Delivery sealed.")
                onComplete()
            }
            is ApiResult.ValidationError -> emitMessage(result.message)
            else -> emitMessage("Failed to submit POD.")
        }
    }

    fun triggerEmergencySos(activeShipment: ShipmentEntity?) = viewModelScope.launch {
        val driver = uiState.value.currentUser ?: return@launch
        val gps = _liveGps.value
        val alert = repository.raiseSosAlert(
            shipment = activeShipment,
            driver = driver,
            lat = gps?.latitude,
            lng = gps?.longitude,
            offlineSimulation = uiState.value.preferences.offlineSimulation,
        )
        SmartFleetNotificationManager.notifyDispatchEvent(
            context = getApplication(),
            title = alert.title,
            message = alert.message,
            tag = alert.id,
        )
        emitMessage("EMERGENCY SOS broadcast sent to Central Dispatch.")
    }

    // Admin Operations
    fun dispatchLoad(
        origin: KeralaHub,
        destination: KeralaHub,
        cargoTitle: String,
        weightTons: Double,
        receiverName: String,
        receiverPhone: String,
        driver: UserEntity,
        notes: String,
        onSuccess: () -> Unit,
    ) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        val result = repository.dispatchNewLoad(
            origin = origin,
            destination = destination,
            cargoTitle = cargoTitle,
            weightTons = weightTons,
            receiverName = receiverName,
            receiverPhone = receiverPhone,
            driver = driver,
            notes = notes,
            actor = actor,
            offlineSimulation = uiState.value.preferences.offlineSimulation,
        )
        when (result) {
            is ApiResult.Success -> {
                SmartFleetNotificationManager.notifyDispatchEvent(
                    context = getApplication(),
                    title = "Load Dispatched · ${result.data.id}",
                    message = "${origin.code} → ${destination.code} assigned to ${driver.name}",
                    tag = result.data.id,
                )
                emitMessage("Dispatched ${result.data.id} to ${driver.name}.")
                onSuccess()
            }
            is ApiResult.ValidationError -> emitMessage(result.message)
            is ApiResult.Conflict -> emitMessage(result.message)
            is ApiResult.Unauthorized -> emitMessage(result.message)
            else -> emitMessage("Dispatch failed.")
        }
    }

    fun approveDriver(driverId: String) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        when (val res = repository.approveDriver(driverId, actor)) {
            is ApiResult.Success -> emitMessage("Driver verified and activated for dispatch.")
            is ApiResult.Unauthorized -> emitMessage(res.message)
            is ApiResult.ValidationError -> emitMessage(res.message)
            else -> emitMessage("Approval sync queued.")
        }
    }

    fun setDriverBlocked(driverId: String, blocked: Boolean) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        when (val res = repository.setDriverBlocked(driverId, blocked, actor)) {
            is ApiResult.Success -> emitMessage(if (blocked) "Driver suspended." else "Driver reactivated.")
            is ApiResult.Unauthorized -> emitMessage(res.message)
            else -> emitMessage("Status update failed.")
        }
    }

    fun resolveSosAlert(alertId: String) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        repository.resolveAlert(alertId, actor)
        emitMessage("Incident marked resolved.")
    }

    fun adminOverrideOtp(shipmentId: String, reason: String, onSuccess: () -> Unit) = viewModelScope.launch {
        val actor = uiState.value.currentUser ?: return@launch
        when (val res = repository.adminOverrideOtp(shipmentId, reason, actor)) {
            is ApiResult.Success -> {
                emitMessage("Audited OTP override applied.")
                onSuccess()
            }
            is ApiResult.ValidationError -> emitMessage(res.message)
            is ApiResult.Unauthorized -> emitMessage(res.message)
            else -> emitMessage("Override failed.")
        }
    }

    fun flushSyncOutbox() = viewModelScope.launch {
        if (_isSyncing.value) return@launch
        _isSyncing.value = true
        val report = repository.flushOutbox(offlineSimulation = uiState.value.preferences.offlineSimulation)
        _isSyncing.value = false
        val msg = when {
            report.lastError != null -> report.lastError
            report.flushedCount > 0 -> "Synced ${report.flushedCount} queued operation(s)."
            else -> "Sync outbox is up to date."
        }
        emitMessage(msg)
    }

    override fun onCleared() {
        stopGpsTracking()
        super.onCleared()
    }
}
