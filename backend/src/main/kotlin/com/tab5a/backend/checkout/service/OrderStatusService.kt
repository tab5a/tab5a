package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.common.OrderApiException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

/**
 * The only way an order changes status (CART-05, TAB-304). Every later story (accept, reject, expire,
 * ready, delivered, cancel) calls [move].
 *
 * The caller loads the order with a row lock (`OrderRepository.findByIdForUpdate` and friends) inside its
 * transaction, so two requests racing on the same order run one after the other: the second one sees the
 * new status and gets `409 ORDER_STATUS_CHANGED`.
 */
@Service
class OrderStatusService(
    private val orderRepository: OrderRepository,
    private val historyRepository: OrderStatusHistoryRepository,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /**
     * Moves [order] to [to] and writes the history row. `409 ORDER_STATUS_CHANGED` (with the current status)
     * when the move isn't allowed from where the order is now.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun move(
        order: Order,
        to: OrderStatus,
        actor: OrderActor,
        actorUserId: Long? = null,
        reasonCode: String? = null,
        reasonNote: String? = null,
        at: Instant = clock.instant()
    ): Order {
        val from = order.status
        if (!from.canMoveTo(to)) {
            throw statusChanged(order)
        }

        order.status = to
        order.updatedAt = at
        if (reasonCode != null) order.reasonCode = reasonCode
        if (reasonNote != null) order.reasonNote = reasonNote
        if (to == OrderStatus.CANCELLED) order.cancelledBy = actor

        // flushed now: callers (e.g. the daily batch count) re-read orders by status right after
        val saved = orderRepository.saveAndFlush(order)
        historyRepository.save(
            OrderStatusHistory(
                orderId = saved.id,
                fromStatus = from,
                toStatus = to,
                changedByType = actor,
                changedByUserId = actorUserId,
                reasonCode = reasonCode,
                reasonNote = reasonNote,
                changedAt = at
            )
        )
        return saved
    }

    companion object {
        fun statusChanged(order: Order) = OrderApiException(
            status = HttpStatus.CONFLICT,
            code = "ORDER_STATUS_CHANGED",
            message = "This order is already ${order.status}",
            details = mapOf("currentStatus" to order.status.name)
        )
    }
}
