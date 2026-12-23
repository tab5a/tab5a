package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.config.OrderProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant

/**
 * The order timers (ORD-03, TAB-317), run every 15 seconds by [OrderTimerJob]:
 * - release: an order whose grace period is over reaches the kitchen (vendor push in ORD-06)
 * - expire: an order the kitchen didn't answer in time is EXPIRED and refunded if paid
 * - unfinished checkout: an order still PENDING after the checkout timeout is CANCELLED
 *
 * Each order gets its own transaction and is locked and re-checked first, so overlapping runs, a restart or a
 * vendor answering at the same moment can't process it twice. One bad order doesn't stop the rest.
 */
@Service
class OrderTimerService(
    private val orderRepository: OrderRepository,
    private val orderStatusService: OrderStatusService,
    private val orderRefunds: OrderRefunds,
    private val orderNotifier: OrderNotifier,
    private val orderProperties: OrderProperties,
    private val transactionTemplate: TransactionTemplate,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {
    private val log = LoggerFactory.getLogger(OrderTimerService::class.java)

    fun runOnce(now: Instant = clock.instant()) {
        releaseDue(now)
        expireDue(now)
        cancelUnfinishedCheckouts(now)
    }

    fun releaseDue(now: Instant): Int = forEachLocked(orderRepository.findIdsToRelease(now)) { order ->
        val sentToKitchenAt = order.sentToKitchenAt
        if (order.status != OrderStatus.PLACED || order.vendorNotifiedAt != null ||
            sentToKitchenAt == null || sentToKitchenAt.isAfter(now)
        ) return@forEachLocked false
        order.vendorNotifiedAt = now
        orderRepository.save(order)
        orderNotifier.newOrderForVendor(order)
        true
    }

    fun expireDue(now: Instant): Int = forEachLocked(orderRepository.findIdsToExpire(now)) { order ->
        val deadline = order.acceptDeadline
        if (order.status != OrderStatus.PLACED || deadline == null || deadline.isAfter(now)) return@forEachLocked false
        orderRefunds.refundIfPaid(order)
        orderStatusService.move(order, OrderStatus.EXPIRED, OrderActor.SYSTEM, reasonCode = ACCEPT_TIMEOUT, at = now)
        orderNotifier.expired(order)
        true
    }

    fun cancelUnfinishedCheckouts(now: Instant): Int {
        val cutoff = now.minus(orderProperties.checkoutTimeout)
        return forEachLocked(orderRepository.findIdsOfUnfinishedCheckouts(cutoff)) { order ->
            if (order.status != OrderStatus.PENDING || order.createdAt.isAfter(cutoff)) return@forEachLocked false
            orderStatusService.move(order, OrderStatus.CANCELLED, OrderActor.SYSTEM, reasonCode = CHECKOUT_TIMEOUT, at = now)
            true
        }
    }

    /** Runs [step] on each order in its own transaction; returns how many it changed. */
    private fun forEachLocked(ids: List<Long>, step: (Order) -> Boolean): Int = ids.count { id ->
        try {
            transactionTemplate.execute {
                orderRepository.findByIdForUpdate(id)?.let(step) ?: false
            } ?: false
        } catch (e: Exception) {
            log.error("Order timer failed for order {}", id, e)
            false
        }
    }

    companion object {
        const val ACCEPT_TIMEOUT = "ACCEPT_TIMEOUT"
        const val CHECKOUT_TIMEOUT = "CHECKOUT_TIMEOUT"
    }
}
