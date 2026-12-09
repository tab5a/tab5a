package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class DeliveryQuoteCalculatorTest {

    private val calculator = DeliveryQuoteCalculator()

    private fun kitchen(
        latitude: BigDecimal? = BigDecimal("31.000000"),
        longitude: BigDecimal? = BigDecimal("30.000000")
    ) = Kitchen(
        id = 1L,
        ownerUserId = 101L,
        name = "Teta Nadia's Kitchen",
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        latitude = latitude,
        longitude = longitude,
        baseDeliveryFee = BigDecimal("15.00"),
        deliveryFeePerKm = BigDecimal("5.00"),
        prepTimeMinutes = 30,
        maxDeliveryKm = BigDecimal("10.00"),
        primaryCategory = "SAVORY_HOME_FEASTS"
    )

    @Test
    fun `quotes distance, fee and ETA when both locations are known`() {
        // 0.01 degrees of latitude is about 1.112 km; x1.3 road factor = 1.4 km
        val quote = calculator.quote(kitchen(), customerLat = 31.01, customerLng = 30.0)

        assertTrue(quote.locationProvided)
        assertFalse(quote.outOfRange)
        assertEquals(BigDecimal("1.4"), quote.distanceKm)
        // 15 + 5 x 1.4 = 22
        assertEquals(BigDecimal("22.00"), quote.fee)
        assertEquals(BigDecimal("15.00"), quote.baseFee)
        // 30 prep + ceil(1.4 x 3) = 35, window of 10
        assertEquals(35, quote.etaMinMinutes)
        assertEquals(45, quote.etaMaxMinutes)
    }

    @Test
    fun `rounds the fee up to a whole pound`() {
        // 0.012 degrees = 1.334 km x1.3 = 1.7 km -> 15 + 8.5 = 23.5 -> 24
        val quote = calculator.quote(kitchen(), customerLat = 31.012, customerLng = 30.0)

        assertEquals(BigDecimal("1.7"), quote.distanceKm)
        assertEquals(BigDecimal("24.00"), quote.fee)
    }

    @Test
    fun `marks the quote out of range beyond the maximum delivery distance`() {
        // 0.1 degrees = 11.1 km x1.3 = 14.5 km > 10 km
        val quote = calculator.quote(kitchen(), customerLat = 31.1, customerLng = 30.0)

        assertTrue(quote.locationProvided)
        assertTrue(quote.outOfRange)
        assertEquals(BigDecimal("14.5"), quote.distanceKm)
        assertNull(quote.fee)
        assertNull(quote.etaMinMinutes)
        assertNull(quote.etaMaxMinutes)
    }

    @Test
    fun `returns only the base fee without a customer location`() {
        val quote = calculator.quote(kitchen(), customerLat = null, customerLng = null)

        assertFalse(quote.locationProvided)
        assertFalse(quote.outOfRange)
        assertNull(quote.distanceKm)
        assertNull(quote.fee)
        assertEquals(BigDecimal("15.00"), quote.baseFee)
        assertNull(quote.etaMinMinutes)
    }

    @Test
    fun `treats a half-given customer location as not provided`() {
        val quote = calculator.quote(kitchen(), customerLat = 31.01, customerLng = null)

        assertFalse(quote.locationProvided)
        assertNull(quote.distanceKm)
    }

    @Test
    fun `returns only the base fee when the kitchen has no coordinates`() {
        val quote = calculator.quote(
            kitchen(latitude = null, longitude = null),
            customerLat = 31.01,
            customerLng = 30.0
        )

        assertTrue(quote.locationProvided)
        assertFalse(quote.outOfRange)
        assertNull(quote.distanceKm)
        assertNull(quote.fee)
        assertEquals(BigDecimal("15.00"), quote.baseFee)
    }
}
