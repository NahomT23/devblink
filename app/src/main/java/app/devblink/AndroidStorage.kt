package app.devblink

import android.content.Context
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit

class SystemDevSettings(context: Context) : DevSettings {
    private val resolver = context.contentResolver

    private val DevSetting.key
        get() = when (this) {
            DevSetting.DEVELOPER_OPTIONS -> Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
            DevSetting.USB_DEBUGGING -> Settings.Global.ADB_ENABLED
            DevSetting.WIRELESS_DEBUGGING -> "adb_wifi_enabled" // Not in the public SDK.
        }

    override fun isOn(setting: DevSetting) = try {
        Settings.Global.getInt(resolver, setting.key, 0) == 1
    } catch (e: SecurityException) {
        Log.w("DevBlink", "Can't read ${setting.key}", e)
        false
    }

    override fun set(setting: DevSetting, on: Boolean) = try {
        Settings.Global.putInt(resolver, setting.key, if (on) 1 else 0)
    } catch (e: SecurityException) {
        Log.w("DevBlink", "Can't change ${setting.key}", e)
        false
    }
}

class PrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    // commit() rather than apply(): the save has to finish before settings change.
    override fun save(session: Session) = prefs.edit()
        .putStringSet("turnedOff", session.turnedOff.map { it.name }.toSet())
        .putLong("deadline", session.deadline)
        .putLong("duration", session.duration)
        .commit()

    override fun load(): Session? {
        val names = prefs.getStringSet("turnedOff", null) ?: return null
        return Session(
            names.map(DevSetting::valueOf).toSet(),
            prefs.getLong("deadline", 0),
            prefs.getLong("duration", 0),
        )
    }

    override fun clear() = prefs.edit(commit = true) { clear() }
}

/** The user's choices from the main screen. */
class Preferences(context: Context) {
    private val prefs = context.getSharedPreferences("preferences", Context.MODE_PRIVATE)

    var mode: Mode
        get() = if (prefs.getBoolean("full", false)) Mode.FULL else Mode.LIGHT
        set(value) = prefs.edit { putBoolean("full", value == Mode.FULL) }

    var seconds: Int
        get() = prefs.getInt("seconds", 180)
        set(value) = prefs.edit { putInt("seconds", value) }

    var tileAdded: Boolean
        get() = prefs.getBoolean("tileAdded", false)
        set(value) = prefs.edit { putBoolean("tileAdded", value) }

    var setupDismissed: Boolean
        get() = prefs.getBoolean("setupDismissed", false)
        set(value) = prefs.edit { putBoolean("setupDismissed", value) }
}
