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
import android.text.format.DateFormat
import java.util.Date

class BlinkTileService : TileService() {
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    override fun onTileAdded() {
        devBlink.preferences.tileAdded = true
    }

    override fun onTileRemoved() {
        devBlink.preferences.tileAdded = false
    }

    override fun onStartListening() {
        contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED), false, observer,
        )
        refresh()
    }

    override fun onStopListening() = contentResolver.unregisterContentObserver(observer)

    override fun onClick() {
        val app = devBlink
        when {
            !app.hasPermission -> openApp()
            app.controller.session == null && app.settings.isOn(DevSetting.DEVELOPER_OPTIONS) -> {
                if (app.hide() == HideResult.FAILED) openApp()
                refresh()
            }
            // Turning developer mode on needs an unlocked phone.
            isLocked -> unlockAndRun(::turnOn)
            else -> turnOn()
        }
    }

    private fun turnOn() {
        devBlink.turnOn()
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val app = devBlink
        val session = app.controller.session
        val on = app.settings.isOn(DevSetting.DEVELOPER_OPTIONS)
        tile.state = if (on && session == null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            !app.hasPermission -> "Tap to set up"
            session != null -> {
                val back = Date(System.currentTimeMillis() + app.controller.remaining(session))
                "Back at ${DateFormat.getTimeFormat(this).format(back)}"
            }
            on -> "On"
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
