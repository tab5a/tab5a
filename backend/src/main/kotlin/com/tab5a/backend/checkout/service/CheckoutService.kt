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
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.model.PaymentTransaction
import com.tab5a.backend.checkout.model.PaymentTransactionStatus
import com.tab5a.backend.checkout.repository.CustomerSavedPaymentMethodRepository
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.PaymentTransactionRepository
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.MenuOffers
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
import java.time.Instant
import java.util.Locale

@Service
class CheckoutService(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val orderStatusService: OrderStatusService,
    private val orderPlacementService: OrderPlacementService,
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val dailyBatchService: DailyBatchService,
    private val userRepository: UserRepository,
    private val savedPaymentMethodRepository: CustomerSavedPaymentMethodRepository,
    private val paymentTransactionRepository: PaymentTransactionRepository,
    private val paymobIntentionService: PaymobIntentionService,
    private val paymentGateway: PaymentGateway,
    private val optionRepository: MenuItemOptionRepository,
    private val orderChecks: OrderChecks
) {

    @Transactional
    fun submitDeliveryDetails(userId: Long, request: DeliveryDetailsRequest): DeliveryDetailsResponse {
        val cart = cartRepository.findByUserId(userId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        if (cart.items.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty")
        }
        if (cart.vendorId == userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You can't order from your own kitchen")
        }

        // A new checkout replaces any unfinished one (the customer went back from payment, or an online payment
        // was never finished), so there is only ever one PENDING order and its reserved portions are given back.
        // If a payment for a replaced order lands later, OrderPlacementService refunds it.
        cancelUnfinishedCheckouts(userId)

        // TAB-305: kitchen open, every dish still orderable, address in range
        val kitchen = orderChecks.checkKitchenOpen(kitchenRepository.findByOwnerUserId(cart.vendorId))
        val itemIds = cart.items.map { it.menuItemId }.distinct().sorted()
        val lockedMenuItems = menuItemRepository.findAllByIdsForUpdate(itemIds)
        val menuItemsById = lockedMenuItems.associateBy { it.id }
        orderChecks.checkItemsAvailable(itemIds, lockedMenuItems)
        val quote = orderChecks.checkInRange(kitchen, request.fulfillmentType, request.deliveryLat, request.deliveryLng)

        // same fee the kitchen page quoted; the base fee when there is no location to measure from
        val deliveryFee = quote.fee ?: kitchen.baseDeliveryFee
        val etaMinutes = kitchen.prepTimeMinutes + 15
        val acceptedMethods = kitchen.acceptedPaymentMethods.takeIf { it.isNotEmpty() }
            ?: setOf(PaymentMethod.CASH_ON_DELIVERY)
        val defaultMethodId = pickDefaultMethodId(acceptedMethods)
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
            val optionsExtra = cartItem.optionIds
                .mapNotNull { optionsById[it]?.extraPrice }
                .fold(BigDecimal.ZERO, BigDecimal::add)
            val baseUnitPrice = cartItem.unitPrice.subtract(optionsExtra)
            val isOfferLine = menuItem != null &&
                MenuOffers.activeOffer(menuItem, now) != null &&
                baseUnitPrice < menuItem.price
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
                    unitCost = menuItem?.costPrice,
                    isOffer = isOfferLine,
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
        val order = orderRepository.findByUserIdAndStatusForUpdate(userId, OrderStatus.PENDING).firstOrNull()
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No pending order found for checkout")
        if (order.vendorId == userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You can't order from your own kitchen")
        }

        val requestedEnum = parseMethodId(request.paymentMethodId)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported payment method: ${request.paymentMethodId}")

        // TAB-305: things may have changed since delivery details; check again before any charge or redirect
        checkStillPlaceable(order)

        val normalizedId = toClientId(requestedEnum)
        order.paymentMethodId = normalizedId
        order.updatedAt = Instant.now()

        if (requestedEnum == PaymentMethod.CASH_ON_DELIVERY) {
            // cash: the order is placed now and paid at the door (payment_status stays PENDING)
            order.redirectUrl = null
            orderPlacementService.place(order, PaymentStatus.PENDING, OrderActor.CUSTOMER, userId)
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
        if (order.vendorId == userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You can't order from your own kitchen")
        }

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
                orderPlacementService.place(order, PaymentStatus.PAID, OrderActor.CUSTOMER, userId)
                ProcessSimulatedPaymentResponse(
                    orderId = order.id,
                    status = order.status.name,
                    gatewayReference = result.gatewayReference,
                    message = result.message
                )
            }
            "FAIL" -> {
                orderPlacementService.recordFailedPayment(order)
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

    private fun cancelUnfinishedCheckouts(userId: Long) {
        val now = Instant.now()
        orderRepository.findByUserIdAndStatusForUpdate(userId, OrderStatus.PENDING).forEach { unfinished ->
            orderStatusService.move(unfinished, OrderStatus.CANCELLED, OrderActor.SYSTEM, reasonCode = CHECKOUT_REPLACED, at = now)
            dailyBatchService.reconcileCancelledOrder(unfinished, now)
        }
    }

    private fun checkStillPlaceable(order: Order) {
        val kitchen = orderChecks.checkKitchenOpen(kitchenRepository.findByOwnerUserId(order.vendorId))
        val itemIds = order.items.map { it.menuItemId }.distinct()
        orderChecks.checkItemsAvailable(
            itemIds,
            menuItemRepository.findAllById(itemIds),
            namesById = order.items.associate { it.menuItemId to it.menuItemName }
        )
        orderChecks.checkInRange(kitchen, order.fulfillmentType, order.deliveryLat, order.deliveryLng)
    }

    /** The chosen options as one line of text, in menu order ("Large, Extra cheese"); null when none. */
    private fun optionsTextOf(optionIds: Collection<Long>, optionsById: Map<Long, MenuItemOption>): String? =
        optionIds.mapNotNull { optionsById[it] }
            .sortedWith(compareBy({ it.groupId }, { it.sortOrder }, { it.id }))
            .joinToString(", ") { it.name }
            .takeIf { it.isNotEmpty() }
            ?.take(OPTIONS_TEXT_MAX_LENGTH)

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
        private const val OPTIONS_TEXT_MAX_LENGTH = 500
        /** An unfinished checkout cancelled because the customer started a new one. */
        const val CHECKOUT_REPLACED = "CHECKOUT_REPLACED"
    }
}
