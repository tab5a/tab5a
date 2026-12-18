package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.CustomerOrderDetail
import com.tab5a.backend.checkout.dto.CustomerOrderItem
import com.tab5a.backend.checkout.dto.CustomerOrderPage
import com.tab5a.backend.checkout.dto.CustomerOrderSummary
import com.tab5a.backend.checkout.dto.OrderStatusStep
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.service.DailyBatchService
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock

/** The customer's side of an order: their list, tracking and the 2-minute cancel (ORD-05, TAB-322 / TAB-323). */
@Service
class CustomerOrderService(
    private val orderRepository: OrderRepository,
    private val historyRepository: OrderStatusHistoryRepository,
    private val kitchenRepository: KitchenRepository,
    private val orderStatusService: OrderStatusService,
    private val orderRefunds: OrderRefunds,
    private val dailyBatchService: DailyBatchService,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** Orders the customer actually placed (not unfinished checkouts), active first, then newest first. */
    @Transactional(readOnly = true)
    fun listOrders(userId: Long, page: Int, size: Int): CustomerOrderPage {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val slice = orderRepository.findPlacedByUser(userId, ACTIVE, PageRequest.of(safePage, safeSize))
        val kitchenNames = kitchenRepository.findAllByOwnerUserIdIn(slice.content.map { it.vendorId }.toSet())
            .associate { it.ownerUserId to it.name }
        return CustomerOrderPage(
            items = slice.content.map { order ->
                CustomerOrderSummary(
                    id = order.id,
                    kitchenName = kitchenNames[order.vendorId] ?: UNKNOWN_KITCHEN,
                    status = order.status,
                    active = order.status in ACTIVE,
                    paymentMethodId = order.paymentMethodId,
                    paymentStatus = order.paymentStatus,
                    total = order.total,
                    itemCount = order.items.sumOf { it.quantity },
                    placedAt = order.placedAt,
                    promisedAt = order.promisedAt
                )
            },
            page = safePage,
            size = safeSize,
            hasMore = slice.hasNext()
        )
    }

    /** One of the customer's orders with its timeline; 404 for anyone else's. */
    @Transactional(readOnly = true)
    fun getOrder(userId: Long, orderId: Long): CustomerOrderDetail {
        val order = orderRepository.findByIdAndUserId(orderId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        return toDetail(order)
    }

    /**
     * Cancels the order while the customer still can: an unfinished checkout, or a placed order that hasn't reached
     * the kitchen yet (server clock). After that `409 CANCEL_WINDOW_CLOSED`. A paid online order is refunded.
     * The release job locks the same row, so a cancel at 1:59 and the release at 2:00 can't both happen.
     */
    @Transactional
    fun cancel(
        userId: Long,
        orderId: Long,
        reason: CancellationReason = CancellationReason.CUSTOMER_REQUEST
    ): CustomerOrderDetail {
        val order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        if (order.status == OrderStatus.CANCELLED) return toDetail(order)

        val now = clock.instant()
        val sentToKitchenAt = order.sentToKitchenAt
        val canCancel = order.status == OrderStatus.PENDING ||
            (order.status == OrderStatus.PLACED && sentToKitchenAt != null && now.isBefore(sentToKitchenAt))
        if (!canCancel) {
            throw OrderApiException(
                HttpStatus.CONFLICT, "CANCEL_WINDOW_CLOSED",
                "The kitchen already has this order, so it can't be cancelled",
                mapOf("currentStatus" to order.status.name)
            )
        }

        order.cancellationReason = reason
        orderRefunds.refundIfPaid(order)
        orderStatusService.move(order, OrderStatus.CANCELLED, OrderActor.CUSTOMER, userId, reasonCode = reason.name, at = now)
        dailyBatchService.reconcileCancelledOrder(order, now)
        return toDetail(order)
    }

    private fun toDetail(order: Order): CustomerOrderDetail {
        val kitchen = kitchenRepository.findByOwnerUserId(order.vendorId)
        return CustomerOrderDetail(
            id = order.id,
            status = order.status,
            kitchenName = kitchen?.name ?: UNKNOWN_KITCHEN,
            kitchenPhone = kitchen?.phoneNumber?.takeIf { order.acceptedAt != null },
            items = order.items.map {
                CustomerOrderItem(it.menuItemName, it.quantity, it.optionsText, it.totalPrice)
            },
            subtotal = order.subtotal,
            deliveryFee = order.deliveryFee,
            total = order.total,
            paymentMethodId = order.paymentMethodId,
            paymentStatus = order.paymentStatus,
            address = order.address,
            buildingFloor = order.buildingFloor,
            notes = order.notes,
            placedAt = order.placedAt,
            sentToKitchenAt = order.sentToKitchenAt,
            acceptedAt = order.acceptedAt,
            promisedAt = order.promisedAt,
            deliveredAt = order.deliveredAt,
            reasonCode = order.reasonCode,
            reasonNote = order.reasonNote,
            cancelledBy = order.cancelledBy,
            history = historyRepository.findAllByOrderIdOrderByChangedAtAscIdAsc(order.id)
                .map { OrderStatusStep(it.toStatus, it.changedAt) },
            serverTime = clock.instant()
        )
    }

    companion object {
        val ACTIVE = setOf(OrderStatus.PLACED, OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY)
        const val MAX_PAGE_SIZE = 50
        private const val UNKNOWN_KITCHEN = "Kitchen"
    }
}
