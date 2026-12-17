package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class NavBarTest {
    private fun preview(x: Int, last: Int? = null, y: Int = 35, rtl: Boolean = false) =
        navPreview(x.toFloat(), y.toFloat(), 400, 70, rtl, last, 20f, 5f, 4)

    @Test fun endsClampAndMarkerFollowsTheFinger() {
        assertEquals(NavPreview(0, 0f), preview(-40))
        assertEquals(NavPreview(1, 1.25f), preview(175))
        assertEquals(NavPreview(3, 3f), preview(445))
        assertEquals(NavPreview(3, 3f), preview(50, rtl = true))
        assertEquals(NavPreview(0, 0f), preview(350, rtl = true))
    }

    @Test fun reversalRequiresCrossingTheBuffer() {
        assertEquals(1, preview(203, 1)?.index)
        assertEquals(2, preview(206, 1)?.index)
        assertEquals(2, preview(197, 2)?.index)
        assertEquals(1, preview(194, 2)?.index)
        assertEquals(3, preview(360, 0)?.index)
    }

    @Test fun allowSmallDriftAndCancelOutsideTheBar() {
        assertEquals(1, preview(160, y = -15)?.index)
        assertNull(preview(160, y = -21))
        assertNull(preview(160, y = 91))
        assertNull(navPreview(0f, 0f, 0, 70, false, null, 20f, 5f, 4))
    }
}
