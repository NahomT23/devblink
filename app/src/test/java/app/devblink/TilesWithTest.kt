package app.devblink

import org.junit.Assert.assertEquals
import org.junit.Test

class TilesWithTest {
    private val spec = "custom(app.devblink/.BlinkTileService)"

    @Test fun `goes right after airplane mode`() =
        assertEquals("wifi,airplane,$spec,bt", tilesWith(spec, "wifi,airplane,bt"))

    @Test fun `goes last without airplane mode`() =
        assertEquals("wifi,custom(a/.B),$spec", tilesWith(spec, "wifi,custom(a/.B)"))

    @Test fun `is not added twice`() =
        assertEquals("$spec,wifi,airplane", tilesWith(spec, "$spec,wifi,airplane"))

    @Test fun `keeps the standard tiles when the list was never changed`() {
        assertEquals("default,$spec", tilesWith(spec, null))
        assertEquals("default,$spec", tilesWith(spec, ""))
    }
}
