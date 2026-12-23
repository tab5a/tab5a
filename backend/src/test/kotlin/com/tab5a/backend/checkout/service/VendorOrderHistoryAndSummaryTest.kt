package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.data.domain.PageImpl
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class VendorOrderHistoryAndSummaryTest {

    private val now = Instant.parse("2026-12-18T12:00:00Z")
    private lateinit var orderRepo: OrderRepository
    private lateinit var kitchenRepo: KitchenRepository
    private lateinit var menuRepo: MenuItemRepository
    private lateinit var userRepo: UserRepository
    private lateinit var service: VendorOrderService

    @BeforeEach
    fun setUp() {
        orderRepo = mockk()
        kitchenRepo = mockk()
        menuRepo = mockk()
        userRepo = mockk()
        service = VendorOrderService(
            orderRepo, kitchenRepo, menuRepo, userRepo,
            DeliveryQuoteCalculator(), Clock.fixed(now, ZoneOffset.UTC)
        )
    }

    @Test
    fun `getOrderSummary computes prep speed and omits rating when count is zero`() {
        val kitchen = Kitchen(
            id = 1L, ownerUserId = 10L, name = "K", phoneNumber = "01001234567",
            neighborhoodArea = "Sidi Gaber", primaryCategory = "Trays",
            rating = BigDecimal.ZERO, ratingCount = 0
        )
        every { orderRepo.findVendorQueue(10L, now, VendorOrderService.IN_PROGRESS) } returns listOf(
            Order(id = 1L, userId = 2L, vendorId = 10L, status = OrderStatus.PLACED,
                subtotal = BigDecimal("100"), deliveryFee = BigDecimal("15"), total = BigDecimal("115"),
                paymentMethodId = "cod", phone = "010", address = "Alex", estimatedDeliveryMinutes = 30),
            Order(id = 2L, userId = 2L, vendorId = 10L, status = OrderStatus.PREPARING,
                subtotal = BigDecimal("100"), deliveryFee = BigDecimal("15"), total = BigDecimal("115"),
                paymentMethodId = "cod", phone = "010", address = "Alex", estimatedDeliveryMinutes = 30)
        )
        every { orderRepo.countPlacedByVendorAndStatusIn(10L, VendorOrderService.PAST_STATUSES) } returns 5L
        every { orderRepo.countPlacedByVendorAndStatusIn(10L, setOf(OrderStatus.DELIVERED)) } returns 4L
        every { kitchenRepo.findByOwnerUserId(10L) } returns kitchen
        every { orderRepo.countOnTimeDeliveriesSince(10L, any()) } returns listOf(arrayOf<Any?>(4L, 3L))
        every { orderRepo.findAcceptTimestampsSince(10L, any()) } returns listOf(
            arrayOf<Any?>(now.minusSeconds(120), now.minusSeconds(60)),
            arrayOf<Any?>(now.minusSeconds(200), now.minusSeconds(80))
        )

        val summary = service.getOrderSummary(10L)
        assertEquals(2L, summary.activeCount)
        assertEquals(1L, summary.needsConfirmationCount)
        assertEquals(1L, summary.preparingCount)
        assertEquals(5L, summary.pastCount)
        assertEquals(4L, summary.completedCount)
        assertNull(summary.averageRating)
        assertEquals(75, summary.prepSpeedPercent)
        assertEquals(90L, summary.avgAcceptSeconds)
        assertEquals("Sidi Gaber", summary.kitchenArea)
    }

    @Test
    fun `getPastOrders strips #TB- prefix and rejects invalid filter`() {
        every { userRepo.findIdsByNameContainingIgnoreCase("TB-42") } returns emptyList()
        every {
            orderRepo.findVendorPastOrders(
                vendorId = 10L,
                statuses = VendorOrderService.CANCELLED_STATUSES,
                fromInstant = null,
                hasSearch = true,
                searchId = 42L,
                searchPattern = "%tb-42%",
                hasMatchingUsers = false,
                matchingUserIds = listOf(-1L),
                pageable = any()
            )
        } returns PageImpl(emptyList())
        every { orderRepo.countPlacedByVendorAndStatusIn(10L, setOf(OrderStatus.DELIVERED)) } returns 0L
        every { kitchenRepo.findByOwnerUserId(10L) } returns null

        val page = service.getPastOrders(10L, 0, 20, "TB-42", "CANCELLED")
        assertEquals(0, page.orders.size)
        verify(exactly = 1) {
            orderRepo.findVendorPastOrders(10L, VendorOrderService.CANCELLED_STATUSES, null, true, 42L, "%tb-42%", false, listOf(-1L), any())
        }

        val ex = assertThrows<ResponseStatusException> {
            service.getPastOrders(10L, 0, 20, null, "INVALID")
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }
}
