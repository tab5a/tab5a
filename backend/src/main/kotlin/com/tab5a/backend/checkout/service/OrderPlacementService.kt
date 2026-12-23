package com.tab5a.backend.checkout.service

import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.config.OrderProperties
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.math.RoundingMode
import java.time.Clock

/**
 * Hands a finished checkout to the kitchen (CART-05, TAB-306). The only code that takes an order out of
 * PENDING. Called for cash on delivery, a successful simulated payment and a successful Paymob callback.
 *
 * Callers load the order with a row lock, so a webhook and a retry can't both place it: whoever comes second
 * finds it already PLACED and gets it back unchanged.
 */
@Service
class OrderPlacementService(
    private val orderRepository: OrderRepository,
    private val orderStatusService: OrderStatusService,
    private val cartRepository: CartRepository,
    private val orderProperties: OrderProperties,
    private val orderRefunds: OrderRefunds,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /**
     * Places [order]: payment status, timers (grace period, then the kitchen's accept window), commission,
     * the first history row (PENDING → PLACED) and an empty cart. Does nothing if it was already placed.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun place(order: Order, paymentStatus: PaymentStatus, actor: OrderActor, actorUserId: Long? = null): Order {
        if (order.status != OrderStatus.PENDING) {
            // ORD-03: the checkout timed out before the payment landed, so the money goes back
            if (paymentStatus == PaymentStatus.PAID && order.status == OrderStatus.CANCELLED &&
                order.paymentStatus != PaymentStatus.REFUNDED
            ) {
                order.paymentStatus = PaymentStatus.PAID
                orderRefunds.refundIfPaid(order)
                order.updatedAt = clock.instant()
                orderRepository.save(order)
            }
            return order
        }

        val now = clock.instant()
        val sentToKitchenAt = now.plus(orderProperties.gracePeriod)
        order.paymentStatus = paymentStatus
        order.placedAt = now
        order.sentToKitchenAt = sentToKitchenAt
        order.acceptDeadline = sentToKitchenAt.plus(orderProperties.acceptWindow)
        order.commissionAmount = order.subtotal.multiply(orderProperties.commissionRate).setScale(2, RoundingMode.HALF_UP)

        orderStatusService.move(order, OrderStatus.PLACED, actor, actorUserId, at = now)
        cartRepository.deleteByUserId(order.userId)
        return order
    }

    /** An online payment failed: the order stays PENDING so the customer can try again. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun recordFailedPayment(order: Order): Order {
        if (order.status != OrderStatus.PENDING) return order
        order.paymentStatus = PaymentStatus.FAILED
        order.updatedAt = clock.instant()
        return orderRepository.save(order)
    }
}
