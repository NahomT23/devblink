package app.devblink

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

/** A system setting DevBlink can switch. */
enum class DevSetting(val key: String, val label: String) {
    DEVELOPER_OPTIONS(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, "developer options"),
    USB_DEBUGGING(Settings.Global.ADB_ENABLED, "USB debugging"),
    WIRELESS_DEBUGGING("adb_wifi_enabled", "wireless debugging"), // Not in the public SDK.
}

/** What the user wants switched along with developer options. */
data class Together(
    val usb: Boolean = false,
    val wireless: Boolean = false,
    /** Turning debugging off ends the adb session, so it's a separate choice. */
    val turnOffToo: Boolean = false,
) {
    val any get() = usb || wireless

    val debugging
        get() = buildList {
            if (usb) add(DevSetting.USB_DEBUGGING)
            if (wireless) add(DevSetting.WIRELESS_DEBUGGING)
        }
}

/**
 * The settings to change, in order. Debugging goes on after developer options and off before them.
 * [wasOn] is the debugging that was on at the last turn-off, or null if that isn't known.
 */
internal fun settingsToChange(on: Boolean, together: Together, wasOn: Set<DevSetting>? = null): List<DevSetting> =
    when {
        on -> listOf(DevSetting.DEVELOPER_OPTIONS) + together.debugging.filter { wasOn == null || it in wasOn }
        together.turnOffToo -> together.debugging.reversed() + DevSetting.DEVELOPER_OPTIONS
        else -> listOf(DevSetting.DEVELOPER_OPTIONS)
    }

/** For example "Off, USB debugging still on", because a bank may check for debugging too. */
internal fun statusText(on: Boolean, usb: Boolean, wireless: Boolean): String = when {
    on -> "On"
    usb && wireless -> "Off, debugging still on"
    usb -> "Off, USB debugging still on"
    wireless -> "Off, wireless debugging still on"
    else -> "Off"
}

/** Says what went wrong and what to do about it, or null if nothing did. */
internal fun problemText(failed: List<DevSetting>, blockedByAdmin: Boolean): String? {
    if (failed.isEmpty()) return null
    val names = failed.joinToString(" and ") { it.label }
    return if (blockedByAdmin) {
        "Your work or school blocks changes to $names on this phone. Ask its administrator to allow it."
    } else {
        "Android refused to change $names. Try again. If it still fails, restart your phone or change it in Settings."
    }
}

/** Switches developer options, and whatever the user chose to switch with them. */
class DeveloperMode(private val context: Context) {
    private val prefs = context.getSharedPreferences("together", Context.MODE_PRIVATE)

    val hasPermission
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val isOn get() = isOn(DevSetting.DEVELOPER_OPTIONS)

    val status get() = statusText(isOn, isOn(DevSetting.USB_DEBUGGING), isOn(DevSetting.WIRELESS_DEBUGGING))

    val together
        get() = Together(
            usb = prefs.getBoolean("usb", false),
            wireless = prefs.getBoolean("wireless", false),
            turnOffToo = prefs.getBoolean("turnOffToo", false),
        )

    /** The debugging that was on when DevBlink last turned developer options off. */
    private var wasOn: Set<DevSetting>?
        get() = prefs.getStringSet("wasOn", null)?.let { saved ->
            DevSetting.entries.filter { it.name in saved }.toSet()
        }
        set(value) = prefs.edit { putStringSet("wasOn", value?.map { it.name }?.toSet()) }

    /**
     * Saves the user's choice. Anything newly ticked goes on now if developer options are on,
     * and otherwise the next time they are. Returns the settings Android refused to change.
     */
    fun choose(new: Together): List<DevSetting> {
        val added = new.debugging - together.debugging.toSet()
        prefs.edit {
            putBoolean("usb", new.usb)
            putBoolean("wireless", new.wireless)
            putBoolean("turnOffToo", new.turnOffToo)
        }
        if (!isOn) {
            wasOn = wasOn?.plus(added)
            return emptyList()
        }
        wasOn = null // Left over if developer options were turned on somewhere else.
        return added.filterNot { write(it, true) }
    }

    /** Returns the settings Android refused to change, so an empty list means it worked. */
    fun set(on: Boolean): List<DevSetting> {
        val changes = settingsToChange(on, together, wasOn)
        val debuggingOn = setOf(DevSetting.USB_DEBUGGING, DevSetting.WIRELESS_DEBUGGING).filter(::isOn).toSet()
        if (!on && isOn) wasOn = debuggingOn
        val failed = changes.filterNot { write(it, on) }
        // Developer options stayed on, so don't leave the debugging that goes with them off.
        if (!on && DevSetting.DEVELOPER_OPTIONS in failed) {
            changes.filter { it in debuggingOn }.forEach { write(it, true) }
        }
        // Forget it once used, in case developer options are next turned off somewhere else.
        if (on && failed.isEmpty()) wasOn = null
        return failed
    }

    fun problem(failed: List<DevSetting>): String? = problemText(
        failed,
        context.getSystemService(UserManager::class.java)
            .hasUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES),
    )

    private fun isOn(setting: DevSetting): Boolean = try {
        Settings.Global.getInt(context.contentResolver, setting.key, 0) == 1
    } catch (e: SecurityException) { // Some Android versions hide settings that aren't in the public SDK.
        Log.w("DevBlink", "Can't read ${setting.key}", e)
        false
    }

    private fun write(setting: DevSetting, on: Boolean): Boolean = try {
        Settings.Global.putInt(context.contentResolver, setting.key, if (on) 1 else 0) &&
            (setting != DevSetting.DEVELOPER_OPTIONS || isOn == on)
    } catch (e: SecurityException) {
        Log.w("DevBlink", "Can't change ${setting.key}", e)
        false
    }
}
