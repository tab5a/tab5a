package com.tab5a.backend.checkout.service

import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.dto.CheckoutOrderResponse
import com.tab5a.backend.checkout.dto.DeliveryDetailsRequest
import com.tab5a.backend.checkout.dto.DeliveryDetailsResponse
import com.tab5a.backend.checkout.dto.PaymentMethodOptionDto
import com.tab5a.backend.checkout.dto.PaymentMethodsResponse
import com.tab5a.backend.checkout.dto.ProcessSimulatedPaymentResponse
import com.tab5a.backend.checkout.dto.SelectPaymentMethodRequest
import com.tab5a.backend.checkout.dto.SelectPaymentMethodResponse
import com.tab5a.backend.checkout.gateway.PaymentGateway
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant

@Service
class CheckoutService(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val paymentGateway: PaymentGateway
) {

    @Transactional
    fun submitDeliveryDetails(userId: Long, request: DeliveryDetailsRequest): DeliveryDetailsResponse {
        val cart = cartRepository.findByUserId(userId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        if (cart.items.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        }

        val kitchen = kitchenRepository.findByOwnerUserId(cart.vendorId)
        val deliveryFee = kitchen?.baseDeliveryFee ?: DEFAULT_DELIVERY_FEE
        val etaMinutes = kitchen?.let { it.prepTimeMinutes + 15 } ?: DEFAULT_ETA_MINUTES
        val acceptedMethods = kitchen?.acceptedPaymentMethods?.takeIf { it.isNotEmpty() }
            ?: setOf(PaymentMethod.CASH_ON_DELIVERY)
        val defaultMethodId = pickDefaultMethodId(acceptedMethods)

        val menuItemsById = menuItemRepository.findAllById(cart.items.map { it.menuItemId })
            .associateBy { it.id }

        val subtotal = cart.items.fold(BigDecimal.ZERO) { acc, item ->
            acc.add(item.unitPrice.multiply(BigDecimal(item.quantity)))
        }
        val total = subtotal.add(deliveryFee)

        val now = Instant.now()
        val order = Order(
            userId = userId,
            vendorId = cart.vendorId,
            status = OrderStatus.PENDING,
            subtotal = subtotal,
            deliveryFee = deliveryFee,
            total = total,
            paymentMethodId = defaultMethodId,
            phone = request.phone.trim(),
            address = request.address.trim(),
            buildingFloor = request.buildingFloor?.trim()?.takeIf { it.isNotEmpty() },
            notes = request.notes?.trim()?.takeIf { it.isNotEmpty() },
            estimatedDeliveryMinutes = etaMinutes,
            createdAt = now,
            updatedAt = now
        )

        cart.items.forEach { cartItem ->
            val menuItem = menuItemsById[cartItem.menuItemId]
            val lineTotal = cartItem.unitPrice.multiply(BigDecimal(cartItem.quantity))
            order.items.add(
                OrderItem(
                    order = order,
                    menuItemId = cartItem.menuItemId,
                    menuItemName = menuItem?.name ?: "Menu Item #${cartItem.menuItemId}",
                    optionIds = cartItem.optionIds.toMutableSet(),
                    quantity = cartItem.quantity,
                    unitPrice = cartItem.unitPrice,
                    totalPrice = lineTotal,
                    createdAt = now
                )
            )
        }

        val saved = orderRepository.save(order)
        return DeliveryDetailsResponse(
            orderId = saved.id,
            deliveryFee = saved.deliveryFee,
            estimatedDeliveryMinutes = saved.estimatedDeliveryMinutes,
            subtotal = saved.subtotal,
            total = saved.total
        )
    }

    @Transactional(readOnly = true)
    fun getPaymentMethods(userId: Long): PaymentMethodsResponse {
        val vendorId = cartRepository.findByUserId(userId)?.vendorId
            ?: orderRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, OrderStatus.PENDING)?.vendorId

        val accepted = vendorId
            ?.let { kitchenRepository.findByOwnerUserId(it)?.acceptedPaymentMethods }
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(PaymentMethod.CASH_ON_DELIVERY)

        val options = accepted
            .sortedBy { methodSortOrder(it) }
            .map { toOptionDto(it) }

        return PaymentMethodsResponse(
            methods = options,
            defaultMethodId = pickDefaultMethodId(accepted)
        )
    }

    @Transactional
    fun selectPaymentMethod(userId: Long, request: SelectPaymentMethodRequest): SelectPaymentMethodResponse {
        val order = orderRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, OrderStatus.PENDING)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No pending order found for checkout")

        val requestedEnum = parseMethodId(request.paymentMethodId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported payment method: ${request.paymentMethodId}")

        val accepted = kitchenRepository.findByOwnerUserId(order.vendorId)
            ?.acceptedPaymentMethods
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(PaymentMethod.CASH_ON_DELIVERY)

        if (!accepted.contains(requestedEnum)) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "This kitchen does not accept ${toOptionDto(requestedEnum).label}"
            )
        }

        val normalizedId = toClientId(requestedEnum)
        order.paymentMethodId = normalizedId
        order.updatedAt = Instant.now()

        if (requestedEnum == PaymentMethod.CASH_ON_DELIVERY) {
            order.status = OrderStatus.CONFIRMED
            order.redirectUrl = null
            orderRepository.save(order)
            cartRepository.deleteByUserId(userId)
            return SelectPaymentMethodResponse(
                paymentMethodId = normalizedId,
                redirectUrl = null,
                orderId = order.id
            )
        }

        val redirectPath = "/api/orders/${order.id}/payment"
        order.redirectUrl = redirectPath
        orderRepository.save(order)
        return SelectPaymentMethodResponse(
            paymentMethodId = normalizedId,
            redirectUrl = redirectPath,
            orderId = order.id
        )
    }

    @Transactional
    fun processSimulatedPayment(
        userId: Long,
        orderId: Long,
        outcome: String
    ): ProcessSimulatedPaymentResponse {
        val order = orderRepository.findByIdAndUserId(orderId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")

        if (order.status != OrderStatus.PENDING) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Order $orderId is already ${order.status}"
            )
        }

        return when (outcome.trim().uppercase()) {
            "SUCCESS" -> {
                val result = paymentGateway.charge(order.id, order.total)
                if (!result.success) {
                    throw ResponseStatusException(HttpStatus.BAD_GATEWAY, result.message)
                }
                order.status = OrderStatus.PAID
                order.updatedAt = Instant.now()
                orderRepository.save(order)
                cartRepository.deleteByUserId(userId)
                ProcessSimulatedPaymentResponse(
                    orderId = order.id,
                    status = order.status.name,
                    gatewayReference = result.gatewayReference,
                    message = result.message
                )
            }
            "FAIL" -> {
                ProcessSimulatedPaymentResponse(
                    orderId = order.id,
                    status = order.status.name,
                    gatewayReference = null,
                    message = "Payment failed. Your cart is preserved so you can retry."
                )
            }
            else -> throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Outcome must be SUCCESS or FAIL"
            )
        }
    }

    @Transactional(readOnly = true)
    fun getOrder(userId: Long, orderId: Long): CheckoutOrderResponse {
        val order = orderRepository.findByIdAndUserId(orderId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")

        return CheckoutOrderResponse(
            id = order.id,
            status = order.status.name,
            subtotal = order.subtotal,
            deliveryFee = order.deliveryFee,
            total = order.total,
            paymentMethodId = order.paymentMethodId,
            deliveryDetails = DeliveryDetailsRequest(
                phone = order.phone,
                address = order.address,
                buildingFloor = order.buildingFloor,
                notes = order.notes
            ),
            createdAt = order.createdAt.toString()
        )
    }

    private fun pickDefaultMethodId(accepted: Set<PaymentMethod>): String {
        return if (accepted.contains(PaymentMethod.CASH_ON_DELIVERY)) {
            "cod"
        } else {
            toClientId(accepted.minBy { methodSortOrder(it) })
        }
    }

    private fun methodSortOrder(method: PaymentMethod): Int = when (method) {
        PaymentMethod.CASH_ON_DELIVERY -> 0
        PaymentMethod.INSTAPAY -> 1
        PaymentMethod.VODAFONE_CASH -> 2
    }

    private fun toClientId(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH_ON_DELIVERY -> "cod"
        PaymentMethod.INSTAPAY -> "instapay"
        PaymentMethod.VODAFONE_CASH -> "vf"
    }

    private fun parseMethodId(raw: String): PaymentMethod? = when (raw.trim().lowercase()) {
        "cod", "cash_on_delivery" -> PaymentMethod.CASH_ON_DELIVERY
        "instapay" -> PaymentMethod.INSTAPAY
        "vf", "vodafone_cash" -> PaymentMethod.VODAFONE_CASH
        else -> null
    }

    private fun toOptionDto(method: PaymentMethod): PaymentMethodOptionDto = when (method) {
        PaymentMethod.CASH_ON_DELIVERY -> PaymentMethodOptionDto(
            id = "cod",
            label = "Cash on Delivery",
            description = "Pay upon hot arrival",
            icon = "cash",
            isDigital = false
        )
        PaymentMethod.INSTAPAY -> PaymentMethodOptionDto(
            id = "instapay",
            label = "InstaPay",
            description = "Instant bank transfer via InstaPay",
            icon = "instapay",
            isDigital = true
        )
        PaymentMethod.VODAFONE_CASH -> PaymentMethodOptionDto(
            id = "vf",
            label = "Vodafone Cash",
            description = "Direct mobile wallet transfer",
            icon = "vf",
            isDigital = true
        )
    }

    companion object {
        val DEFAULT_DELIVERY_FEE: BigDecimal = BigDecimal("25.00")
        const val DEFAULT_ETA_MINUTES = 40
    }
}
