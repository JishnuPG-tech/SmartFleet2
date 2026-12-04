package com.example.security

import android.content.Context
import android.content.RestrictionsManager
import android.content.pm.ApplicationInfo
import com.example.BuildConfig
import com.example.domain.DomainValidators

data class EnterpriseMdmPolicy(
    val apiBaseUrl: String,
    val organizationName: String,
    val enforceStrictOnlineOtp: Boolean,
    val gpsIntervalSeconds: Int,
    val isManagedByMdm: Boolean,
    val isBackupDisabled: Boolean,
    val isCleartextDisabled: Boolean,
    val isWebViewEliminated: Boolean = true,
)

/**
 * Reads Android Enterprise Managed Configurations via RestrictionsManager so IT/MDM
 * administrators can push endpoint URLs and telemetry policies without rebuilding APKs.
 */
class MdmPolicyManager(private val context: Context) {

    fun loadPolicy(): EnterpriseMdmPolicy {
        val restrictionsManager = context.getSystemService(Context.RESTRICTIONS_SERVICE) as? RestrictionsManager
        val bundle = runCatching { restrictionsManager?.applicationRestrictions }.getOrNull()

        val mdmUrl = bundle?.getString(KEY_API_BASE_URL)?.trim().orEmpty()
        val buildUrl = BuildConfig.API_BASE_URL.trim()
        val resolvedUrl = when {
            DomainValidators.isValidHttpsUrl(mdmUrl) -> mdmUrl
            DomainValidators.isValidHttpsUrl(buildUrl) -> buildUrl
            else -> ""
        }

        val orgName = bundle?.getString(KEY_ORG_NAME)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "SmartFleet Vahan Enterprise"

        val strictOtp = bundle?.getBoolean(KEY_STRICT_OTP, true) ?: true
        val gpsInterval = (bundle?.getInt(KEY_GPS_INTERVAL, 5) ?: 5).coerceIn(5, 60)
        val hasManagedKeys = bundle != null && !bundle.isEmpty

        val appFlags = context.applicationInfo.flags
        val allowBackup = (appFlags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0

        return EnterpriseMdmPolicy(
            apiBaseUrl = resolvedUrl,
            organizationName = orgName,
            enforceStrictOnlineOtp = strictOtp,
            gpsIntervalSeconds = gpsInterval,
            isManagedByMdm = hasManagedKeys,
            isBackupDisabled = !allowBackup,
            isCleartextDisabled = true,
        )
    }

    companion object {
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_ORG_NAME = "organization_name"
        private const val KEY_STRICT_OTP = "enforce_strict_online_otp"
        private const val KEY_GPS_INTERVAL = "gps_interval_seconds"
    }
}
