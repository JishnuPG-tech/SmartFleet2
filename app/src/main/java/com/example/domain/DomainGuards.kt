package com.example.domain

/**
 * Typed network/domain result wrapper preventing silent error swallowing.
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Conflict(val message: String) : ApiResult<Nothing>()
    data class Unauthorized(val message: String) : ApiResult<Nothing>()
    data class ValidationError(val message: String) : ApiResult<Nothing>()
    data class NetworkError(val message: String) : ApiResult<Nothing>()
    data class ServerError(val code: Int, val message: String) : ApiResult<Nothing>()
}

/**
 * Pure Kotlin input normalization and validation rules aligned with Indian logistics standards.
 */
object DomainValidators {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val VEHICLE_PLATE_REGEX = Regex("^[A-Z]{2}[- ]?[0-9]{2}[- ]?[A-Z]{1,2}[- ]?[0-9]{4}$")
    private val LICENSE_REGEX = Regex("^[A-Z]{2}[- ]?[0-9]{2}[- ]?[A-Z0-9]{4,14}$")
    private val HTTPS_URL_REGEX = Regex("^https://[A-Za-z0-9.-]+(:[0-9]{2,5})?(/.*)?$")

    fun normalizePhone(raw: String): String = raw.filter(Char::isDigit).takeLast(10)

    fun isValidPhone(raw: String): Boolean {
        val digits = normalizePhone(raw)
        return digits.length == 10 && digits.first() in '6'..'9'
    }

    fun isValidEmail(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim())

    fun normalizeVehiclePlate(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "-")

    fun isValidVehiclePlate(raw: String): Boolean =
        VEHICLE_PLATE_REGEX.matches(normalizeVehiclePlate(raw))

    fun normalizeLicense(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "-")

    fun isValidLicense(raw: String): Boolean =
        LICENSE_REGEX.matches(normalizeLicense(raw))

    fun isValidPassword(raw: String): Boolean {
        val value = raw.trim()
        return value.length >= 8 && value.any(Char::isLetter) && value.any(Char::isDigit)
    }

    fun isValidOtp(raw: String): Boolean {
        val digits = raw.filter(Char::isDigit)
        return digits.length == 4
    }

    fun isValidWeightTons(weight: Double): Boolean = weight in 0.5..60.0

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.contains("your-project")) return false
        return HTTPS_URL_REGEX.matches(trimmed)
    }
}

/**
 * Enforces legal shipment lifecycle state transitions and RBAC role boundaries.
 */
object ShipmentStateMachine {
    private val allowedTransitions: Map<String, Set<String>> = mapOf(
        "created" to setOf("assigned", "cancelled"),
        "assigned" to setOf("accepted", "declined", "cancelled"),
        "accepted" to setOf("loading", "transit", "cancelled"),
        "loading" to setOf("transit", "cancelled"),
        "transit" to setOf("arriving", "delivered"),
        "arriving" to setOf("delivered"),
        "declined" to setOf("assigned", "cancelled"),
        "delivered" to emptySet(),
        "cancelled" to emptySet(),
    )

    fun canTransition(fromStatus: String, toStatus: String): Boolean {
        return allowedTransitions[fromStatus.lowercase()]?.contains(toStatus.lowercase()) == true
    }

    fun canRoleMutate(role: String, targetStatus: String): Boolean {
        val normalizedRole = role.lowercase()
        return when (targetStatus.lowercase()) {
            "created", "assigned", "cancelled" -> normalizedRole == "admin"
            "accepted", "declined", "loading", "transit", "arriving", "delivered" ->
                normalizedRole == "driver" || normalizedRole == "admin"
            else -> false
        }
    }

    fun progressForStatus(status: String): Float = when (status.lowercase()) {
        "created" -> 0.0f
        "assigned" -> 0.05f
        "accepted" -> 0.12f
        "loading" -> 0.22f
        "transit" -> 0.56f
        "arriving" -> 0.92f
        "delivered" -> 1.0f
        else -> 0.0f
    }
}
