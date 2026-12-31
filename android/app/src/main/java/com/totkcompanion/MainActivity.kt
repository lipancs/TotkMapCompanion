package com.totkcompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.totkcompanion.ui.TotkApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as TotkApplication).container
        val initialScreen = intent?.data?.let { uri ->
            when (uri.host ?: uri.path?.trimStart('/')) {
                "connection" -> "connection"
                "poi" -> "poi"
                "map" -> "map"
                else -> null
            }
        }
        val initialMenuOpen = intent?.data?.getQueryParameter("menu") == "1"
        val initialNearbyOpen = intent?.data?.getQueryParameter("nearby") == "1"
        val initialLanguage = intent?.data?.getQueryParameter("lang")
        setContent {
            TotkApp(
                container = container,
                initialScreen = initialScreen,
                initialMenuOpen = initialMenuOpen,
                initialNearbyOpen = initialNearbyOpen,
                initialLanguage = initialLanguage,
            )
        }
    }
}
