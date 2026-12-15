package org.forescoop.ventus.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactPlaceNameTest {
    @Test
    fun dropsStreetAndPostalCode() {
        assertEquals("Posadas, Misiones", compactPlaceName("Mariano Moreno 1234, N3300 Posadas, Misiones"))
        assertEquals("Cupertino, CA", compactPlaceName("1 Infinite Loop, Cupertino, CA 95014"))
        assertEquals("CABA", compactPlaceName("Av. Corrientes 1500, C1042AAP CABA"))
    }

    @Test
    fun keepsNamesWithoutAddress() {
        assertEquals("Lago 9 de Julio", compactPlaceName("Lago 9 de Julio"))
        assertEquals("Bariloche, Río Negro", compactPlaceName("Bariloche, Río Negro"))
        assertEquals("1234, 5678", compactPlaceName("1234, 5678"))
    }
}
