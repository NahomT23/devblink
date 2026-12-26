package app.devblink

import app.devblink.DevSetting.DEVELOPER_OPTIONS
import app.devblink.DevSetting.USB_DEBUGGING
import app.devblink.DevSetting.WIRELESS_DEBUGGING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BlinkControllerTest {
    private val log = mutableListOf<String>()
    private var time = 1_000L

    private inner class FakeSettings(vararg on: DevSetting) : DevSettings {
        val on = on.toMutableSet()
        val refuses = mutableSetOf<DevSetting>()
        override fun isOn(setting: DevSetting) = setting in on
        override fun set(setting: DevSetting, on: Boolean): Boolean {
            if (setting in refuses) return false
            log += "$setting=$on"
            if (on) this.on += setting else this.on -= setting
            return true
        }
    }

    private inner class FakeStore(val works: Boolean = true) : SessionStore {
        var saved: Session? = null
        override fun save(session: Session): Boolean {
            log += "save"
            if (works) saved = session
            return works
        }
        override fun load() = saved
        override fun clear() { saved = null }
    }

    private val store = FakeStore()
    private fun controller(settings: DevSettings, store: SessionStore = this.store) =
        BlinkController(settings, store) { time }

    @Test fun `light mode leaves debugging on`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING, WIRELESS_DEBUGGING)
        assertEquals(HideResult.HIDDEN, controller(settings).hide(Mode.LIGHT, 100))
        assertEquals(setOf(USB_DEBUGGING, WIRELESS_DEBUGGING), settings.on)
    }

    @Test fun `full mode restores only what was on`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING)
        val controller = controller(settings)
        controller.hide(Mode.FULL, 100)
        assertEquals(emptySet<DevSetting>(), settings.on)
        assertEquals(RestoreResult.RESTORED, controller.restore())
        assertEquals(setOf(DEVELOPER_OPTIONS, USB_DEBUGGING), settings.on)
        assertNull(store.saved)
    }

    @Test fun `saves before changing anything and restores the flag first`() {
        val controller = controller(FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING, WIRELESS_DEBUGGING))
        controller.hide(Mode.FULL, 100)
        controller.restore()
        assertEquals(
            listOf(
                "save",
                "WIRELESS_DEBUGGING=false", "USB_DEBUGGING=false", "DEVELOPER_OPTIONS=false",
                "DEVELOPER_OPTIONS=true", "USB_DEBUGGING=true", "WIRELESS_DEBUGGING=true",
            ),
            log,
        )
    }

    @Test fun `hiding twice keeps the first record`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING)
        val controller = controller(settings)
        controller.hide(Mode.FULL, 100)
        assertEquals(HideResult.ALREADY_HIDDEN, controller.hide(Mode.FULL, 100))
        controller.restore()
        assertEquals(setOf(DEVELOPER_OPTIONS, USB_DEBUGGING), settings.on)
    }

    @Test fun `nothing on means nothing to do`() {
        val controller = controller(FakeSettings())
        assertEquals(HideResult.NOTHING_TO_HIDE, controller.hide(Mode.FULL, 100))
        assertEquals(RestoreResult.NOTHING_TO_RESTORE, controller.restore())
        assertEquals(emptyList<String>(), log)
    }

    @Test fun `a refused change is rolled back`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING)
        settings.refuses += DEVELOPER_OPTIONS
        assertEquals(HideResult.FAILED, controller(settings).hide(Mode.FULL, 100))
        assertEquals(setOf(DEVELOPER_OPTIONS, USB_DEBUGGING), settings.on)
    }

    @Test fun `a failed save changes nothing`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS)
        assertEquals(HideResult.FAILED, controller(settings, FakeStore(works = false)).hide(Mode.LIGHT, 100))
        assertEquals(setOf(DEVELOPER_OPTIONS), settings.on)
    }

    @Test fun `a failed restore can be retried after the app restarts`() {
        val settings = FakeSettings(DEVELOPER_OPTIONS, USB_DEBUGGING)
        controller(settings).hide(Mode.FULL, 100)
        settings.refuses += USB_DEBUGGING
        assertEquals(RestoreResult.FAILED, controller(settings).restore())
        assertNotNull(store.saved)
        settings.refuses.clear()
        assertEquals(RestoreResult.RESTORED, controller(settings).restore())
        assertEquals(setOf(DEVELOPER_OPTIONS, USB_DEBUGGING), settings.on)
    }

    @Test fun `remaining counts down, stops at zero and treats a reboot as expired`() {
        val controller = controller(FakeSettings(DEVELOPER_OPTIONS))
        controller.hide(Mode.LIGHT, 100)
        val session = controller.session!!
        time = 1_040
        assertEquals(60, controller.remaining(session))
        time = 2_000
        assertEquals(0, controller.remaining(session))
        time = 5
        assertEquals(0, controller.remaining(session))
    }
}
