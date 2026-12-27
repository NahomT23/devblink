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
        DevSetting.entries.forEach {
            contentResolver.registerContentObserver(Settings.Global.getUriFor(it.key), false, observer)
        }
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
        val failed = developerMode.set(on)
        if (failed.isNotEmpty()) openApp(failed)
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (developerMode.isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (developerMode.hasPermission) developerMode.status else "Tap to set up"
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp(failed: List<DevSetting> = emptyList()) {
        val intent = MainActivity.intent(this, failed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, flags))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
