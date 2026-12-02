package com.tommer.pigeonmemory

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.lifecycleScope
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import kotlinx.coroutines.launch
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.capture.ScreenshotWatcher
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.ui.DetailScreen
import com.tommer.pigeonmemory.ui.HomeScreen
import com.tommer.pigeonmemory.ui.OnboardingScreen
import com.tommer.pigeonmemory.ui.PigeonTheme
import com.tommer.pigeonmemory.ui.SettingsScreen

private val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_ANALYZE_PENDING = "com.tommer.pigeonmemory.ANALYZE_PENDING"
        const val ACTION_OPEN_DETAIL = "com.tommer.pigeonmemory.OPEN_DETAIL"
        const val EXTRA_ITEM_ID = "item_id"
    }

    private var pendingNavItemId by mutableStateOf<Long?>(null)

    /** 一次性權限請求；fire-and-forget，唔阻 UI。 */
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        // 未完成設定引導時，交由引導逐項請求權限，避免重複彈出授權視窗
        if (prefs.onboardingDone) requestRuntimePermissionsIfNeeded()
        handleCaptureIntent(intent)
        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var useDynamicColor by remember { mutableStateOf(prefs.useDynamicColor) }
            var accentColor by remember { mutableStateOf(prefs.accentColor) }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            PigeonTheme(
                darkTheme = darkTheme,
                useDynamicColor = useDynamicColor,
                accentColor = accentColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    var pendingTagQuery by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(pendingNavItemId) {
                        pendingNavItemId?.let { id ->
                            pendingNavItemId = null
                            nav.navigate("detail/$id") {
                                launchSingleTop = true
                            }
                        }
                    }
                    val startDestination = remember {
                        if (prefs.onboardingDone) "home" else "onboarding"
                    }
                    NavHost(
                        navController = nav,
                        startDestination = startDestination,
                        enterTransition = {
                            fadeIn(
                                animationSpec = tween(350, easing = emphasizedEasing)
                            ) + slideInHorizontally(
                                initialOffsetX = { it / 4 },
                                animationSpec = tween(350, easing = emphasizedEasing)
                            )
                        },
                        exitTransition = {
                            fadeOut(
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + slideOutHorizontally(
                                targetOffsetX = { -it / 4 },
                                animationSpec = tween(300, easing = emphasizedEasing)
                            )
                        },
                        popEnterTransition = {
                            fadeIn(
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + slideInHorizontally(
                                initialOffsetX = { -it / 4 },
                                animationSpec = tween(300, easing = emphasizedEasing)
                            )
                        },
                        popExitTransition = {
                            fadeOut(
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + slideOutHorizontally(
                                targetOffsetX = { it / 4 },
                                animationSpec = tween(300, easing = emphasizedEasing)
                            )
                        },
                        // 預測返回手勢由 NavHost 處理；離開的畫面會縮小、平移並淡出。
                        predictivePopEnterTransition = {
                            fadeIn(
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + scaleIn(
                                initialScale = 0.95f,
                                animationSpec = tween(300, easing = emphasizedEasing)
                            )
                        },
                        predictivePopExitTransition = {
                            scaleOut(
                                targetScale = 0.9f,
                                transformOrigin = TransformOrigin(0.5f, 0.5f),
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + slideOutHorizontally(
                                targetOffsetX = { it / 4 },
                                animationSpec = tween(300, easing = emphasizedEasing)
                            ) + fadeOut(
                                animationSpec = tween(300, easing = emphasizedEasing)
                            )
                        }
                    ) {
                        composable("onboarding") {
                            OnboardingScreen(onFinish = {
                                prefs.onboardingDone = true
                                nav.navigate("home") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            })
                        }
                        composable("home") {
                            HomeScreen(
                                onOpenItem = { nav.navigate("detail/$it") },
                                onOpenSettings = { nav.navigate("settings") },
                                initialQuery = pendingTagQuery,
                                onQueryConsumed = { pendingTagQuery = null }
                            )
                        }
                        composable("detail/{id}") { entry ->
                            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                            DetailScreen(
                                itemId = id,
                                onBack = { nav.popBackStack() },
                                onTagClick = { tag ->
                                    pendingTagQuery = tag
                                    nav.popBackStack()
                                }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { nav.popBackStack() },
                                themeMode = themeMode,
                                onThemeModeChange = {
                                    themeMode = it
                                    prefs.themeMode = it
                                },
                                useDynamicColor = useDynamicColor,
                                onUseDynamicColorChange = {
                                    useDynamicColor = it
                                    prefs.useDynamicColor = it
                                },
                                accentColor = accentColor,
                                onAccentColorChange = {
                                    accentColor = it
                                    prefs.accentColor = it
                                },
                                onOpenOnboarding = { nav.navigate("onboarding") }
                            )
                        }
                    }
                }
            }
        }
    }

    /** 首次啟動主動請求 POST_NOTIFICATIONS（API 33+）同 READ_MEDIA_IMAGES；唔阻塞 UI。 */
    private fun requestRuntimePermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.POST_NOTIFICATIONS
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
            != PackageManager.PERMISSION_GRANTED
        ) {
            missing += Manifest.permission.READ_MEDIA_IMAGES
        }
        if (missing.isEmpty()) return
        runCatching { permissionLauncher.launch(missing.toTypedArray()) }
    }

    override fun onResume() {
        super.onResume()
        // 自我修復：用戶開咗截圖監聽但 job 被系統清走／未排程時補排
        if (Prefs(this).screenshotWatch) ScreenshotJobService.schedule(this)
        // 備援：開返 App 即刻檢查有冇漏咗嘅截圖，唔使等 job 觸發
        if (Prefs(this).screenshotWatch) {
            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try { ScreenshotWatcher(this@MainActivity).checkLatest() } catch (e: Exception) { }
            }
        }
        // 清理過期 pending／卡住嘅 analyzing 條目
        lifecycleScope.launch {
            CaptureCoordinator.cleanupStale(this@MainActivity)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCaptureIntent(intent)
    }

    /** 支援由外部工具以 intent 觸發擷取；START_WATCH 俾自動化測試啟動監聽服務。 */
    private fun handleCaptureIntent(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_DETAIL) {
            val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1)
            if (itemId > 0) {
                pendingNavItemId = itemId
                com.tommer.pigeonmemory.capture.LiveUpdateManager.finish(this, itemId)
            }
            return
        }
        if (intent?.action == ACTION_ANALYZE_PENDING) {
            val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1)
            if (itemId > 0) {
                CaptureCoordinator.startAnalyzePending(this, itemId)
                pendingNavItemId = itemId
            }
            return
        }
        if (intent?.action == "com.tommer.pigeonmemory.START_WATCH") {
            Prefs(this).screenshotWatch = true
            ScreenshotJobService.schedule(this)
            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try { ScreenshotWatcher(this@MainActivity).checkLatest() } catch (e: Exception) { }
            }
            return
        }
    }
}
