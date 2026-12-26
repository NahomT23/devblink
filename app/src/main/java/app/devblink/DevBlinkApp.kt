package app.devblink

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log

/** Connects the hide/restore logic to Android's timers and notification. */
class DevBlinkApp : Application() {
    val settings by lazy { SystemDevSettings(this) }
    val preferences by lazy { Preferences(this) }
    val shizuku by lazy { ShizukuSetup(this) }
    val controller by lazy {
        BlinkController(settings, PrefsSessionStore(this), SystemClock::elapsedRealtime)
    }

    val hasPermission
        get() = checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    override fun onCreate() {
        super.onCreate()
        // Covers the process or its alarm having been killed while settings were hidden.
        val session = controller.session ?: return
        if (controller.remaining(session) == 0L) restore() else setBackupAlarm(session.deadline)
    }

    fun hide(): HideResult {
        val result = controller.hide(preferences.mode, preferences.seconds * 1000L)
        val session = controller.session
        if (result == HideResult.HIDDEN && session != null) {
            setBackupAlarm(session.deadline)
            try {
                startForegroundService(Intent(this, RestoreService::class.java))
            } catch (e: IllegalStateException) {
                // Android refused a background start. The alarm still restores, just less punctually.
                Log.w("DevBlink", "Relying on the backup alarm", e)
            }
        }
        return result
    }

    fun restore(): RestoreResult {
        val result = controller.restore()
        if (result != RestoreResult.FAILED) getSystemService(AlarmManager::class.java).cancel(restoreIntent())
        RestoreService.stopIfRunning()
        return result
    }

    /** Ends the current session, or just turns developer options on if there isn't one. */
    fun turnOn(): Boolean = when (restore()) {
        RestoreResult.RESTORED -> true
        RestoreResult.NOTHING_TO_RESTORE -> settings.set(DevSetting.DEVELOPER_OPTIONS, true)
        RestoreResult.FAILED -> false
    }

    private fun setBackupAlarm(deadline: Long) {
        getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, deadline, restoreIntent())
    }

    fun restoreIntent(): PendingIntent = PendingIntent.getBroadcast(
        this, 0, Intent(this, RestoreReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
}

val Context.devBlink get() = applicationContext as DevBlinkApp
