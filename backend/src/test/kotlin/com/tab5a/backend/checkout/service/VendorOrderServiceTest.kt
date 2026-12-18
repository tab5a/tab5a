package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// ORD-02 (TAB-313): the vendor's live queue
class VendorOrderServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var userRepository: UserRepository
    private lateinit var service: VendorOrderService

    private val kitchen = Kitchen(
        id = 1L, ownerUserId = 20L, name = "Mama's Kitchen", phoneNumber = "+201001112233",
        neighborhoodArea = "Sidi Gaber", primaryCategory = "SAVORY_HOME_FEASTS",
        latitude = BigDecimal("31.2001"), longitude = BigDecimal("29.9187")
    )

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        kitchenRepository = mockk()
        menuItemRepository = mockk()
        userRepository = mockk()
        every { kitchenRepository.findByOwnerUserId(20L) } returns kitchen
        every { menuItemRepository.findAllById(any()) } returns listOf(
            MenuItem(id = 10L, vendorId = 20L, name = "Mahshi Tray", price = BigDecimal("190.00"),
                allergens = mutableSetOf(AllergenTag.entries.last(), AllergenTag.entries.first()))
        )
        every { userRepository.findAllById(any()) } returns listOf(
            User(id = 1L, firebaseUid = "c1", email = "c@tab5a.com", name = "Mona Adel", role = Role.CUSTOMER)
        )
        service = VendorOrderService(
            orderRepository, kitchenRepository, menuItemRepository, userRepository,
            DeliveryQuoteCalculator(), Clock.fixed(now, ZoneOffset.UTC)
        )
    }

    private fun order(
        id: Long,
        status: OrderStatus,
        acceptDeadline: Instant? = null,
        promisedAt: Instant? = null,
        paymentStatus: PaymentStatus = PaymentStatus.PENDING
    ) = Order(
        id = id, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = if (paymentStatus == PaymentStatus.PAID) "card" else "cod",
        phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45,
        deliveryLat = 31.2156, deliveryLng = 29.9553, notes = "No onions please",
        acceptDeadline = acceptDeadline, promisedAt = promisedAt, paymentStatus = paymentStatus
    ).also {
        it.items.add(
            OrderItem(order = it, menuItemId = 10L, menuItemName = "Mahshi Tray", optionsText = "Large",
                quantity = 2, unitPrice = BigDecimal("190.00"), totalPrice = BigDecimal("380.00"))
        )
    }

    @Test
    fun `new orders come first by accept deadline, then the rest by when they're due`() {
        every { orderRepository.findVendorQueue(20L, now, VendorOrderService.IN_PROGRESS) } returns listOf(
            order(1L, OrderStatus.PREPARING, promisedAt = now.plusSeconds(1800)),
            order(2L, OrderStatus.PLACED, acceptDeadline = now.plusSeconds(240)),
            order(3L, OrderStatus.READY, promisedAt = now.plusSeconds(600)),
            order(4L, OrderStatus.PLACED, acceptDeadline = now.plusSeconds(60))
        )

        val queue = service.getActiveOrders(20L)

        assertEquals(listOf(4L, 2L, 3L, 1L), queue.map { it.id })
    }

    @Test
    fun `a card has the items, options, allergens, note, distance and customer`() {
        every { orderRepository.findVendorQueue(20L, now, VendorOrderService.IN_PROGRESS) } returns
            listOf(order(1L, OrderStatus.PLACED, acceptDeadline = now.plusSeconds(240)))

        val card = service.getActiveOrders(20L).single()

        assertEquals("Mahshi Tray", card.items.single().name)
        assertEquals(2, card.items.single().quantity)
        assertEquals("Large", card.items.single().optionsText)
        assertEquals(2, card.items.single().allergens.size)
        assertEquals("No onions please", card.notes)
        assertEquals("Mona Adel", card.customerName)
        assertEquals("+201065894432", card.customerPhone)
        assertEquals(DeliveryQuoteCalculator().quote(kitchen, 31.2156, 29.9553).distanceKm, card.distanceKm)
    }

    @Test
    fun `cash orders show the amount to collect, paid orders don't`() {
        every { orderRepository.findVendorQueue(20L, now, VendorOrderService.IN_PROGRESS) } returns listOf(
            order(1L, OrderStatus.PREPARING),
            order(2L, OrderStatus.PREPARING, paymentStatus = PaymentStatus.PAID)
        )

        val (cash, paid) = service.getActiveOrders(20L).sortedBy { it.id }

        assertEquals(BigDecimal("405.00"), cash.collectAmount)
        assertNull(paid.collectAmount)
    }

    @Test
    fun `an empty queue doesn't look anything else up`() {
        every { orderRepository.findVendorQueue(20L, now, VendorOrderService.IN_PROGRESS) } returns emptyList()

        assertEquals(emptyList<Any>(), service.getActiveOrders(20L))
    }

    @Test
    fun `one order is returned for its own kitchen and 404 for anyone else's`() {
        every { orderRepository.findByIdAndVendorId(1L, 20L) } returns order(1L, OrderStatus.DELIVERED)
        every { orderRepository.findByIdAndVendorId(1L, 21L) } returns null

        assertNotNull(service.getOrder(20L, 1L))
        val ex = assertThrows<ResponseStatusException> { service.getOrder(21L, 1L) }
        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }
}
