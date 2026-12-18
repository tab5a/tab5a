package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * Who hears about an order's progress. ORD-06 replaces the logging with push notifications to the vendor
 * (new order) and the customer (accepted with ETA, rejected with reason, expired).
 */
interface OrderNotifier {
    fun newOrderForVendor(order: Order)
    fun accepted(order: Order)
    fun rejected(order: Order)
    fun expired(order: Order)
    /** ORD-04: ready, out for delivery, delivered, refused or cancelled by the vendor. */
    fun statusChanged(order: Order)
    /** ORD-04: the vendor added time; the customer gets the new promised time. */
    fun etaChanged(order: Order)
}

@Component
class LoggingOrderNotifier : OrderNotifier {
    private val log = LoggerFactory.getLogger(LoggingOrderNotifier::class.java)

    override fun newOrderForVendor(order: Order) = log.info("Order {} reached vendor {}", order.id, order.vendorId)
    override fun accepted(order: Order) = log.info("Order {} accepted, promised at {}", order.id, order.promisedAt)
    override fun rejected(order: Order) = log.info("Order {} rejected: {}", order.id, order.reasonCode)
    override fun expired(order: Order) = log.info("Order {} expired without an answer", order.id)
    override fun statusChanged(order: Order) = log.info("Order {} is now {}", order.id, order.status)
    override fun etaChanged(order: Order) = log.info("Order {} now promised at {}", order.id, order.promisedAt)
}
