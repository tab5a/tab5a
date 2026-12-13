package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Optional

class KitchenDetailsServiceTest {

    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var service: KitchenDetailsService

    @BeforeEach
    fun setUp() {
        kitchenRepository = mockk()
        menuItemRepository = mockk()
        service = KitchenDetailsService(kitchenRepository, menuItemRepository, DeliveryQuoteCalculator())
    }

    private fun kitchen() = Kitchen(
        id = 7L,
        ownerUserId = 107L,
        name = "Teta Nadia's Kitchen",
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        latitude = BigDecimal("31.000000"),
        longitude = BigDecimal("30.000000"),
        primaryCategory = "SAVORY_HOME_FEASTS",
        bio = "Mahshi and molokhia",
        rating = BigDecimal("4.80"),
        ratingCount = 120,
        followerCount = 340
    )

    @Test
    fun `returns profile, stats and delivery quote`() {
        every { kitchenRepository.findByIdAndIsActiveTrue(7L) } returns Optional.of(kitchen())
        every { menuItemRepository.countByVendorIdAndDeletedAtIsNull(107L) } returns 12L

        val details = service.getKitchenDetails(7L, customerLat = 31.01, customerLng = 30.0)

        assertEquals(7L, details.id)
        assertEquals("Teta Nadia's Kitchen", details.name)
        assertEquals("+201001112233", details.phoneNumber)
        assertEquals(4.8, details.rating)
        assertEquals(120, details.ratingCount)
        assertEquals(340, details.followerCount)
        assertEquals(12L, details.dishCount)
        assertEquals(BigDecimal("1.4"), details.delivery.distanceKm)
        assertEquals(BigDecimal("22.00"), details.delivery.fee)
        // dish count is looked up by the kitchen owner, which is the menu items' vendor
        verify { menuItemRepository.countByVendorIdAndDeletedAtIsNull(107L) }
    }

    @Test
    fun `works without a customer location`() {
        every { kitchenRepository.findByIdAndIsActiveTrue(7L) } returns Optional.of(kitchen())
        every { menuItemRepository.countByVendorIdAndDeletedAtIsNull(107L) } returns 0L

        val details = service.getKitchenDetails(7L, customerLat = null, customerLng = null)

        assertFalse(details.delivery.locationProvided)
        assertEquals(BigDecimal("15.00"), details.delivery.baseFee)
    }

    @Test
    fun `throws 404 for a missing or inactive kitchen`() {
        every { kitchenRepository.findByIdAndIsActiveTrue(99L) } returns Optional.empty()

        val error = assertThrows<ResponseStatusException> {
            service.getKitchenDetails(99L, customerLat = null, customerLng = null)
        }

        assertEquals(HttpStatus.NOT_FOUND, error.statusCode)
    }

    @Test
    fun `throws 400 for an invalid latitude`() {
        val error = assertThrows<ResponseStatusException> {
            service.getKitchenDetails(7L, customerLat = 120.0, customerLng = 30.0)
        }

        assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
    }

    @Test
    fun `includes the kitchen's availability right now`() {
        val noonCairo = Instant.parse("2026-12-13T10:00:00Z")
        val busyUntil = noonCairo.plusSeconds(1800)
        val busyKitchen = kitchen().apply {
            availabilityStatus = KitchenAvailabilityStatus.BUSY
            this.busyUntil = busyUntil
        }
        every { kitchenRepository.findByIdAndIsActiveTrue(7L) } returns Optional.of(busyKitchen)
        every { menuItemRepository.countByVendorIdAndDeletedAtIsNull(107L) } returns 12L
        val clockedService = KitchenDetailsService(
            kitchenRepository,
            menuItemRepository,
            DeliveryQuoteCalculator(),
            Clock.fixed(noonCairo, ZoneOffset.UTC)
        )

        val details = clockedService.getKitchenDetails(7L, customerLat = null, customerLng = null)

        assertEquals(KitchenAvailabilityStatus.BUSY, details.availability.status)
        assertEquals(busyUntil, details.availability.busyUntil)
    }
}
