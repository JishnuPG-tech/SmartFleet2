package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vahanPrefsStore by preferencesDataStore(name = "smartfleet_ui_preferences")

/**
 * Strictly non-secret UI preferences only. Session identity and JWT access tokens are
 * stored exclusively inside KeystoreSessionVault (AES-256-GCM hardware-backed).
 */
data class AppPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val largeText: Boolean = false,
    val offlineSimulation: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LARGE_TEXT = booleanPreferencesKey("large_text")
        val OFFLINE_SIMULATION = booleanPreferencesKey("offline_simulation")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val preferencesFlow: Flow<AppPreferences> = context.vahanPrefsStore.data.map { prefs ->
        val lang = if (prefs[Keys.LANGUAGE] == "ml") AppLanguage.ML else AppLanguage.EN
        val theme = when (prefs[Keys.THEME_MODE]) {
            "dark" -> ThemeMode.DARK
            "system" -> ThemeMode.SYSTEM
            else -> ThemeMode.LIGHT
        }
        AppPreferences(
            language = lang,
            themeMode = theme,
            largeText = prefs[Keys.LARGE_TEXT] ?: false,
            offlineSimulation = prefs[Keys.OFFLINE_SIMULATION] ?: false,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.vahanPrefsStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        val raw = when (mode) {
            ThemeMode.LIGHT -> "light"
            ThemeMode.DARK -> "dark"
            ThemeMode.SYSTEM -> "system"
        }
        context.vahanPrefsStore.edit { it[Keys.THEME_MODE] = raw }
    }

    suspend fun setLargeText(enabled: Boolean) {
        context.vahanPrefsStore.edit { it[Keys.LARGE_TEXT] = enabled }
    }

    suspend fun setOfflineSimulation(enabled: Boolean) {
        context.vahanPrefsStore.edit { it[Keys.OFFLINE_SIMULATION] = enabled }
    }

    suspend fun setOnboardingDone() {
        context.vahanPrefsStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }
}
