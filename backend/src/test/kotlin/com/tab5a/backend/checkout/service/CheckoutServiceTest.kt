package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.CancellationReason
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
        checkoutService = CheckoutService(
            cartRepository,
            orderRepository,
            OrderStatusService(orderRepository, orderStatusHistoryRepository),
            kitchenRepository,
            menuItemRepository,
            dailyBatchService,
            userRepository,
            savedPaymentMethodRepository,
            paymentTransactionRepository,
            paymobIntentionService,
            paymentGateway,
            optionRepository
        )
    }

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
        every { orderRepository.findFirstByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns order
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
        every { orderRepository.findFirstByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING) } returns order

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

        val result = checkoutService.processSimulatedPayment(1L, 55L, "FAIL")

        assertEquals("PENDING", result.status)
        assertNull(result.gatewayReference)
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
    }

    @Test
    fun `cancelOrder cancels a PLACED order, records who and why, and frees its daily portions`() {
        val order = sampleOrder(OrderStatus.PLACED)
        every { orderRepository.findByIdAndUserIdForUpdate(55L, 1L) } returns order

        checkoutService.cancelOrder(1L, 55L, CancellationReason.CUSTOMER_REQUEST)

        assertEquals(OrderStatus.CANCELLED, order.status)
        assertEquals(OrderActor.CUSTOMER, order.cancelledBy)
        assertEquals("CUSTOMER_REQUEST", order.reasonCode)
        verify(exactly = 1) {
            orderStatusHistoryRepository.save(match {
                it.fromStatus == OrderStatus.PLACED && it.toStatus == OrderStatus.CANCELLED
            })
        }
        verify(exactly = 1) { dailyBatchService.reconcileCancelledOrder(order, any()) }
    }

    @Test
    fun `cancelOrder refuses once the kitchen is preparing`() {
        every { orderRepository.findByIdAndUserIdForUpdate(55L, 1L) } returns sampleOrder(OrderStatus.PREPARING)

        val ex = assertThrows(ResponseStatusException::class.java) { checkoutService.cancelOrder(1L, 55L) }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(exactly = 0) { orderStatusHistoryRepository.save(any()) }
    }
}
