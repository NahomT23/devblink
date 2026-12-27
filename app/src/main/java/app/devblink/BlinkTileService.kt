package app.devblink

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Tap to turn developer options off, tap again to turn them on. */
class BlinkTileService : TileService() {
    private val developerMode by lazy { DeveloperMode(this) }
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    override fun onStartListening() {
        contentResolver.registerContentObserver(Settings.Global.getUriFor(DevSetting.DEVELOPER_OPTIONS.key), false, observer)
        refresh()
    }

    override fun onStopListening() = contentResolver.unregisterContentObserver(observer)

    override fun onClick() {
        when {
            !developerMode.hasPermission -> openApp()
            developerMode.isOn -> set(false)
            // Turning developer options on needs an unlocked phone.
            isLocked -> unlockAndRun { set(true) }
            else -> set(true)
        }
    }

    private fun set(on: Boolean) {
        if (!developerMode.set(on)) openApp()
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (developerMode.isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            !developerMode.hasPermission -> "Tap to set up"
            developerMode.isOn -> "On"
            else -> "Off"
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
