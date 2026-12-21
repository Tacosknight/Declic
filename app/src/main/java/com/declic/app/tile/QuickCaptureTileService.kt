package com.declic.app.tile

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.service.quicksettings.PendingIntentActivityWrapper
import androidx.core.service.quicksettings.TileServiceCompat
import com.declic.app.ui.quickcapture.QuickCaptureActivity

/**
 * Android Quick Settings Tile ("Déclic : + Idée") allowing instant brain-dump capture
 * from any application via an ultra-lightweight translucent overlay.
 */
class QuickCaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "Déclic : + Idée"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, QuickCaptureActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val wrapper = PendingIntentActivityWrapper(
            this,
            REQUEST_CODE_TILE_CAPTURE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT,
            false,
        )
        TileServiceCompat.startActivityAndCollapse(this, wrapper)
    }

    companion object {
        private const val REQUEST_CODE_TILE_CAPTURE = 7001
    }
}
