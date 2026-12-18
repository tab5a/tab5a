package com.tab5a.backend.notification.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.service.OrderNotifier
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A push waiting for its order's transaction to commit (ORD-06, TAB-327). */
data class OrderPushEvent(val userId: Long, val message: PushMessage)

/**
 * Turns order changes into pushes (ORD-06, TAB-327). The text is built now, while the order is loaded, and
 * published as an event; [OrderPushListener] sends it only after the transaction commits, so a rolled-back
 * change never notifies anyone and a failed push never rolls an order back.
 */
@Component
class OrderPushNotifier(
    private val events: ApplicationEventPublisher
) : OrderNotifier {

    override fun newOrderForVendor(order: Order) {
        val items = order.items.sumOf { it.quantity }
        publish(
            order.vendorId, order, NEW_ORDER, VENDOR_CHANNEL,
            "New order #${order.id}",
            "$items item${if (items == 1) "" else "s"} · ${money(order.total)}"
        )
    }

    override fun accepted(order: Order) = publish(
        order.userId, order, "ORDER_ACCEPTED", CUSTOMER_CHANNEL,
        "Order #${order.id} accepted",
        "It's being prepared" + (arrives(order.promisedAt)?.let { " · arrives around $it" } ?: "")
    )

    override fun rejected(order: Order) = publish(
        order.userId, order, "ORDER_REJECTED", CUSTOMER_CHANNEL,
        "Order #${order.id} wasn't accepted",
        listOfNotNull(reason(order) ?: "The kitchen couldn't take it.", refund(order)).joinToString(" ")
    )

    override fun expired(order: Order) = publish(
        order.userId, order, "ORDER_EXPIRED", CUSTOMER_CHANNEL,
        "Order #${order.id} was cancelled",
        listOfNotNull("The kitchen didn't answer in time.", refund(order)).joinToString(" ")
    )

    override fun statusChanged(order: Order) {
        when (order.status) {
            OrderStatus.OUT_FOR_DELIVERY -> publish(
                order.userId, order, "ORDER_OUT_FOR_DELIVERY", CUSTOMER_CHANNEL,
                "Order #${order.id} is on its way",
                arrives(order.promisedAt)?.let { "Arrives around $it" } ?: "It's on its way to you"
            )
            OrderStatus.DELIVERED -> publish(
                order.userId, order, "ORDER_DELIVERED", CUSTOMER_CHANNEL,
                "Order #${order.id} delivered", "Enjoy your meal!"
            )
            OrderStatus.CANCELLED -> if (order.cancelledBy == OrderActor.VENDOR) {
                publish(
                    order.userId, order, "ORDER_CANCELLED", CUSTOMER_CHANNEL,
                    "Order #${order.id} was cancelled",
                    listOfNotNull(reason(order) ?: "The kitchen had to cancel it.", refund(order)).joinToString(" ")
                )
            }
            // ready and refused don't need a push to the customer
            else -> Unit
        }
    }

    override fun etaChanged(order: Order) {
        val at = arrives(order.promisedAt) ?: return
        publish(
            order.userId, order, "ORDER_ETA_CHANGED", CUSTOMER_CHANNEL,
            "New time for order #${order.id}", "Now arriving around $at"
        )
    }

    private fun publish(userId: Long, order: Order, type: String, channel: String, title: String, body: String) {
        events.publishEvent(
            OrderPushEvent(
                userId,
                PushMessage(
                    title = title,
                    body = body,
                    channelId = channel,
                    data = mapOf("type" to type, "orderId" to order.id.toString(), "status" to order.status.name)
                )
            )
        )
    }

    private fun reason(order: Order): String? =
        if (order.reasonCode == "OTHER") order.reasonNote?.takeIf { it.isNotBlank() } else REASONS[order.reasonCode]

    private fun refund(order: Order): String? =
        "Your payment has been refunded.".takeIf { order.paymentStatus == PaymentStatus.REFUNDED }

    private fun arrives(at: Instant?): String? = at?.let { CLOCK.format(it.atZone(CAIRO)) }

    private fun money(amount: BigDecimal): String = "${amount.stripTrailingZeros().toPlainString()} EGP"

    companion object {
        const val NEW_ORDER = "NEW_ORDER"
        const val VENDOR_CHANNEL = "vendor_orders"
        const val CUSTOMER_CHANNEL = "order_updates"
        private val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")
        private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        private val REASONS = mapOf(
            "OUT_OF_INGREDIENT" to "The kitchen ran out of an ingredient.",
            "TOO_BUSY" to "The kitchen is too busy right now.",
            "CLOSING_EARLY" to "The kitchen is closing early.",
            "OUTSIDE_DELIVERY_AREA" to "You're outside the kitchen's delivery area.",
            "KITCHEN_PROBLEM" to "The kitchen had a problem."
        )
    }
}

/** Sends [OrderPushEvent]s once the order's transaction has committed. */
@Component
class OrderPushListener(
    private val notificationService: NotificationService
) {
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onOrderPush(event: OrderPushEvent) = notificationService.send(event.userId, event.message)
}
