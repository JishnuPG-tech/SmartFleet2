package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.notifications.SmartFleetNotificationManager
import com.example.ui.SmartFleetApp

/**
 * Hardened entry Activity:
 * - Enables Edge-to-Edge rendering cleanly.
 * - Initializes Notification Channel without requesting dangerous runtime permissions on startup.
 * - Preserves standard OS uncaught exception propagation (never swallows fatal crashes).
 * - Removes unverified remote APK self-updating/sideloading hooks.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SmartFleetNotificationManager.ensureChannel(this)
        setContent {
            SmartFleetApp()
        }
    }
}
