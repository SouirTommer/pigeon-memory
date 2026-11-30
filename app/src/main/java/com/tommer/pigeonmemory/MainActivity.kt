package com.tommer.pigeonmemory

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tommer.pigeonmemory.capture.CaptureAccessibilityService
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.ui.DetailScreen
import com.tommer.pigeonmemory.ui.HomeScreen
import com.tommer.pigeonmemory.ui.PigeonTheme
import com.tommer.pigeonmemory.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleCaptureIntent(intent)
        setContent {
            PigeonTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    NavHost(navController = nav, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                onOpenItem = { nav.navigate("detail/$it") },
                                onOpenSettings = { nav.navigate("settings") }
                            )
                        }
                        composable("detail/{id}") { entry ->
                            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                            DetailScreen(itemId = id, onBack = { nav.popBackStack() })
                        }
                        composable("settings") {
                            SettingsScreen(onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCaptureIntent(intent)
    }

    /** 支援由 SnapKey Mapper 等工具以 intent 觸發擷取。 */
    private fun handleCaptureIntent(intent: Intent?) {
        if (intent?.action == "com.tommer.pigeonmemory.CAPTURE") {
            CaptureAccessibilityService.instance?.captureScreen { bitmap, text, pkg ->
                CaptureCoordinator.captureNow(applicationContext, bitmap, text, pkg)
            }
        }
    }
}
