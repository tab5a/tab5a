package com.tab5a.mobile.core.location

import org.junit.Assert.assertEquals
import org.junit.Test

class EgyptLocationsTest {

    @Test
    fun `governorates contains all 27 Egyptian governorates`() {
        assertEquals(27, EgyptLocations.GOVERNORATES.size)
        assertEquals(27, EgyptLocations.GOVERNORATES.toSet().size)
    }

    @Test
    fun `format and parse round-trip cleanly`() {
        assertEquals("Maadi, Cairo", EgyptLocations.format("  Maadi ", "Cairo"))
        assertEquals("Cairo", EgyptLocations.format("", "Cairo"))
        assertEquals("Maadi", EgyptLocations.format("Maadi", ""))
        assertEquals("", EgyptLocations.format(" ", " "))

        assertEquals("Maadi" to "Cairo", EgyptLocations.parse("Maadi, Cairo"))
        assertEquals("Dokki" to "Giza", EgyptLocations.parse("Dokki, giza"))
        assertEquals("" to "Aswan", EgyptLocations.parse("Aswan"))
        assertEquals("Custom Street" to "", EgyptLocations.parse("Custom Street"))
        assertEquals("" to "", EgyptLocations.parse(null))
    }
}
