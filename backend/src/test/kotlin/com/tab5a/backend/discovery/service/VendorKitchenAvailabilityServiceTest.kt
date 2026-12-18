package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.UpdateKitchenAvailabilityRequest
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.BUSY
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.CLOSED
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.OPEN
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.service.DailyBatchService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

class VendorKitchenAvailabilityServiceTest {

    private val now = Instant.parse("2026-12-13T10:00:00Z") // 12:00 Cairo
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var dailyBatchService: DailyBatchService
    private lateinit var service: VendorKitchenAvailabilityService
    private lateinit var kitchen: Kitchen

    @BeforeEach
    fun setUp() {
        kitchenRepository = mockk()
        dailyBatchService = mockk(relaxed = true)
        service = VendorKitchenAvailabilityService(kitchenRepository, dailyBatchService, Clock.fixed(now, ZoneOffset.UTC))
        kitchen = Kitchen(
            id = 1L,
            ownerUserId = 101L,
            name = "Teta Nadia's Kitchen",
            phoneNumber = "+201001112233",
            neighborhoodArea = "Smouha",
            primaryCategory = "SAVORY_HOME_FEASTS"
        )
        every { kitchenRepository.findByOwnerUserId(101L) } returns kitchen
        val saved = slot<Kitchen>()
        every { kitchenRepository.save(capture(saved)) } answers { saved.captured }
    }

    @Test
    fun `get returns the vendor's choice and what customers see`() {
        kitchen.opensAt = LocalTime.of(18, 0)
        kitchen.closesAt = LocalTime.of(23, 0)

        val response = service.getAvailability(101L)

        assertEquals(OPEN, response.chosenStatus)
        assertEquals(CLOSED, response.effectiveStatus)
        assertEquals(ClosedReason.OUTSIDE_HOURS, response.closedReason)
        assertEquals(LocalTime.of(18, 0), response.opensAt)
        assertEquals(LocalTime.of(23, 0), response.closesAt)
    }

    @Test
    fun `busy for 30 minutes sets busyUntil`() {
        val response = service.updateAvailability(101L, UpdateKitchenAvailabilityRequest(BUSY, busyMinutes = 30))

        assertEquals(BUSY, response.chosenStatus)
        assertEquals(BUSY, response.effectiveStatus)
        assertEquals(now.plusSeconds(30 * 60), response.busyUntil)
        assertEquals(now.plusSeconds(30 * 60), kitchen.busyUntil)
        verify { kitchenRepository.save(kitchen) }
    }

    @Test
    fun `open and closed clear busyUntil`() {
        kitchen.availabilityStatus = BUSY
        kitchen.busyUntil = now.plusSeconds(600)

        val closed = service.updateAvailability(101L, UpdateKitchenAvailabilityRequest(CLOSED))
        assertEquals(CLOSED, closed.effectiveStatus)
        assertEquals(ClosedReason.CLOSED_BY_VENDOR, closed.closedReason)
        assertNull(kitchen.busyUntil)

        val open = service.updateAvailability(101L, UpdateKitchenAvailabilityRequest(OPEN, busyMinutes = 60))
        assertEquals(OPEN, open.effectiveStatus)
        assertNull(kitchen.busyUntil)
    }

    @Test
    fun `busy without allowed minutes is a 400`() {
        listOf(null, 0, 45, 120).forEach { minutes ->
            val error = assertThrows<ResponseStatusException> {
                service.updateAvailability(101L, UpdateKitchenAvailabilityRequest(BUSY, busyMinutes = minutes))
            }
            assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
        }
        assertEquals(OPEN, kitchen.availabilityStatus)
    }

    @Test
    fun `missing status is a 400`() {
        val error = assertThrows<ResponseStatusException> {
            service.updateAvailability(101L, UpdateKitchenAvailabilityRequest(status = null))
        }

        assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
    }

    @Test
    fun `vendor without a kitchen gets 404`() {
        every { kitchenRepository.findByOwnerUserId(202L) } returns null

        val error = assertThrows<ResponseStatusException> { service.getAvailability(202L) }

        assertEquals(HttpStatus.NOT_FOUND, error.statusCode)
    }
}
