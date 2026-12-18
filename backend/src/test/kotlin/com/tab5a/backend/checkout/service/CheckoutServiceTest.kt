package com.tab5a.backend.checkout.service

import com.tab5a.backend.config.OrderProperties
import java.time.ZoneOffset
import java.time.Instant
import java.time.Clock
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.FulfillmentType
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.dto.DeliveryDetailsRequest
import com.tab5a.backend.checkout.dto.SelectPaymentMethodRequest
import com.tab5a.backend.checkout.gateway.PaymentGateway
import com.tab5a.backend.checkout.gateway.PaymentGatewayResult
import com.tab5a.backend.checkout.gateway.PaymobIntentionService
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.CustomerSavedPaymentMethodRepository
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.checkout.repository.PaymentTransactionRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.DailyBatchService
import io.mockk.slot
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal

class CheckoutServiceTest {

    private lateinit var cartRepository: CartRepository
    private lateinit var orderRepository: OrderRepository
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var userRepository: UserRepository
    private lateinit var savedPaymentMethodRepository: CustomerSavedPaymentMethodRepository
    private lateinit var paymentTransactionRepository: PaymentTransactionRepository
    private lateinit var paymobIntentionService: PaymobIntentionService
    private lateinit var paymentGateway: PaymentGateway
    private lateinit var optionRepository: MenuItemOptionRepository
    private lateinit var orderStatusHistoryRepository: OrderStatusHistoryRepository
    private lateinit var dailyBatchService: DailyBatchService
    private lateinit var checkoutService: CheckoutService

    @BeforeEach
    fun setUp() {
        cartRepository = mockk()
        orderRepository = mockk()
        kitchenRepository = mockk()
        menuItemRepository = mockk()
        userRepository = mockk()
        savedPaymentMethodRepository = mockk()
        paymentTransactionRepository = mockk()
        paymobIntentionService = mockk()
        paymentGateway = mockk()
        optionRepository = mockk()
        orderStatusHistoryRepository = mockk()
        dailyBatchService = mockk(relaxed = true)
        every { optionRepository.findAllById(any()) } returns emptyList()
        every { orderStatusHistoryRepository.save(any()) } answers { firstArg() }
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        // no unfinished checkout unless a test says otherwise
        every { orderRepository.findByUserIdAndStatusForUpdate(any(), OrderStatus.PENDING) } returns emptyList()
        checkoutService = CheckoutService(
            cartRepository,
            orderRepository,
            OrderStatusService(orderRepository, orderStatusHistoryRepository),
            OrderPlacementService(
                orderRepository, OrderStatusService(orderRepository, orderStatusHistoryRepository), cartRepository,
                OrderProperties(), OrderRefunds(com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway()), Clock.fixed(now, ZoneOffset.UTC)
            ),
            kitchenRepository,
            menuItemRepository,
            dailyBatchService,
            userRepository,
            savedPaymentMethodRepository,
            paymentTransactionRepository,
            paymobIntentionService,
            paymentGateway,
            optionRepository,
            OrderChecks(DeliveryQuoteCalculator(), Clock.fixed(now, ZoneOffset.UTC))
        )
        // the kitchen is open and the order's dishes are still on the menu unless a test says otherwise
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen()
        every { menuItemRepository.findAllById(any()) } returns emptyList()
    }

    private val now: Instant = Instant.parse("2026-12-18T10:00:00Z")

    private fun sampleKitchen(
        methods: MutableSet<PaymentMethod> = mutableSetOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.INSTAPAY)
    ) = Kitchen(
        id = 1L,
        ownerUserId = 20L,
        name = "Mama's Kitchen",
        phoneNumber = "+201001112233",
        neighborhoodArea = "Sidi Gaber",
        primaryCategory = "SAVORY_HOME_FEASTS",
        baseDeliveryFee = BigDecimal("25.00"),
        prepTimeMinutes = 30,
        acceptedPaymentMethods = methods
    )

    private fun sampleOrder(status: OrderStatus = OrderStatus.PENDING) = Order(
        id = 55L,
        userId = 1L,
        vendorId = 20L,
        status = status,
        subtotal = BigDecimal("380.00"),
        deliveryFee = BigDecimal("25.00"),
        total = BigDecimal("405.00"),
        paymentMethodId = "cod",
        phone = "+201065894432",
        address = "Sidi Gaber, Alexandria",
        estimatedDeliveryMinutes = 45
    )

    @Test
    fun `submitDeliveryDetails creates PENDING order from cart and computes total`() {
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(
            CartItem(
                id = 100L,
                cart = cart,
                menuItemId = 10L,
                quantity = 2,
                unitPrice = BigDecimal("190.00")
            )
        )
        val menuItem = MenuItem(id = 10L, vendorId = 20L, name = "Mahshi Tray", price = BigDecimal("190.00"))

        every { cartRepository.findByUserId(1L) } returns cart
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen()
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns listOf(menuItem)
        every { orderRepository.save(any()) } answers {
            val o = firstArg<Order>()
            Order(
                id = 55L,
                userId = o.userId,
                vendorId = o.vendorId,
                status = o.status,
                subtotal = o.subtotal,
                deliveryFee = o.deliveryFee,
                total = o.total,
                paymentMethodId = o.paymentMethodId,
                phone = o.phone,
                address = o.address,
                estimatedDeliveryMinutes = o.estimatedDeliveryMinutes
            )
        }

        val response = checkoutService.submitDeliveryDetails(
            1L,
            DeliveryDetailsRequest(phone = "+201065894432", address = "Sidi Gaber, Alexandria")
        )

        assertEquals(55L, response.orderId)
        assertEquals(BigDecimal("380.00"), response.subtotal)
        assertEquals(BigDecimal("25.00"), response.deliveryFee)
        assertEquals(BigDecimal("405.00"), response.total)
        assertEquals(45, response.estimatedDeliveryMinutes)
    }

    @Test
    fun `a new checkout cancels the unfinished one and gives back its portions`() {
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(CartItem(id = 100L, cart = cart, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("190.00")))
        val unfinished = sampleOrder().apply { paymentMethodId = "instapay" }
        every { cartRepository.findByUserId(1L) } returns cart
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(unfinished)
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen()
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns
            listOf(MenuItem(id = 10L, vendorId = 20L, name = "Mahshi Tray", price = BigDecimal("190.00")))
        every { orderRepository.save(any()) } answers { firstArg() }

        checkoutService.submitDeliveryDetails(1L, details())

        assertEquals(OrderStatus.CANCELLED, unfinished.status)
        assertEquals(CheckoutService.CHECKOUT_REPLACED, unfinished.reasonCode)
        verify(exactly = 1) { dailyBatchService.reconcileCancelledOrder(unfinished, any()) }
        verify(exactly = 1) {
            orderStatusHistoryRepository.save(match {
                it.fromStatus == OrderStatus.PENDING && it.toStatus == OrderStatus.CANCELLED && it.changedByType == OrderActor.SYSTEM
            })
        }
    }

    @Test
    fun `payment uses the newest unfinished checkout when there are two`() {
        val newest = sampleOrder()
        val older = Order(
            id = 54L, userId = 1L, vendorId = 20L, status = OrderStatus.PENDING,
            subtotal = BigDecimal("100.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("125.00"),
            paymentMethodId = "instapay", phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45
        )
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(newest, older)
        every { orderRepository.save(any()) } answers { firstArg() }
        every { cartRepository.deleteByUserId(1L) } just runs

        val result = checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("cod"))

        assertEquals(newest.id, result.orderId)
        assertEquals(OrderStatus.PLACED, newest.status)
        assertEquals(OrderStatus.PENDING, older.status)
    }

    @Test
    fun `submitDeliveryDetails keeps the chosen options as text on each order line`() {
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(
            CartItem(id = 100L, cart = cart, menuItemId = 10L, optionIds = mutableSetOf(32L, 31L), quantity = 1, unitPrice = BigDecimal("230.00"))
        )
        cart.items.add(
            CartItem(id = 101L, cart = cart, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("190.00"))
        )
        val menuItem = MenuItem(id = 10L, vendorId = 20L, name = "Mahshi Tray", price = BigDecimal("190.00"))
        val large = MenuItemOption(id = 31L, groupId = 1L, name = "Large", extraPrice = BigDecimal("40.00"), sortOrder = 1)
        val spicy = MenuItemOption(id = 32L, groupId = 2L, name = "Extra spicy", sortOrder = 0)
        val saved = slot<Order>()

        every { cartRepository.findByUserId(1L) } returns cart
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen()
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns listOf(menuItem)
        every { optionRepository.findAllById(setOf(32L, 31L)) } returns listOf(spicy, large)
        every { orderRepository.save(capture(saved)) } answers { firstArg() }

        checkoutService.submitDeliveryDetails(
            1L,
            DeliveryDetailsRequest(phone = "+201065894432", address = "Sidi Gaber, Alexandria")
        )

        // option group order first, then the option's order inside its group
        assertEquals("Large, Extra spicy", saved.captured.items[0].optionsText)
        assertEquals(null, saved.captured.items[1].optionsText)
        assertEquals(OrderStatus.PENDING, saved.captured.status)
        assertEquals(PaymentStatus.PENDING, saved.captured.paymentStatus)
    }

    @Test
    fun `getPaymentMethods returns all platform payment methods regardless of kitchen settings`() {
        every { savedPaymentMethodRepository.findAllByUserIdOrderByIsVerifiedDescUpdatedAtDesc(1L) } returns emptyList()

        val response = checkoutService.getPaymentMethods(1L)

        assertEquals(listOf("cod", "card", "vf", "instapay"), response.methods.map { it.id })
        assertEquals("cod", response.defaultMethodId)
    }

    @Test
    fun `selectPaymentMethod with COD places the order unpaid, records history and clears cart`() {
        val order = sampleOrder()
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(order)
        every { orderRepository.save(any()) } answers { firstArg() }
        every { cartRepository.deleteByUserId(1L) } just runs

        val result = checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("cod"))

        assertEquals(OrderStatus.PLACED, order.status)
        // cash is paid at the door
        assertEquals(PaymentStatus.PENDING, order.paymentStatus)
        assertNull(result.redirectUrl)
        verify(exactly = 1) { cartRepository.deleteByUserId(1L) }
        verify(exactly = 1) {
            orderStatusHistoryRepository.save(match {
                it.fromStatus == OrderStatus.PENDING && it.toStatus == OrderStatus.PLACED &&
                    it.changedByType == OrderActor.CUSTOMER && it.changedByUserId == 1L
            })
        }
    }

    @Test
    fun `selectPaymentMethod rejects unsupported payment method id`() {
        val order = sampleOrder()
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(order)

        val ex = assertThrows(ResponseStatusException::class.java) {
            checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("bitcoin"))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `processSimulatedPayment SUCCESS charges gateway, places the order as paid, and clears cart`() {
        val order = sampleOrder()
        every { orderRepository.findByIdAndUserIdForUpdate(55L, 1L) } returns order
        every { paymentGateway.charge(55L, BigDecimal("405.00")) } returns
            PaymentGatewayResult(true, "SIM-PAY-55", "Paid")
        every { orderRepository.save(any()) } answers { firstArg() }
        every { cartRepository.deleteByUserId(1L) } just runs

        val result = checkoutService.processSimulatedPayment(1L, 55L, "SUCCESS")

        assertEquals("PLACED", result.status)
        assertEquals(PaymentStatus.PAID, order.paymentStatus)
        assertEquals("SIM-PAY-55", result.gatewayReference)
        verify(exactly = 1) { cartRepository.deleteByUserId(1L) }
    }

    @Test
    fun `processSimulatedPayment FAIL keeps order PENDING and preserves cart`() {
        val order = sampleOrder()
        every { orderRepository.findByIdAndUserIdForUpdate(55L, 1L) } returns order

        every { orderRepository.save(any()) } answers { firstArg() }

        val result = checkoutService.processSimulatedPayment(1L, 55L, "FAIL")

        assertEquals("PENDING", result.status)
        assertEquals(PaymentStatus.FAILED, order.paymentStatus)
        assertNull(result.gatewayReference)
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
        verify(exactly = 0) { orderStatusHistoryRepository.save(any()) }
    }

    // ---- TAB-305: checks before an order is placed ----

    private fun cartWithMahshi(): Cart {
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(CartItem(id = 100L, cart = cart, menuItemId = 10L, quantity = 2, unitPrice = BigDecimal("190.00")))
        return cart
    }

    private fun mahshi() = MenuItem(id = 10L, vendorId = 20L, name = "Mahshi Tray", price = BigDecimal("190.00"))

    private fun pendingOrderWithMahshi(): Order = sampleOrder().also { order ->
        order.items.add(
            OrderItem(
                order = order, menuItemId = 10L, menuItemName = "Mahshi Tray", quantity = 2,
                unitPrice = BigDecimal("190.00"), totalPrice = BigDecimal("380.00")
            )
        )
    }

    private fun details(lat: Double? = null, lng: Double? = null, type: FulfillmentType = FulfillmentType.DELIVERY) =
        DeliveryDetailsRequest(
            phone = "+201065894432", address = "Sidi Gaber, Alexandria",
            deliveryLat = lat, deliveryLng = lng, fulfillmentType = type
        )

    @Test
    fun `delivery details refuses a busy kitchen with the availability and saves nothing`() {
        every { cartRepository.findByUserId(1L) } returns cartWithMahshi()
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen().apply {
            availabilityStatus = KitchenAvailabilityStatus.BUSY
            busyUntil = now.plusSeconds(1800)
        }

        val ex = assertThrows(OrderApiException::class.java) { checkoutService.submitDeliveryDetails(1L, details()) }

        assertEquals(HttpStatus.CONFLICT, ex.status)
        assertEquals("KITCHEN_UNAVAILABLE", ex.code)
        assertEquals(KitchenAvailabilityStatus.BUSY, (ex.details["availability"] as KitchenAvailabilityResponse).status)
        verify(exactly = 0) { orderRepository.save(any()) }
        verify(exactly = 0) { dailyBatchService.reserveForCheckout(any(), any(), any()) }
    }

    @Test
    fun `delivery details names every dish that is sold out or gone`() {
        val cart = cartWithMahshi()
        cart.items.add(CartItem(id = 101L, cart = cart, menuItemId = 11L, quantity = 1, unitPrice = BigDecimal("60.00")))
        every { cartRepository.findByUserId(1L) } returns cart
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L, 11L)) } returns listOf(
            mahshi().apply { isSoldOut = true },
            MenuItem(id = 11L, vendorId = 20L, name = "Om Ali", price = BigDecimal("60.00"), isAvailable = false)
        )

        val ex = assertThrows(OrderApiException::class.java) { checkoutService.submitDeliveryDetails(1L, details()) }

        assertEquals("ITEM_UNAVAILABLE", ex.code)
        assertEquals(listOf("Mahshi Tray", "Om Ali"), ex.details["items"])
        verify(exactly = 0) { orderRepository.save(any()) }
    }

    @Test
    fun `delivery details refuses an address the kitchen doesn't deliver to`() {
        every { cartRepository.findByUserId(1L) } returns cartWithMahshi()
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen().apply {
            latitude = BigDecimal("31.2001"); longitude = BigDecimal("29.9187"); maxDeliveryKm = BigDecimal("5.00")
        }
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns listOf(mahshi())

        // Cairo is ~180 km from this Alexandria kitchen
        val ex = assertThrows(OrderApiException::class.java) {
            checkoutService.submitDeliveryDetails(1L, details(lat = 30.0444, lng = 31.2357))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.status)
        assertEquals("OUT_OF_RANGE", ex.code)
        verify(exactly = 0) { orderRepository.save(any()) }
    }

    @Test
    fun `delivery details charges the same fee the kitchen page quoted`() {
        val kitchen = sampleKitchen().apply {
            latitude = BigDecimal("31.2001"); longitude = BigDecimal("29.9187")
            deliveryFeePerKm = BigDecimal("5.00")
        }
        every { cartRepository.findByUserId(1L) } returns cartWithMahshi()
        every { kitchenRepository.findByOwnerUserId(20L) } returns kitchen
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns listOf(mahshi())
        val saved = slot<Order>()
        every { orderRepository.save(capture(saved)) } answers { firstArg() }

        checkoutService.submitDeliveryDetails(1L, details(lat = 31.2156, lng = 29.9553))

        val quoted = DeliveryQuoteCalculator().quote(kitchen, 31.2156, 29.9553).fee
        assertEquals(quoted, saved.captured.deliveryFee)
    }

    @Test
    fun `pickup isn't range checked`() {
        every { cartRepository.findByUserId(1L) } returns cartWithMahshi()
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen().apply {
            latitude = BigDecimal("31.2001"); longitude = BigDecimal("29.9187"); maxDeliveryKm = BigDecimal("5.00")
        }
        every { menuItemRepository.findAllByIdsForUpdate(listOf(10L)) } returns listOf(mahshi())
        every { orderRepository.save(any()) } answers { firstArg() }

        checkoutService.submitDeliveryDetails(1L, details(lat = 30.0444, lng = 31.2357, type = FulfillmentType.PICKUP))

        verify(exactly = 1) { orderRepository.save(any()) }
    }

    @Test
    fun `select payment refuses a kitchen that closed in the meantime and starts no payment`() {
        val order = pendingOrderWithMahshi()
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(order)
        every { kitchenRepository.findByOwnerUserId(20L) } returns sampleKitchen().apply {
            availabilityStatus = KitchenAvailabilityStatus.CLOSED
        }

        val ex = assertThrows(OrderApiException::class.java) {
            checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("card"))
        }

        assertEquals("KITCHEN_UNAVAILABLE", ex.code)
        assertEquals(OrderStatus.PENDING, order.status)
        verify(exactly = 0) { paymobIntentionService.createIntention(any(), any(), any(), any(), any()) }
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
    }

    @Test
    fun `select payment refuses a dish sold out since delivery details, even for cash`() {
        val order = pendingOrderWithMahshi()
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(order)
        every { menuItemRepository.findAllById(listOf(10L)) } returns listOf(mahshi().apply { isSoldOut = true })

        val ex = assertThrows(OrderApiException::class.java) {
            checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("cod"))
        }

        assertEquals("ITEM_UNAVAILABLE", ex.code)
        assertEquals(listOf("Mahshi Tray"), ex.details["items"])
        assertEquals(OrderStatus.PENDING, order.status)
        verify(exactly = 0) { orderStatusHistoryRepository.save(any()) }
    }

    @Test
    fun `select payment names a dish deleted since delivery details by its order line`() {
        val order = pendingOrderWithMahshi()
        every { orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns listOf(order)
        every { menuItemRepository.findAllById(listOf(10L)) } returns emptyList()

        val ex = assertThrows(OrderApiException::class.java) {
            checkoutService.selectPaymentMethod(1L, SelectPaymentMethodRequest("cod"))
        }

        assertEquals(listOf("Mahshi Tray"), ex.details["items"])
    }
}
