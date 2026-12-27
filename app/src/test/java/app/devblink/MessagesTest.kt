package app.devblink

import app.devblink.DevSetting.DEVELOPER_OPTIONS
import app.devblink.DevSetting.USB_DEBUGGING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagesTest {
    @Test fun `says which debugging is still on`() {
        assertEquals("Off, USB debugging still on", statusText(on = false, usb = true, wireless = false))
        assertEquals("Off, wireless debugging still on", statusText(on = false, usb = false, wireless = true))
        assertEquals("Off, debugging still on", statusText(on = false, usb = true, wireless = true))
    }

    @Test fun `keeps the status short otherwise`() {
        assertEquals("Off", statusText(on = false, usb = false, wireless = false))
        assertEquals("On", statusText(on = true, usb = true, wireless = true))
    }

    @Test fun `has no problem when nothing failed`() = assertNull(problemText(emptyList(), blockedByAdmin = true))

    @Test fun `names what failed and who can fix it`() {
        val failed = listOf(DEVELOPER_OPTIONS, USB_DEBUGGING)
        assertTrue(problemText(failed, false)!!.startsWith("Android refused to change developer options and USB debugging."))
        assertTrue(problemText(failed, true)!!.contains("administrator"))
    }
}
