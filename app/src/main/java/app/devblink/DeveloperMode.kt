package app.devblink

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log

/**
 * The one setting DevBlink changes: whether developer options are on.
 * USB and wireless debugging are separate settings and are never touched, so adb stays connected.
 */
class DeveloperMode(private val context: Context) {
    val hasPermission
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val isOn
        get() = Settings.Global.getInt(context.contentResolver, KEY, 0) == 1

    /** Returns false if Android refused the change. */
    fun set(on: Boolean): Boolean = try {
        Settings.Global.putInt(context.contentResolver, KEY, if (on) 1 else 0) && isOn == on
    } catch (e: SecurityException) {
        Log.w("DevBlink", "Can't change developer options", e)
        false
    }

    companion object {
        const val KEY = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
    }
}
