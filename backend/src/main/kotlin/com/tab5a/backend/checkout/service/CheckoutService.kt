package com.tab5a.backend.checkout.service

import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.dto.CheckoutOrderResponse
import com.tab5a.backend.checkout.dto.DeliveryDetailsRequest
import com.tab5a.backend.checkout.dto.DeliveryDetailsResponse
import com.tab5a.backend.checkout.dto.PaymentMethodOptionDto
import com.tab5a.backend.checkout.dto.PaymentMethodsResponse
import com.tab5a.backend.checkout.dto.ProcessSimulatedPaymentResponse
import com.tab5a.backend.checkout.dto.SavedAddressResponse
import com.tab5a.backend.checkout.dto.SavedPaymentMethodDto
import com.tab5a.backend.checkout.dto.SelectPaymentMethodRequest
import com.tab5a.backend.checkout.dto.SelectPaymentMethodResponse
import com.tab5a.backend.checkout.gateway.PaymentGateway
import com.tab5a.backend.checkout.gateway.PaymobIntentionService
import com.tab5a.backend.checkout.model.CustomerSavedPaymentMethod
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.model.PaymentTransaction
import com.tab5a.backend.checkout.model.PaymentTransactionStatus
import com.tab5a.backend.checkout.repository.CustomerSavedPaymentMethodRepository
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.checkout.repository.PaymentTransactionRepository
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.DailyBatchService
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Service
class CheckoutService(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val orderStatusHistoryRepository: OrderStatusHistoryRepository,
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val dailyBatchService: DailyBatchService,
    private val userRepository: UserRepository,
    private val savedPaymentMethodRepository: CustomerSavedPaymentMethodRepository,
    private val paymentTransactionRepository: PaymentTransactionRepository,
    private val paymobIntentionService: PaymobIntentionService,
    private val paymentGateway: PaymentGateway,
    private val optionRepository: MenuItemOptionRepository
) {

    @Transactional
    fun submitDeliveryDetails(userId: Long, request: DeliveryDetailsRequest): DeliveryDetailsResponse {
        val cart = cartRepository.findByUserId(userId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        if (cart.items.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        }

        val kitchen = kitchenRepository.findByOwnerUserId(cart.vendorId)
        val deliveryFee = calculateDeliveryFee(kitchen, request.deliveryLat, request.deliveryLng)
        val etaMinutes = kitchen?.let { it.prepTimeMinutes + 15 } ?: DEFAULT_ETA_MINUTES
        val acceptedMethods = kitchen?.acceptedPaymentMethods?.takeIf { it.isNotEmpty() }
            ?: setOf(PaymentMethod.CASH_ON_DELIVERY)
        val defaultMethodId = pickDefaultMethodId(acceptedMethods)

        val itemIds = cart.items.map { it.menuItemId }.distinct().sorted()
        val lockedMenuItems = menuItemRepository.findAllByIdsForUpdate(itemIds)
        val menuItemsById = lockedMenuItems.associateBy { it.id }
        if (menuItemsById.size != itemIds.size || lockedMenuItems.any { it.deletedAt != null }) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "A dish in your cart is no longer available")
        }
        val portionsByMenuItemId = cart.items.groupBy { it.menuItemId }
            .mapValues { (_, lines) -> lines.sumOf { it.quantity } }
        val now = Instant.now()
        dailyBatchService.reserveForCheckout(lockedMenuItems, portionsByMenuItemId, now)

        val optionsById = optionRepository.findAllById(cart.items.flatMap { it.optionIds }.toSet())
            .associateBy { it.id }

        val subtotal = cart.items.fold(BigDecimal.ZERO) { acc, item ->
            acc.add(item.unitPrice.multiply(BigDecimal(item.quantity)))
        }
        val total = subtotal.add(deliveryFee)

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
            deliveryLat = request.deliveryLat,
            deliveryLng = request.deliveryLng,
            fulfillmentType = request.fulfillmentType,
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
                    optionsText = optionsTextOf(cartItem.optionIds, optionsById),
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
        // Customer pays the Tab5a platform; all platform payment methods are available for every cart.
        val allMethods = PaymentMethod.entries.toSet()
        val options = allMethods
            .sortedBy { methodSortOrder(it) }
            .map { toOptionDto(it) }

        return PaymentMethodsResponse(
            methods = options,
            defaultMethodId = pickDefaultMethodId(allMethods),
            savedMethods = emptyList()
        )
    }

    @Transactional
    fun selectPaymentMethod(userId: Long, request: SelectPaymentMethodRequest): SelectPaymentMethodResponse {
        val order = orderRepository.findFirstByUserIdAndStatusForUpdate(userId, OrderStatus.PENDING)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No pending order found for checkout")

        val requestedEnum = parseMethodId(request.paymentMethodId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported payment method: ${request.paymentMethodId}")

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
                clientSecret = null,
                orderId = order.id
            )
        }

        if (requestedEnum == PaymentMethod.CARD || requestedEnum == PaymentMethod.VODAFONE_CASH) {
            val customer = userRepository.findById(userId)
                .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found") }
            val intention = paymobIntentionService.createIntention(
                orderId = order.id,
                amountEgp = order.total,
                method = requestedEnum,
                customer = customer,
                phone = request.walletPhone?.takeIf { it.isNotBlank() } ?: order.phone
            )
            paymentTransactionRepository.save(
                PaymentTransaction(
                    orderId = order.id,
                    provider = if (intention.isSimulated) "PAYMOB_SIM" else "PAYMOB",
                    intentionId = intention.intentionId,
                    amount = order.total,
                    status = PaymentTransactionStatus.PENDING
                )
            )
            order.redirectUrl = intention.checkoutUrl
            orderRepository.save(order)
            return SelectPaymentMethodResponse(
                paymentMethodId = normalizedId,
                redirectUrl = intention.checkoutUrl,
                clientSecret = intention.clientSecret,
                orderId = order.id
            )
        }

        val redirectPath = "/api/orders/${order.id}/payment"
        order.redirectUrl = redirectPath
        orderRepository.save(order)
        return SelectPaymentMethodResponse(
            paymentMethodId = normalizedId,
            redirectUrl = redirectPath,
            clientSecret = null,
            orderId = order.id
        )
    }

    @Transactional
    fun processSimulatedPayment(
        userId: Long,
        orderId: Long,
        outcome: String
    ): ProcessSimulatedPaymentResponse {
        val order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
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

    @Transactional
    fun cancelOrder(
        userId: Long,
        orderId: Long,
        reason: CancellationReason = CancellationReason.CUSTOMER_REQUEST
    ) {
        val order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        if (order.status == OrderStatus.CANCELLED) return
        if (order.status !in setOf(OrderStatus.PENDING, OrderStatus.PLACED, OrderStatus.CONFIRMED)) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Order $orderId cannot be cancelled while it is ${order.status}"
            )
        }

        val previousStatus = order.status
        val now = Instant.now()
        order.status = OrderStatus.CANCELLED
        order.cancellationReason = reason
        order.reasonCode = reason.name
        order.cancelledBy = OrderActor.CUSTOMER
        order.updatedAt = now
        orderRepository.saveAndFlush(order)
        orderStatusHistoryRepository.save(
            OrderStatusHistory(
                orderId = order.id,
                fromStatus = previousStatus,
                toStatus = OrderStatus.CANCELLED,
                changedByType = OrderActor.CUSTOMER,
                changedByUserId = userId,
                reasonCode = reason.name,
                changedAt = now
            )
        )
        dailyBatchService.reconcileCancelledOrder(order, now)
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
                notes = order.notes,
                fulfillmentType = order.fulfillmentType
            ),
            createdAt = order.createdAt.toString()
        )
    }

    @Transactional(readOnly = true)
    fun getSavedAddresses(userId: Long): List<SavedAddressResponse> {
        val plusCodePrefix = Regex("^[A-Z0-9]{2,8}\\+[A-Z0-9]{2,4},?\\s*", RegexOption.IGNORE_CASE)
        val seenCoordKeys = mutableSetOf<String>()
        val seenAddressKeys = mutableSetOf<String>()
        val results = mutableListOf<SavedAddressResponse>()

        for (order in orderRepository.findByUserIdOrderByCreatedAtDesc(userId)) {
            val cleaned = order.address.trim().replace(plusCodePrefix, "").trim()
            if (cleaned.isEmpty()) continue

            val addrKey = cleaned.lowercase()
            val coordKey = if (order.deliveryLat != null && order.deliveryLng != null) {
                String.format(Locale.US, "%.4f,%.4f", order.deliveryLat, order.deliveryLng)
            } else {
                null
            }

            if (coordKey != null && !seenCoordKeys.add(coordKey)) continue
            if (!seenAddressKeys.add(addrKey)) continue

            results.add(
                SavedAddressResponse(
                    address = cleaned,
                    latitude = order.deliveryLat,
                    longitude = order.deliveryLng
                )
            )
            if (results.size >= 5) break
        }
        return results
    }

    private fun calculateDeliveryFee(
        kitchen: com.tab5a.backend.discovery.model.Kitchen?,
        deliveryLat: Double?,
        deliveryLng: Double?
    ): BigDecimal {
        if (kitchen == null) return DEFAULT_DELIVERY_FEE
        val kLat = kitchen.latitude?.toDouble()
        val kLng = kitchen.longitude?.toDouble()
        if (kLat == null || kLng == null || deliveryLat == null || deliveryLng == null) {
            return kitchen.baseDeliveryFee
        }
        val distanceKm = haversineKm(kLat, kLng, deliveryLat, deliveryLng)
        val extra = kitchen.deliveryFeePerKm.multiply(BigDecimal.valueOf(distanceKm))
        val calculated = kitchen.baseDeliveryFee.add(extra).setScale(2, RoundingMode.HALF_UP)
        return calculated.min(MAX_DELIVERY_FEE)
    }

    /** The chosen options as one line of text, in menu order ("Large, Extra cheese"); null when none. */
    private fun optionsTextOf(optionIds: Collection<Long>, optionsById: Map<Long, MenuItemOption>): String? =
        optionIds.mapNotNull { optionsById[it] }
            .sortedWith(compareBy({ it.groupId }, { it.sortOrder }, { it.id }))
            .joinToString(", ") { it.name }
            .takeIf { it.isNotEmpty() }
            ?.take(OPTIONS_TEXT_MAX_LENGTH)

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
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
        PaymentMethod.CARD -> 1
        PaymentMethod.VODAFONE_CASH -> 2
        PaymentMethod.INSTAPAY -> 3
    }

    private fun toClientId(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH_ON_DELIVERY -> "cod"
        PaymentMethod.CARD -> "card"
        PaymentMethod.INSTAPAY -> "instapay"
        PaymentMethod.VODAFONE_CASH -> "vf"
    }

    private fun parseMethodId(raw: String): PaymentMethod? = when (raw.trim().lowercase()) {
        "cod", "cash_on_delivery" -> PaymentMethod.CASH_ON_DELIVERY
        "card" -> PaymentMethod.CARD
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
        PaymentMethod.CARD -> PaymentMethodOptionDto(
            id = "card",
            label = "Debit / Credit Card",
            description = "Visa or Mastercard via Paymob",
            icon = "card",
            isDigital = true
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
        val MAX_DELIVERY_FEE: BigDecimal = BigDecimal("70.00")
        const val DEFAULT_ETA_MINUTES = 40
        private const val OPTIONS_TEXT_MAX_LENGTH = 500
    }
}
