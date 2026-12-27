package app.devblink

import app.devblink.DevSetting.DEVELOPER_OPTIONS
import app.devblink.DevSetting.USB_DEBUGGING
import app.devblink.DevSetting.WIRELESS_DEBUGGING
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsToChangeTest {
    private val both = Together(usb = true, wireless = true)

    @Test fun `only developer options by default`() {
        assertEquals(listOf(DEVELOPER_OPTIONS), settingsToChange(true, Together()))
        assertEquals(listOf(DEVELOPER_OPTIONS), settingsToChange(false, Together()))
    }

    @Test fun `turns on the chosen debugging after developer options`() {
        assertEquals(listOf(DEVELOPER_OPTIONS, USB_DEBUGGING), settingsToChange(true, Together(usb = true)))
        assertEquals(listOf(DEVELOPER_OPTIONS, USB_DEBUGGING, WIRELESS_DEBUGGING), settingsToChange(true, both))
    }

    @Test fun `leaves debugging alone when turning off, so the session survives`() =
        assertEquals(listOf(DEVELOPER_OPTIONS), settingsToChange(false, both))

    @Test fun `turns debugging off first when asked to`() =
        assertEquals(
            listOf(WIRELESS_DEBUGGING, USB_DEBUGGING, DEVELOPER_OPTIONS),
            settingsToChange(false, both.copy(turnOffToo = true)),
        )

    @Test fun `turning off too does nothing without a choice`() =
        assertEquals(listOf(DEVELOPER_OPTIONS), settingsToChange(false, Together(turnOffToo = true)))
}
