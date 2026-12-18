package com.tommer.pigeonmemory.capture

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.tommer.pigeonmemory.R
import com.tommer.pigeonmemory.util.localizedContext

class QuickCaptureTileService : TileService() {
    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val intent = Intent(this, QuickCaptureActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            // 動作型磁貼（點擊即擷取），非開關：保持未選中狀態，避免永遠呈選中色。
            label = localizedContext(this@QuickCaptureTileService)
                .getString(R.string.capture_quick_capture_label)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }
}
