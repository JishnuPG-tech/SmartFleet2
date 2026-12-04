package com.example.data.remote

import com.example.BuildConfig
import com.example.domain.ApiResult
import com.example.domain.DomainValidators
import com.example.security.KeystoreSessionVault
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class BackendConnectionMode {
    REST_LIVE,
    OFFLINE_SANDBOX,
}

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    val email: String? = null,
    val phone: String? = null,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class RemoteUserDto(
    val id: String,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val role: String,
    val plate: String? = null,
    val license: String? = null,
    val status: String = "active",
)

@JsonClass(generateAdapter = true)
data class AuthResponseDto(
    val accessToken: String? = null,
    val expiresIn: Long? = null,
    val user: RemoteUserDto? = null,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterDriverRequestDto(
    val fullName: String,
    val phone: String,
    val password: String,
    val vehicleReg: String,
    val licenceNo: String,
)

@JsonClass(generateAdapter = true)
data class RemoteDriverDto(
    @Json(name = "user_id") val userId: String,
    val name: String,
    val phone: String,
    @Json(name = "vehicle_plate") val vehiclePlate: String? = null,
    @Json(name = "license_no") val licenseNo: String? = null,
    val status: String = "pending_verification",
    val availability: String? = "available",
)

@JsonClass(generateAdapter = true)
data class AvailabilityResponseDto(
    val phoneExists: Boolean = false,
    val plateExists: Boolean = false,
    val licenseExists: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class ShipmentStatusPatchDto(
    val status: String,
    @Json(name = "current_milestone") val currentMilestone: String,
    val reason: String? = null,
)

@JsonClass(generateAdapter = true)
data class PodUploadDto(
    @Json(name = "shipment_id") val shipmentId: String,
    @Json(name = "receiver_name") val receiverName: String,
    @Json(name = "verification_method") val verificationMethod: String,
    @Json(name = "signature_url") val signatureSvg: String,
    val lat: Double? = null,
    val lng: Double? = null,
)

@JsonClass(generateAdapter = true)
data class TelemetryPingDto(
    @Json(name = "shipment_id") val shipmentId: String,
    val lat: Double,
    val lng: Double,
    @Json(name = "speed_kmh") val speedKmh: Double,
    val bearing: Double,
    val accuracy: Float,
)

@JsonClass(generateAdapter = true)
data class SosAlertDto(
    @Json(name = "shipment_id") val shipmentId: String?,
    val title: String,
    val message: String,
    val type: String = "sos",
    val lat: Double? = null,
    val lng: Double? = null,
)

@JsonClass(generateAdapter = true)
data class ActionResponseDto(
    val success: Boolean? = null,
    val message: String? = null,
)

/**
 * Retrofit contract compatible with existing SmartFleet Supabase Edge & FastAPI REST endpoints.
 */
interface SmartFleetRestService {
    @GET("auth/check-availability")
    suspend fun checkAvailability(
        @Query("phone") phone: String? = null,
        @Query("plate") plate: String? = null,
        @Query("license") license: String? = null,
    ): Response<AvailabilityResponseDto>

    @POST("auth/login")
    suspend fun adminLogin(@Body req: LoginRequestDto): Response<AuthResponseDto>

    @POST("auth/driver/login")
    suspend fun driverLogin(@Body req: LoginRequestDto): Response<AuthResponseDto>

    @POST("auth/driver/register")
    suspend fun registerDriver(@Body req: RegisterDriverRequestDto): Response<AuthResponseDto>

    @GET("admin/drivers")
    suspend fun fetchAllDrivers(): Response<List<RemoteDriverDto>>

    @POST("admin/drivers/{id}/approve")
    suspend fun approveDriver(@Path("id") userId: String): Response<ActionResponseDto>

    @POST("admin/drivers/{id}/reject")
    suspend fun rejectDriver(@Path("id") userId: String): Response<ActionResponseDto>

    @PATCH("shipments/{id}/status")
    suspend fun patchShipmentStatus(
        @Path("id") shipmentId: String,
        @Body body: ShipmentStatusPatchDto,
    ): Response<ActionResponseDto>

    @POST("shipments/{id}/pod")
    suspend fun submitPod(
        @Path("id") shipmentId: String,
        @Body body: PodUploadDto,
    ): Response<ActionResponseDto>

    @POST("telemetry/ping")
    suspend fun pushTelemetry(@Body body: TelemetryPingDto): Response<ActionResponseDto>

    @POST("alerts/sos")
    suspend fun pushSosAlert(@Body body: SosAlertDto): Response<ActionResponseDto>
}

/**
 * Clean backend abstraction boundary.
 * Today backed by RestFleetRemoteDataSource (FastAPI / Supabase Edge REST).
 * In the future, implement FirebaseFleetRemoteDataSource (Firestore + Firebase Auth)
 * implementing this exact interface with zero changes to ViewModels or Compose UI.
 */
interface FleetRemoteDataSource {
    val connectionMode: BackendConnectionMode
    val endpointSummary: String

    suspend fun loginAdmin(email: String, password: String): ApiResult<AuthResponseDto>
    suspend fun loginDriver(phone: String, password: String): ApiResult<AuthResponseDto>
    suspend fun registerDriver(request: RegisterDriverRequestDto): ApiResult<AuthResponseDto>
    suspend fun checkAvailability(phone: String?, plate: String?, license: String?): ApiResult<AvailabilityResponseDto>
    suspend fun fetchAllDrivers(): ApiResult<List<RemoteDriverDto>>
    suspend fun approveDriver(userId: String): ApiResult<Unit>
    suspend fun rejectDriver(userId: String): ApiResult<Unit>
    suspend fun updateShipmentStatus(shipmentId: String, patch: ShipmentStatusPatchDto): ApiResult<Unit>
    suspend fun uploadPod(shipmentId: String, payload: PodUploadDto): ApiResult<Unit>
    suspend fun sendTelemetry(payload: TelemetryPingDto): ApiResult<Unit>
    suspend fun sendSosAlert(payload: SosAlertDto): ApiResult<Unit>
}

class RestFleetRemoteDataSource(
    private val baseUrl: String,
    private val sessionVault: KeystoreSessionVault,
) : FleetRemoteDataSource {

    private val normalizedBaseUrl: String = baseUrl.trim().let { raw ->
        if (DomainValidators.isValidHttpsUrl(raw)) {
            if (raw.endsWith("/")) raw else "$raw/"
        } else {
            ""
        }
    }

    override val connectionMode: BackendConnectionMode
        get() = if (normalizedBaseUrl.isNotEmpty()) BackendConnectionMode.REST_LIVE else BackendConnectionMode.OFFLINE_SANDBOX

    override val endpointSummary: String
        get() = normalizedBaseUrl.ifEmpty { "Local Offline Evaluation Sandbox (MDM/Build URL unset)" }

    private val service: SmartFleetRestService? by lazy {
        if (normalizedBaseUrl.isEmpty()) return@lazy null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = sessionVault.getActiveBearerToken()
            val requestBuilder = original.newBuilder()
                .header("Accept", "application/json")
                .header("X-Client-Platform", "SmartFleet-Android-Enterprise")
            if (!token.isNullOrBlank()) {
                requestBuilder.header("Authorization", "Bearer $token")
            }
            chain.proceed(requestBuilder.build())
        }

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
            redactHeader("apikey")
            redactHeader("Cookie")
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SmartFleetRestService::class.java)
    }

    override suspend fun loginAdmin(email: String, password: String): ApiResult<AuthResponseDto> =
        safeCall { api -> api.adminLogin(LoginRequestDto(email = email, password = password)) }

    override suspend fun loginDriver(phone: String, password: String): ApiResult<AuthResponseDto> =
        safeCall { api -> api.driverLogin(LoginRequestDto(phone = phone, password = password)) }

    override suspend fun registerDriver(request: RegisterDriverRequestDto): ApiResult<AuthResponseDto> =
        safeCall { api -> api.registerDriver(request) }

    override suspend fun checkAvailability(
        phone: String?,
        plate: String?,
        license: String?,
    ): ApiResult<AvailabilityResponseDto> =
        safeCall { api -> api.checkAvailability(phone = phone, plate = plate, license = license) }

    override suspend fun fetchAllDrivers(): ApiResult<List<RemoteDriverDto>> =
        safeCall { api -> api.fetchAllDrivers() }

    override suspend fun approveDriver(userId: String): ApiResult<Unit> =
        safeUnitCall { api -> api.approveDriver(userId) }

    override suspend fun rejectDriver(userId: String): ApiResult<Unit> =
        safeUnitCall { api -> api.rejectDriver(userId) }

    override suspend fun updateShipmentStatus(
        shipmentId: String,
        patch: ShipmentStatusPatchDto,
    ): ApiResult<Unit> = safeUnitCall { api -> api.patchShipmentStatus(shipmentId, patch) }

    override suspend fun uploadPod(shipmentId: String, payload: PodUploadDto): ApiResult<Unit> =
        safeUnitCall { api -> api.submitPod(shipmentId, payload) }

    override suspend fun sendTelemetry(payload: TelemetryPingDto): ApiResult<Unit> =
        safeUnitCall { api -> api.pushTelemetry(payload) }

    override suspend fun sendSosAlert(payload: SosAlertDto): ApiResult<Unit> =
        safeUnitCall { api -> api.pushSosAlert(payload) }

    private suspend fun <T> safeCall(block: suspend (SmartFleetRestService) -> Response<T>): ApiResult<T> {
        val api = service ?: return ApiResult.NetworkError("No remote HTTPS endpoint configured")
        return try {
            val response = block(api)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) ApiResult.Success(body)
                else ApiResult.ServerError(response.code(), "Empty response payload")
            } else {
                mapHttpError(response)
            }
        } catch (e: IOException) {
            ApiResult.NetworkError("Network unreachable: ${e.localizedMessage ?: "offline"}")
        } catch (e: Exception) {
            ApiResult.ServerError(500, e.localizedMessage ?: "Unexpected network failure")
        }
    }

    private suspend fun safeUnitCall(block: suspend (SmartFleetRestService) -> Response<ActionResponseDto>): ApiResult<Unit> {
        return when (val res = safeCall(block)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Conflict -> res
            is ApiResult.Unauthorized -> res
            is ApiResult.ValidationError -> res
            is ApiResult.NetworkError -> res
            is ApiResult.ServerError -> res
        }
    }

    private fun <T> mapHttpError(response: Response<T>): ApiResult<Nothing> {
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMsg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(rawErr)?.groupValues?.get(1)
            ?: Regex("\"detail\"\\s*:\\s*\"([^\"]+)\"").find(rawErr)?.groupValues?.get(1)
            ?: "Request failed (${response.code()})"

        return when (response.code()) {
            400, 422 -> ApiResult.ValidationError(parsedMsg)
            401, 403 -> {
                if (response.code() == 401) sessionVault.clearSession()
                ApiResult.Unauthorized(parsedMsg)
            }
            409 -> ApiResult.Conflict(parsedMsg)
            else -> ApiResult.ServerError(response.code(), parsedMsg)
        }
    }
}
