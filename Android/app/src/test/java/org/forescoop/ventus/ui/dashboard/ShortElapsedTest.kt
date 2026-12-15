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

    @Test
    fun relativeTimeIsLowercasedInsideTheSentence() {
        assertEquals("vor 2 Minuten", inlineRelativeTime("Vor 2 Minuten", 120_000))
        assertEquals("hace 5 minutos", inlineRelativeTime("Hace 5 minutos", 300_000))
        assertEquals("Dec 1", inlineRelativeTime("Dec 1", 10L * 24 * 3_600_000))
    }
}
