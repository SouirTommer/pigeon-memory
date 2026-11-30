package com.tommer.pigeonmemory

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.lifecycleScope
import com.tommer.pigeonmemory.analysis.NanoUpgradeManager
import com.tommer.pigeonmemory.capture.CaptureCoordinator
import com.tommer.pigeonmemory.capture.MediaProjectionCapture
import kotlinx.coroutines.launch
import com.tommer.pigeonmemory.capture.SnapKeyPressHandler
import com.tommer.pigeonmemory.capture.SnapKeyService
import com.tommer.pigeonmemory.data.MemoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tommer.pigeonmemory.ui.DetailScreen
import com.tommer.pigeonmemory.ui.HomeScreen
import com.tommer.pigeonmemory.ui.PigeonTheme
import com.tommer.pigeonmemory.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_ANALYZE_PENDING = "com.tommer.pigeonmemory.ANALYZE_PENDING"
        const val EXTRA_ITEM_ID = "item_id"
    }

    private var pendingCapture = false
    private var pendingNavItemId by mutableStateOf<Long?>(null)

    /** 未授權 MANAGE_MEDIA 時嘅批量刪原圖：彈過一次就唔好每次 resume 都彈。 */
    private var mediaDeletePrompted = false
    private var mediaCleanupRunning = false
    private var pendingDeleteItems: List<MemoryItem> = emptyList()

    private val mediaDeleteLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val items = pendingDeleteItems
                pendingDeleteItems = emptyList()
                mediaDeletePrompted = false
                lifecycleScope.launch(Dispatchers.IO) {
                    val repo = (application as PigeonApp).repository
                    items.forEach { item ->
                        repo.getById(item.id)?.let { repo.update(it.copy(sourceUri = null)) }
                    }
                }
            }
            // 用戶拒絕咗就唔再彈（要等下次撳分析或者重開 app）
        }

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                SnapKeyService.startWithProjection(
                    this, result.resultCode, result.data!!, pendingCapture
                )
            }
            pendingCapture = false
        }

    /** 請求螢幕擷取授權（MediaProjection）；captureAfter=true 時授權後即刻擷取。 */
    fun requestProjection(captureAfter: Boolean) {
        pendingCapture = captureAfter
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleCaptureIntent(intent)
        setContent {
            PigeonTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    LaunchedEffect(pendingNavItemId) {
                        pendingNavItemId?.let { id ->
                            pendingNavItemId = null
                            nav.navigate("detail/$id")
                        }
                    }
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

    override fun onResume() {
        super.onResume()
        // AICore 擋背景呼叫：擷取時 Nano 用唔到嘅條目，返到前景就用 Nano 補分析升級；
        // 同時清理過期 pending／卡住嘅 analyzing 條目
        lifecycleScope.launch {
            CaptureCoordinator.cleanupStale(this@MainActivity)
            NanoUpgradeManager.upgradePending(this@MainActivity)
        }
        cleanupGalleryOriginals()
    }

    /**
     * 已分析完成但仲留住圖庫原圖嘅條目：
     * 已授權 MANAGE_MEDIA 就背景靜靜刪；未授權就一次過彈一個批量確認。
     */
    private fun cleanupGalleryOriginals() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return // createDeleteRequest 要 API 30+
        if (mediaCleanupRunning) return
        mediaCleanupRunning = true
        lifecycleScope.launch {
            try {
                val repo = (application as PigeonApp).repository
                val targets = repo.doneWithSourceUri()
                if (targets.isEmpty()) return@launch

                val canManage =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(this@MainActivity)
                if (canManage) {
                    withContext(Dispatchers.IO) {
                        targets.forEach { item ->
                            val uriString = item.sourceUri ?: return@forEach
                            try {
                                val request = MediaStore.createDeleteRequest(
                                    contentResolver, listOf(Uri.parse(uriString))
                                )
                                startIntentSender(request.intentSender, null, 0, 0, 0)
                                repo.getById(item.id)?.let { repo.update(it.copy(sourceUri = null)) }
                            } catch (e: Exception) {
                                // 單張失敗唔理，下次 resume 再試
                            }
                        }
                    }
                } else if (!mediaDeletePrompted) {
                    val uris = targets.mapNotNull { it.sourceUri?.let { s -> Uri.parse(s) } }
                    if (uris.isNotEmpty()) {
                        mediaDeletePrompted = true
                        pendingDeleteItems = targets
                        val request = MediaStore.createDeleteRequest(contentResolver, uris)
                        mediaDeleteLauncher.launch(
                            IntentSenderRequest.Builder(request.intentSender).build()
                        )
                    }
                }
            } catch (e: Exception) {
                // 刪相失敗唔好影響開 app
            } finally {
                mediaCleanupRunning = false
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleCaptureIntent(intent)
    }

    /** 支援由 SnapKey Mapper 等工具以 intent 觸發擷取；START_WATCH 俾自動化測試啟動監聽服務。 */
    private fun handleCaptureIntent(intent: Intent?) {
        if (intent?.action == ACTION_ANALYZE_PENDING) {
            val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1)
            if (itemId > 0) {
                CaptureCoordinator.startAnalyzePending(this, itemId)
                pendingNavItemId = itemId
            }
            return
        }
        if (intent?.action == "com.tommer.pigeonmemory.START_WATCH") {
            SnapKeyService.start(this)
            return
        }
        if (intent?.action == "com.tommer.pigeonmemory.CAPTURE") {
            if (MediaProjectionCapture.isReady()) {
                SnapKeyPressHandler.captureNow(this)
            } else {
                requestProjection(captureAfter = true)
            }
        }
    }
}
