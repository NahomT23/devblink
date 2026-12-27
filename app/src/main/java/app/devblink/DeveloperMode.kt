package app.devblink

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/** A system setting DevBlink can switch. */
enum class DevSetting(val key: String) {
    DEVELOPER_OPTIONS(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
    USB_DEBUGGING(Settings.Global.ADB_ENABLED),
    WIRELESS_DEBUGGING("adb_wifi_enabled"), // Not in the public SDK.
}

/** What the user wants switched along with developer options. */
data class Together(
    val usb: Boolean = false,
    val wireless: Boolean = false,
    /** Turning debugging off ends the adb session, so it's a separate choice. */
    val turnOffToo: Boolean = false,
) {
    val any get() = usb || wireless
}

/** The settings to change, in order. Debugging goes on after developer options and off before them. */
internal fun settingsToChange(on: Boolean, together: Together): List<DevSetting> {
    val debugging = buildList {
        if (together.usb) add(DevSetting.USB_DEBUGGING)
        if (together.wireless) add(DevSetting.WIRELESS_DEBUGGING)
    }
    return when {
        on -> listOf(DevSetting.DEVELOPER_OPTIONS) + debugging
        together.turnOffToo -> debugging.reversed() + DevSetting.DEVELOPER_OPTIONS
        else -> listOf(DevSetting.DEVELOPER_OPTIONS)
    }
}

/** Switches developer options, and whatever the user chose to switch with them. */
class DeveloperMode(private val context: Context) {
    private val prefs = context.getSharedPreferences("together", Context.MODE_PRIVATE)

    val hasPermission
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val isOn
        get() = Settings.Global.getInt(context.contentResolver, DevSetting.DEVELOPER_OPTIONS.key, 0) == 1

    var together: Together
        get() = Together(
            usb = prefs.getBoolean("usb", false),
            wireless = prefs.getBoolean("wireless", false),
            turnOffToo = prefs.getBoolean("turnOffToo", false),
        )
        set(value) = prefs.edit {
            putBoolean("usb", value.usb)
            putBoolean("wireless", value.wireless)
            putBoolean("turnOffToo", value.turnOffToo)
        }

    /** Returns false if Android refused any of the changes. */
    fun set(on: Boolean): Boolean =
        settingsToChange(on, together).map { write(it, on) }.all { it } && isOn == on

    private fun write(setting: DevSetting, on: Boolean): Boolean = try {
        Settings.Global.putInt(context.contentResolver, setting.key, if (on) 1 else 0)
    } catch (e: SecurityException) {
        Log.w("DevBlink", "Can't change ${setting.key}", e)
        false
    }
}
