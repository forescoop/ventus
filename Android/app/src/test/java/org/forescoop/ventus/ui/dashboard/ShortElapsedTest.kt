package org.forescoop.ventus.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortElapsedTest {
    @Test
    fun usesOneLetterUnits() {
        assertEquals("30s", shortElapsed(30))
        assertEquals("2m", shortElapsed(125))
        assertEquals("2h", shortElapsed(7_300))
        assertEquals("2d", shortElapsed(200_000))
    }
}
