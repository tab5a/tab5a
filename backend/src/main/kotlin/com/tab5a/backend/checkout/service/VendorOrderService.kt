package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.VendorOrderItemResponse
import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.dto.VendorOrderSummaryResponse
import com.tab5a.backend.checkout.dto.VendorPastOrdersPageResponse
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.discovery.service.KitchenAvailability
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** ORD-02 (TAB-313): what the signed-in vendor sees in their live order queue. */
@Service
class VendorOrderService(
    private val orderRepository: OrderRepository,
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val userRepository: UserRepository,
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** New orders first (soonest accept deadline first), then the rest by when they're due. */
    @Transactional(readOnly = true)
    fun getActiveOrders(vendorUserId: Long): List<VendorOrderResponse> {
        val orders = orderRepository.findVendorQueue(vendorUserId, clock.instant(), IN_PROGRESS)
            .sortedWith(
                compareBy<Order>(
                    { if (it.status == OrderStatus.PLACED) 0 else 1 },
                    { (if (it.status == OrderStatus.PLACED) it.acceptDeadline else it.promisedAt) ?: Instant.MAX },
                    { it.id }
                )
            )
        return toResponses(vendorUserId, orders)
    }

    /** Summary counts & live prep metrics for the vendor's My Kitchen / My Orders shell. */
    @Transactional(readOnly = true)
    fun getOrderSummary(vendorUserId: Long): VendorOrderSummaryResponse {
        val now = clock.instant()
        val active = orderRepository.findVendorQueue(vendorUserId, now, IN_PROGRESS)
        val needsConfirmation = active.count { it.status == OrderStatus.PLACED }.toLong()
        val preparing = active.count { it.status == OrderStatus.PREPARING }.toLong()
        val pastCount = orderRepository.countPlacedByVendorAndStatusIn(vendorUserId, PAST_STATUSES)
        val completedCount = orderRepository.countPlacedByVendorAndStatusIn(vendorUserId, setOf(OrderStatus.DELIVERED))
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
        val avgRating = kitchen?.takeIf { it.ratingCount > 0 }?.rating?.setScale(1, RoundingMode.HALF_UP)?.toDouble()

        val since = now.minus(Duration.ofDays(30))
        val onTimeRow = orderRepository.countOnTimeDeliveriesSince(vendorUserId, since).firstOrNull()
        val sampleSize = (onTimeRow?.getOrNull(0) as? Number)?.toLong() ?: 0L
        val onTimeCount = (onTimeRow?.getOrNull(1) as? Number)?.toLong() ?: 0L
        val prepSpeedPercent = if (sampleSize > 0L) ((onTimeCount * 100.0) / sampleSize).roundToInt() else null

        val acceptPairs = orderRepository.findAcceptTimestampsSince(vendorUserId, since)
        val acceptDurations = acceptPairs.mapNotNull { row ->
            val sent = row.getOrNull(0) as? Instant ?: return@mapNotNull null
            val accepted = row.getOrNull(1) as? Instant ?: return@mapNotNull null
            Duration.between(sent, accepted).seconds.takeIf { it >= 0 }
        }
        val avgAcceptSeconds = acceptDurations.takeIf { it.isNotEmpty() }?.average()?.toLong()

        return VendorOrderSummaryResponse(
            activeCount = active.size.toLong(),
            needsConfirmationCount = needsConfirmation,
            preparingCount = preparing,
            pastCount = pastCount,
            completedCount = completedCount,
            averageRating = avgRating,
            ratingCount = kitchen?.ratingCount ?: 0,
            prepSpeedPercent = prepSpeedPercent,
            onTimeSampleSize = sampleSize,
            avgAcceptSeconds = avgAcceptSeconds,
            kitchenArea = kitchen?.neighborhoodArea?.takeIf { it.isNotBlank() }
        )
    }

    /** Paginated history of delivered, rejected, expired, cancelled, or refused vendor orders. */
    @Transactional(readOnly = true)
    fun getPastOrders(
        vendorUserId: Long,
        page: Int,
        size: Int,
        search: String?,
        filter: String?
    ): VendorPastOrdersPageResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val normalizedFilter = filter?.trim()?.uppercase().orEmpty().ifEmpty { "ALL" }
        val today = LocalDate.now(clock.withZone(KitchenAvailability.ZONE))
        val (statuses, fromInstant) = when (normalizedFilter) {
            "ALL" -> PAST_STATUSES to null
            "TODAY" -> PAST_STATUSES to today.atStartOfDay(KitchenAvailability.ZONE).toInstant()
            "THIS_WEEK" -> PAST_STATUSES to today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(KitchenAvailability.ZONE).toInstant()
            "CANCELLED" -> CANCELLED_STATUSES to null
            else -> throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "filter must be one of ALL, TODAY, THIS_WEEK, CANCELLED"
            )
        }

        val trimmedSearch = search?.trim()?.takeIf { it.isNotEmpty() }
        val hasSearch = trimmedSearch != null
        val searchId = trimmedSearch
            ?.removePrefix("#")
            ?.removePrefix("TB-")
            ?.removePrefix("tb-")
            ?.toLongOrNull()
        val searchPattern = trimmedSearch?.lowercase()?.let { "%$it%" } ?: ""
        val matchingUserIds = if (hasSearch) {
            userRepository.findIdsByNameContainingIgnoreCase(trimmedSearch!!)
        } else {
            emptyList()
        }

        val result = orderRepository.findVendorPastOrders(
            vendorId = vendorUserId,
            statuses = statuses,
            fromInstant = fromInstant,
            hasSearch = hasSearch,
            searchId = searchId,
            searchPattern = searchPattern,
            hasMatchingUsers = matchingUserIds.isNotEmpty(),
            matchingUserIds = matchingUserIds.ifEmpty { listOf(-1L) },
            pageable = PageRequest.of(safePage, safeSize)
        )

        val completedCount = orderRepository.countPlacedByVendorAndStatusIn(vendorUserId, setOf(OrderStatus.DELIVERED))
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
        val avgRating = kitchen?.takeIf { it.ratingCount > 0 }?.rating?.setScale(1, RoundingMode.HALF_UP)?.toDouble()

        return VendorPastOrdersPageResponse(
            orders = toResponses(vendorUserId, result.content),
            page = result.number,
            size = result.size,
            hasNext = result.hasNext(),
            totalElements = result.totalElements,
            completedCount = completedCount,
            averageRating = avgRating,
            ratingCount = kitchen?.ratingCount ?: 0
        )
    }

    /** One of this vendor's orders, in any status; 404 for anyone else's. */
    @Transactional(readOnly = true)
    fun getOrder(vendorUserId: Long, orderId: Long): VendorOrderResponse {
        val order = orderRepository.findByIdAndVendorId(orderId, vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        return toResponse(vendorUserId, order)
    }

    /** The card for one order the caller already loaded (used after accept / reject). */
    fun toResponse(vendorUserId: Long, order: Order): VendorOrderResponse = toResponses(vendorUserId, listOf(order)).single()

    private fun toResponses(vendorUserId: Long, orders: List<Order>): List<VendorOrderResponse> {
        if (orders.isEmpty()) return emptyList()
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
        val allergensByItemId = menuItemRepository.findAllById(orders.flatMap { o -> o.items.map { it.menuItemId } }.toSet())
            .associate { it.id to it.allergens.sortedBy { tag -> tag.name } }
        val customerNames = userRepository.findAllById(orders.map { it.userId }.toSet())
            .associate { it.id to it.name }

        return orders.map { order ->
            val distanceKm = kitchen?.let { deliveryQuoteCalculator.quote(it, order.deliveryLat, order.deliveryLng).distanceKm }
            VendorOrderResponse(
                id = order.id,
                status = order.status,
                sentToKitchenAt = order.sentToKitchenAt,
                acceptDeadline = order.acceptDeadline,
                promisedAt = order.promisedAt,
                items = order.items.map { item ->
                    VendorOrderItemResponse(
                        name = item.menuItemName,
                        quantity = item.quantity,
                        optionsText = item.optionsText,
                        allergens = allergensByItemId[item.menuItemId].orEmpty(),
                        unitPrice = item.unitPrice,
                        totalPrice = item.totalPrice,
                        isOffer = item.isOffer
                    )
                },
                notes = order.notes,
                fulfillmentType = order.fulfillmentType,
                address = order.address,
                buildingFloor = order.buildingFloor,
                distanceKm = distanceKm,
                customerName = customerNames[order.userId]?.takeIf { it.isNotBlank() } ?: "Customer",
                customerPhone = order.phone,
                paymentMethodId = order.paymentMethodId,
                paymentStatus = order.paymentStatus,
                subtotal = order.subtotal,
                deliveryFee = order.deliveryFee,
                total = order.total,
                collectAmount = order.total.takeIf {
                    order.paymentStatus != PaymentStatus.PAID && order.paymentStatus != PaymentStatus.REFUNDED
                },
                defaultPrepTimeMinutes = kitchen?.prepTimeMinutes,
                orderNumber = "TB-${order.id}",
                placedAt = order.placedAt,
                acceptedAt = order.acceptedAt,
                deliveredAt = order.deliveredAt,
                reasonCode = order.reasonCode,
                reasonNote = order.reasonNote,
                cancelledBy = order.cancelledBy?.name,
                rating = null
            )
        }
    }

    companion object {
        val IN_PROGRESS = setOf(OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY)
        val CANCELLED_STATUSES = setOf(
            OrderStatus.CANCELLED,
            OrderStatus.REJECTED,
            OrderStatus.EXPIRED,
            OrderStatus.REFUSED
        )
        val PAST_STATUSES = CANCELLED_STATUSES + OrderStatus.DELIVERED
        const val MAX_PAGE_SIZE = 50
    }
}
