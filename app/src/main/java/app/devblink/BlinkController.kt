package app.devblink

/** A system setting DevBlink can switch off and back on. */
enum class DevSetting { DEVELOPER_OPTIONS, USB_DEBUGGING, WIRELESS_DEBUGGING }

enum class Mode(val covers: Set<DevSetting>) {
    /** Hides only the developer options flag. Debugging stays connected. */
    LIGHT(setOf(DevSetting.DEVELOPER_OPTIONS)),

    /** Turns off debugging as well, for apps that check for it. */
    FULL(DevSetting.entries.toSet()),
}

/** One hide-and-restore cycle. [deadline] is in milliseconds since boot. */
data class Session(val turnedOff: Set<DevSetting>, val deadline: Long, val duration: Long)

interface DevSettings {
    fun isOn(setting: DevSetting): Boolean

    /** Returns false if the system refused the change. */
    fun set(setting: DevSetting, on: Boolean): Boolean
}

interface SessionStore {
    /** Must be on disk by the time save returns true. */
    fun save(session: Session): Boolean
    fun load(): Session?
    fun clear()
}

enum class HideResult { HIDDEN, ALREADY_HIDDEN, NOTHING_TO_HIDE, FAILED }
enum class RestoreResult { RESTORED, NOTHING_TO_RESTORE, FAILED }

/** The save, turn off, restore logic. Free of Android classes so it can be unit tested. */
class BlinkController(
    private val settings: DevSettings,
    private val store: SessionStore,
    private val now: () -> Long,
) {
    val session: Session? @Synchronized get() = store.load()

    @Synchronized
    fun hide(mode: Mode, duration: Long): HideResult {
        // Never replace a saved session: it is the only record of what was on.
        if (store.load() != null) return HideResult.ALREADY_HIDDEN

        val on = mode.covers.filter(settings::isOn).toSet()
        if (on.isEmpty()) return HideResult.NOTHING_TO_HIDE

        // Save first, so a crash after this point can still be undone.
        if (!store.save(Session(on, now() + duration, duration))) {
            store.clear()
            return HideResult.FAILED
        }
        // Debugging goes off before the developer flag, and comes back after it.
        if (!on.sortedDescending().all { settings.set(it, false) }) {
            restore()
            return HideResult.FAILED
        }
        return HideResult.HIDDEN
    }

    /** Turns back on exactly what [hide] turned off. Keeps the session if that fails, so it can be retried. */
    @Synchronized
    fun restore(): RestoreResult {
        val session = store.load() ?: return RestoreResult.NOTHING_TO_RESTORE
        val results = session.turnedOff.sorted().map { settings.set(it, true) }
        if (!results.all { it }) return RestoreResult.FAILED
        store.clear()
        return RestoreResult.RESTORED
    }

    fun remaining(session: Session): Long {
        val left = session.deadline - now()
        // More time left than we started with means the phone restarted and its clock began again.
        return if (left > session.duration) 0 else left.coerceAtLeast(0)
    }
}
