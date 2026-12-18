package com.tommer.pigeonmemory.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.tommer.pigeonmemory.MainActivity
import com.tommer.pigeonmemory.PigeonApp
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.capture.QuickCaptureActivity
import com.tommer.pigeonmemory.data.WidgetMemoryItem
import com.tommer.pigeonmemory.ui.formatTime
import com.tommer.pigeonmemory.util.localizedContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val WIDGET_MIN_ITEMS = 2
internal const val WIDGET_DEFAULT_ITEMS = 3
internal const val WIDGET_MAX_ITEMS = 5
private const val WIDGET_CHROME_HEIGHT_DP = 56
private const val WIDGET_ROW_HEIGHT_DP = 44

/**
 * 依小工具 `OPTION_APPWIDGET_MIN_HEIGHT`（dp）推算可完整顯示而不裁切最後一列的筆數：
 * - 未提供高度（<= 0）時採預設 3 筆；
 * - 緊湊高度（< 188dp）顯示 2 筆；
 * - 較高尺寸依序遞增至最多 5 筆（>= 276dp）。
 */
internal fun resolveWidgetRowCount(minHeightDp: Int): Int {
    if (minHeightDp <= 0) return WIDGET_DEFAULT_ITEMS
    val fit = (minHeightDp - WIDGET_CHROME_HEIGHT_DP) / WIDGET_ROW_HEIGHT_DP
    return fit.coerceIn(WIDGET_MIN_ITEMS, WIDGET_MAX_ITEMS)
}

/**
 * 桌面小工具：顯示最近 2 至 5 則已完成且未封存的記憶（依小工具高度自動調整），並提供快速擷取入口。
 * 點按標題列開啟 App 首頁；點按「擷取」啟動 QuickCaptureActivity；點按項目開啟該記憶詳情頁。
 */
class MemoryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        try {
            scope.launch {
                try {
                    refreshWidgets(appContext, appWidgetManager, appWidgetIds)
                } catch (t: Throwable) {
                    Log.w(TAG, "Widget update failed", t)
                } finally {
                    pendingResult.finish()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to schedule widget update", t)
            pendingResult.finish()
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        try {
            scope.launch {
                try {
                    refreshWidget(appContext, appWidgetManager, appWidgetId, newOptions)
                } catch (t: Throwable) {
                    Log.w(TAG, "Widget options update failed", t)
                } finally {
                    pendingResult.finish()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to schedule widget options update", t)
            pendingResult.finish()
        }
    }

    private data class ItemSlot(
        val containerId: Int,
        val titleId: Int,
        val metaId: Int,
        val dividerBeforeId: Int?
    )

    companion object {
        private const val TAG = "MemoryWidget"
        private const val MAX_ITEMS = WIDGET_MAX_ITEMS
        private const val REQ_OPEN_HOME = 10_000_001
        private const val REQ_QUICK_CAPTURE = 10_000_002
        private const val REQ_ITEM_BASE = 11_000_000

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val ITEM_SLOTS = listOf(
            ItemSlot(
                containerId = R.id.widget_item_0,
                titleId = R.id.widget_item_0_title,
                metaId = R.id.widget_item_0_meta,
                dividerBeforeId = null
            ),
            ItemSlot(
                containerId = R.id.widget_item_1,
                titleId = R.id.widget_item_1_title,
                metaId = R.id.widget_item_1_meta,
                dividerBeforeId = R.id.widget_divider_1
            ),
            ItemSlot(
                containerId = R.id.widget_item_2,
                titleId = R.id.widget_item_2_title,
                metaId = R.id.widget_item_2_meta,
                dividerBeforeId = R.id.widget_divider_2
            ),
            ItemSlot(
                containerId = R.id.widget_item_3,
                titleId = R.id.widget_item_3_title,
                metaId = R.id.widget_item_3_meta,
                dividerBeforeId = R.id.widget_divider_3
            ),
            ItemSlot(
                containerId = R.id.widget_item_4,
                titleId = R.id.widget_item_4_title,
                metaId = R.id.widget_item_4_meta,
                dividerBeforeId = R.id.widget_divider_4
            )
        )

        /** 同步等待所有桌面小工具實例更新完成；適用於 BroadcastReceiver／Service 結束前，避免進程凍結導致漏更。 */
        suspend fun updateAllNow(context: Context) {
            try {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                val ids = manager.getAppWidgetIds(
                    ComponentName(appContext, MemoryWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                withContext(Dispatchers.IO) {
                    refreshWidgets(appContext, manager, ids)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Widget refresh failed", t)
            }
        }

        /** 主動更新所有桌面小工具實例（非同步，不阻塞呼叫端）；無實例時立即返回，失敗不影響呼叫端。 */
        fun updateAll(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext) ?: return
                val ids = manager.getAppWidgetIds(
                    ComponentName(appContext, MemoryWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return
                scope.launch {
                    runCatching {
                        refreshWidgets(appContext, manager, ids)
                    }.onFailure { t ->
                        Log.w(TAG, "Widget refresh failed", t)
                    }
                }
            }
        }

        private suspend fun refreshWidgets(
            appContext: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = appContext as? PigeonApp ?: return
            val items = app.repository.recentDoneForWidget(MAX_ITEMS)
            for (widgetId in appWidgetIds) {
                val options = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                val maxRows = resolveRowCount(options)
                val views = buildRemoteViews(appContext, items, maxRows)
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private suspend fun refreshWidget(
            appContext: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            options: Bundle?
        ) {
            val app = appContext as? PigeonApp ?: return
            val items = app.repository.recentDoneForWidget(MAX_ITEMS)
            val maxRows = resolveRowCount(options)
            val views = buildRemoteViews(appContext, items, maxRows)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun resolveRowCount(options: Bundle?): Int {
            val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            return resolveWidgetRowCount(minHeightDp)
        }

        private fun buildRemoteViews(
            context: Context,
            items: List<WidgetMemoryItem>,
            maxRows: Int
        ): RemoteViews {
            val localizedCtx = localizedContext(context)
            val views = RemoteViews(context.packageName, R.layout.widget_memory)

            views.setTextViewText(R.id.widget_title, localizedCtx.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_btn_capture, localizedCtx.getString(R.string.widget_capture))
            views.setContentDescription(
                R.id.widget_btn_capture,
                localizedCtx.getString(R.string.shortcut_quick_capture)
            )
            views.setTextViewText(R.id.widget_empty, localizedCtx.getString(R.string.widget_empty))

            val homePi = homePendingIntent(context)
            views.setOnClickPendingIntent(R.id.widget_header, homePi)
            views.setOnClickPendingIntent(R.id.widget_empty, homePi)
            views.setOnClickPendingIntent(R.id.widget_btn_capture, capturePendingIntent(context))

            val visibleItems = items.take(maxRows.coerceIn(WIDGET_MIN_ITEMS, MAX_ITEMS))
            if (visibleItems.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setViewVisibility(R.id.widget_list_container, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_empty, View.GONE)
                views.setViewVisibility(R.id.widget_list_container, View.VISIBLE)
                ITEM_SLOTS.forEachIndexed { index, slot ->
                    val item = visibleItems.getOrNull(index)
                    if (item != null) {
                        slot.dividerBeforeId?.let { views.setViewVisibility(it, View.VISIBLE) }
                        views.setViewVisibility(slot.containerId, View.VISIBLE)
                        views.setTextViewText(
                            slot.titleId,
                            item.title.ifBlank { localizedCtx.getString(R.string.widget_untitled_memory) }
                        )
                        views.setTextViewText(slot.metaId, formatMeta(localizedCtx, item))
                        views.setOnClickPendingIntent(
                            slot.containerId,
                            detailPendingIntent(context, item.id)
                        )
                    } else {
                        slot.dividerBeforeId?.let { views.setViewVisibility(it, View.GONE) }
                        views.setViewVisibility(slot.containerId, View.GONE)
                    }
                }
            }
            return views
        }

        private fun formatMeta(context: Context, item: WidgetMemoryItem): String {
            val rawCategory = item.category.trim()
            val category = if (rawCategory == "待分類") {
                context.getString(R.string.home_category_uncategorized)
            } else {
                rawCategory
            }
            val timeText = formatTime(context, item.createdAt)
            return if (category.isNotEmpty()) "$category · $timeText" else timeText
        }

        private fun homePendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQ_OPEN_HOME,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun capturePendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, QuickCaptureActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context,
                REQ_QUICK_CAPTURE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun detailPendingIntent(context: Context, itemId: Long): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_DETAIL
                putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val requestCode = REQ_ITEM_BASE + (itemId and 0x0FFF_FFFFL).toInt()
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
