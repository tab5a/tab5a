package com.tab5a.backend.checkout.service

import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.cart.service.CartService
import com.tab5a.backend.checkout.dto.DeliveryDetailsRequest
import com.tab5a.backend.checkout.dto.SelectPaymentMethodRequest
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.util.Optional

class DualRoleOrderingTest {

    private val cartRepository: CartRepository = mockk(relaxed = true)
    private val orderRepository: OrderRepository = mockk(relaxed = true)
    private val menuItemRepository: MenuItemRepository = mockk(relaxed = true)

    private val cartService = CartService(
        cartRepository = cartRepository,
        cartItemRepository = mockk(relaxed = true),
        menuItemRepository = menuItemRepository,
        vendorApplicationRepository = mockk(relaxed = true),
        userRepository = mockk(relaxed = true),
        optionGroupRepository = mockk(relaxed = true),
        optionRepository = mockk(relaxed = true),
        dailyBatchService = mockk(relaxed = true),
        kitchenRepository = mockk(relaxed = true)
    )

    private val checkoutService = CheckoutService(
        cartRepository = cartRepository,
        orderRepository = orderRepository,
        orderStatusService = mockk(relaxed = true),
        orderPlacementService = mockk(relaxed = true),
        kitchenRepository = mockk(relaxed = true),
        menuItemRepository = menuItemRepository,
        dailyBatchService = mockk(relaxed = true),
        userRepository = mockk(relaxed = true),
        savedPaymentMethodRepository = mockk(relaxed = true),
        paymentTransactionRepository = mockk(relaxed = true),
        paymobIntentionService = mockk(relaxed = true),
        paymentGateway = mockk(relaxed = true),
        optionRepository = mockk(relaxed = true),
        orderChecks = mockk(relaxed = true)
    )

    @Test
    fun `CartService rejects vendor adding item from own kitchen with 403`() {
        val ownDish = MenuItem(
            id = 10L,
            vendorId = 5L,
            name = "Koshary",
            description = "Homemade",
            price = BigDecimal("80.00"),
            category = "Single Portions"
        )
        every { menuItemRepository.findByIdAndDeletedAtIsNull(10L) } returns Optional.of(ownDish)

        val ex = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(5L, AddCartItemRequest(menuItemId = 10L, quantity = 1))
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    @Test
    fun `CheckoutService rejects submitDeliveryDetails when cart belongs to vendor own kitchen`() {
        val selfCart = Cart(id = 1L, userId = 5L, vendorId = 5L).apply {
            items.add(CartItem(cart = this, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("80.00")))
        }
        every { cartRepository.findByUserId(5L) } returns selfCart

        val ex = assertThrows(ResponseStatusException::class.java) {
            checkoutService.submitDeliveryDetails(
                5L,
                DeliveryDetailsRequest(phone = "01012345678", address = "12 Nile St")
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    @Test
    fun `CheckoutService rejects selectPaymentMethod and simulated payment for self-order`() {
        val selfOrder = Order(
            id = 99L,
            userId = 5L,
            vendorId = 5L,
            status = OrderStatus.PENDING,
            subtotal = BigDecimal("80.00"),
            deliveryFee = BigDecimal("15.00"),
            total = BigDecimal("95.00"),
            paymentMethodId = "cod",
            phone = "01012345678",
            address = "12 Nile St",
            estimatedDeliveryMinutes = 40
        )
        every { orderRepository.findByUserIdAndStatusForUpdate(5L, OrderStatus.PENDING) } returns listOf(selfOrder)
        every { orderRepository.findByIdAndUserIdForUpdate(99L, 5L) } returns selfOrder

        val selectEx = assertThrows(ResponseStatusException::class.java) {
            checkoutService.selectPaymentMethod(5L, SelectPaymentMethodRequest(paymentMethodId = "cod"))
        }
        assertEquals(HttpStatus.FORBIDDEN, selectEx.statusCode)

        val payEx = assertThrows(ResponseStatusException::class.java) {
            checkoutService.processSimulatedPayment(5L, 99L, "SUCCESS")
        }
        assertEquals(HttpStatus.FORBIDDEN, payEx.statusCode)
    }
}
