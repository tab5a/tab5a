package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.DeliveryQuoteDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KitchenFormattersTest {

    private fun quote(
        locationProvided: Boolean = true,
        outOfRange: Boolean = false,
        distanceKm: Double? = 1.8,
        fee: Double? = 25.0,
        etaMin: Int? = 36,
        etaMax: Int? = 46
    ) = DeliveryQuoteDto(
        locationProvided = locationProvided,
        outOfRange = outOfRange,
        distanceKm = distanceKm,
        fee = fee,
        baseFee = 15.0,
        etaMinMinutes = etaMin,
        etaMaxMinutes = etaMax
    )

    @Test
    fun `compactCount shortens thousands and millions`() {
        assertEquals("950", KitchenFormatters.compactCount(950))
        assertEquals("1k", KitchenFormatters.compactCount(1_000))
        assertEquals("2.4k", KitchenFormatters.compactCount(2_400))
        assertEquals("2.4k", KitchenFormatters.compactCount(2_499))
        assertEquals("12k", KitchenFormatters.compactCount(12_345))
        assertEquals("1.5M", KitchenFormatters.compactCount(1_500_000))
    }

    @Test
    fun `money drops piasters only when whole`() {
        assertEquals("25 EGP", KitchenFormatters.money(25.0))
        assertEquals("27.50 EGP", KitchenFormatters.money(27.5))
    }

    @Test
    fun `area chip adds the distance when known`() {
        assertEquals("Sidi Gaber · 1.8 km", KitchenFormatters.areaChip("Sidi Gaber", quote()))
        assertEquals("Sidi Gaber", KitchenFormatters.areaChip("Sidi Gaber", quote(distanceKm = null)))
    }

    @Test
    fun `delivery chip shows fee and ETA`() {
        assertEquals("25 EGP · 36–46 min", KitchenFormatters.deliveryChip(quote()))
    }

    @Test
    fun `delivery chip falls back to the base fee without a location`() {
        val noLocation = quote(locationProvided = false, distanceKm = null, fee = null, etaMin = null, etaMax = null)
        assertEquals("Delivery from 15 EGP", KitchenFormatters.deliveryChip(noLocation))
    }

    @Test
    fun `delivery chip says outside delivery area when out of range`() {
        val outOfRange = quote(outOfRange = true, distanceKm = 14.5, fee = null, etaMin = null, etaMax = null)
        assertEquals("Outside delivery area", KitchenFormatters.deliveryChip(outOfRange))
    }

    @Test
    fun `allergens read as a sentence`() {
        assertEquals("Contains gluten, dairy", KitchenFormatters.allergens(listOf("GLUTEN", "DAIRY")))
        assertNull(KitchenFormatters.allergens(emptyList()))
    }
}
