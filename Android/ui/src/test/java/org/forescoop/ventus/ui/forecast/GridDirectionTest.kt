package org.forescoop.ventus.ui.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridDirectionTest {
    @Test
    fun averagesAcrossNorth() {
        assertEquals(0.0, circularMidpoint(350.0, 10.0)!! % 360.0, 0.001)
        assertEquals(90.0, circularMidpoint(60.0, 120.0)!!, 0.001)
    }

    @Test
    fun keepsTheValueThatExists() {
        assertEquals(350.0, circularMidpoint(350.0, null)!!, 0.001)
        assertEquals(10.0, circularMidpoint(null, 10.0)!!, 0.001)
        assertNull(circularMidpoint(null, null))
    }
}
