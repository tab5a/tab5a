package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.gateway.PaymentGateway
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.PaymentStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * Gives an online payment back when an order won't be cooked (ORD-03): rejected, expired, or paid after its
 * checkout had already timed out. Cash orders were never charged, so there's nothing to do for them.
 */
@Component
class OrderRefunds(
    private val paymentGateway: PaymentGateway
) {
    private val log = LoggerFactory.getLogger(OrderRefunds::class.java)

    /** Refunds [order] if it's PAID and sets REFUNDED. Saving is up to the caller's transaction. */
    fun refundIfPaid(order: Order): Boolean {
        if (order.paymentStatus != PaymentStatus.PAID) return false
        val result = paymentGateway.refund(order.id, order.total)
        if (!result.success) {
            // left PAID so it shows up for a manual refund
            log.warn("Refund failed for order {}: {}", order.id, result.message)
            return false
        }
        order.paymentStatus = PaymentStatus.REFUNDED
        return true
    }
}
