package com.tommer.pigeonmemory

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.tommer.pigeonmemory.capture.ScreenshotJobService
import com.tommer.pigeonmemory.capture.ScreenshotWatcher
import com.tommer.pigeonmemory.util.Prefs
import com.tommer.pigeonmemory.util.localizedContext
import com.tommer.pigeonmemory.ui.ArchiveScreen
import com.tommer.pigeonmemory.ui.DetailScreen
import com.tommer.pigeonmemory.ui.HomeScreen
import com.tommer.pigeonmemory.ui.MemoryViewModel
import com.tommer.pigeonmemory.ui.OnboardingScreen
import com.tommer.pigeonmemory.ui.PigeonTheme
import com.tommer.pigeonmemory.ui.SettingsScreen

private val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_OPEN_DETAIL = "com.tommer.pigeonmemory.OPEN_DETAIL"
        const val EXTRA_ITEM_ID = "item_id"
        private const val CLEANUP_THROTTLE_MS = 60_000L
        private var lastCleanupElapsedMs = -1L
    }

    private var pendingNavItemId by mutableStateOf<Long?>(null)

    /** 一次性權限請求；fire-and-forget，唔阻 UI。 */
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        if (savedInstanceState == null) {
            // 未完成設定引導時，交由引導逐項請求權限；完成後最多主動請求一次，避免旋轉或重複開啟時反覆彈出
            if (prefs.onboardingDone && !prefs.runtimePermissionsPrompted) {
                requestRuntimePermissionsIfNeeded(prefs)
            }
            handleCaptureIntent(intent)
        }
        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var useDynamicColor by remember { mutableStateOf(prefs.useDynamicColor) }
            var accentColor by remember { mutableStateOf(prefs.accentColor) }
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(darkTheme) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
                onDispose { }
            }
            PigeonTheme(
                darkTheme = darkTheme,
                useDynamicColor = useDynamicColor,
                accentColor = accentColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    val memoryViewModel: MemoryViewModel = viewModel()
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
                    // 返回轉場：按鈕返回（pop*）同邊緣手勢返回（predictivePop*）共用同一組定義。
                    // predictivePop* 不可省略：省略唔會繼承 pop*，手勢返回會退回框架預設淡入淡出。
                    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
                        fadeIn(
                            animationSpec = tween(300, easing = emphasizedEasing)
                        ) + slideInHorizontally(
                            initialOffsetX = { -it / 4 },
                            animationSpec = tween(300, easing = emphasizedEasing)
                        )
                    }
                    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
                        fadeOut(
                            animationSpec = tween(350, easing = emphasizedEasing)
                        ) + slideOutHorizontally(
                            targetOffsetX = { it / 4 },
                            animationSpec = tween(350, easing = emphasizedEasing)
                        )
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
                        popEnterTransition = popEnter,
                        popExitTransition = popExit,
                        predictivePopEnterTransition = { popEnter() },
                        predictivePopExitTransition = { popExit() }
                    ) {
                        composable("onboarding") {
                            OnboardingScreen(onFinish = {
                                if (prefs.onboardingDone) {
                                    if (!nav.popBackStack()) {
                                        nav.navigate("home") {
                                            popUpTo("onboarding") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                } else {
                                    prefs.onboardingDone = true
                                    nav.navigate("home") {
                                        popUpTo("onboarding") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            })
                        }
                        composable("home") {
                            HomeScreen(
                                vm = memoryViewModel,
                                onOpenItem = { nav.navigate("detail/$it") { launchSingleTop = true } },
                                onOpenSettings = { nav.navigate("settings") { launchSingleTop = true } },
                                onOpenArchive = { nav.navigate("archive") { launchSingleTop = true } },
                                initialQuery = pendingTagQuery,
                                onQueryConsumed = { pendingTagQuery = null }
                            )
                        }
                        composable("archive") {
                            ArchiveScreen(
                                vm = memoryViewModel,
                                onBack = { nav.popBackStack() },
                                onOpenItem = { nav.navigate("detail/$it") { launchSingleTop = true } }
                            )
                        }
                        composable("detail/{id}") { entry ->
                            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
                            key(id) {
                                DetailScreen(
                                    itemId = id,
                                    vm = memoryViewModel,
                                    onBack = { nav.popBackStack() },
                                    onTagClick = { tag ->
                                        pendingTagQuery = tag
                                        if (!nav.popBackStack("home", false)) nav.popBackStack()
                                    }
                                )
                            }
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
                                onOpenOnboarding = { nav.navigate("onboarding") { launchSingleTop = true } }
                            )
                        }
                    }
                }
            }
        }
    }

    /** 引導完成後最多主動請求一次 POST_NOTIFICATIONS（API 33+）與 READ_MEDIA_IMAGES；不阻塞 UI。 */
    private fun requestRuntimePermissionsIfNeeded(prefs: Prefs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (prefs.runtimePermissionsPrompted) return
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
        prefs.runtimePermissionsPrompted = true
        if (missing.isEmpty()) return
        runCatching { permissionLauncher.launch(missing.toTypedArray()) }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) {
            if (Prefs(this@MainActivity).screenshotWatch) {
                // 自我修復：用戶開咗截圖監聽但 job 被系統清走／未排程時補排
                ScreenshotJobService.schedule(this@MainActivity)
                // 備援：開返 App 即刻檢查有冇漏咗嘅截圖，唔使等 job 觸發
                try {
                    ScreenshotWatcher(this@MainActivity).checkLatest()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) { }
            }
        }
        // 清理過期 pending／卡住的 analyzing 條目（每 60 秒最多執行一次）
        val nowElapsed = SystemClock.elapsedRealtime()
        if (lastCleanupElapsedMs < 0L || nowElapsed - lastCleanupElapsedMs >= CLEANUP_THROTTLE_MS) {
            lastCleanupElapsedMs = nowElapsed
            lifecycleScope.launch(Dispatchers.IO) {
                CaptureCoordinator.cleanupStale(this@MainActivity)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
        // 用 BUILD_TYPE 而唔用 BuildConfig.DEBUG：debug buildType 設咗 isDebuggable=false，DEBUG 恆為 false，會連 smoke 都封埋
        if (BuildConfig.BUILD_TYPE == "debug" && intent?.action == "com.tommer.pigeonmemory.START_WATCH") {
            Prefs(this).screenshotWatch = true
            ScreenshotJobService.schedule(this)
            lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    ScreenshotWatcher(this@MainActivity).checkLatest()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) { }
            }
            return
        }
    }
}
