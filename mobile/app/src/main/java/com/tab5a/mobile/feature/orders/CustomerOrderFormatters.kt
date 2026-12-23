package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.core.network.CustomerOrderSummaryDto
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One step of the tracking timeline (ORD-05). [at] is null until the order gets there. */
data class TimelineStep(val label: String, val at: String?, val reached: Boolean)

/** Text for the customer's Orders tab and tracking screen (ORD-05). Pure functions of the order and "now". */
object CustomerOrderFormatters {

    private val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.US)

    private val STEPS = listOf(
        "PLACED" to "Placed",
        "PREPARING" to "Being prepared",
        "READY" to "Ready",
        "OUT_FOR_DELIVERY" to "On the way",
        "DELIVERED" to "Delivered"
    )

    private val REASONS = mapOf(
        "OUT_OF_INGREDIENT" to "The kitchen ran out of an ingredient",
        "TOO_BUSY" to "The kitchen is too busy right now",
        "CLOSING_EARLY" to "The kitchen is closing early",
        "OUTSIDE_DELIVERY_AREA" to "You're outside the kitchen's delivery area",
        "KITCHEN_PROBLEM" to "The kitchen had a problem",
        "CUSTOMER_REFUSED" to "The order was refused at the door",
        "CUSTOMER_UNREACHABLE" to "The driver couldn't reach you",
        "WRONG_ADDRESS" to "The address was wrong",
        "ACCEPT_TIMEOUT" to "The kitchen didn't answer in time",
        "CHECKOUT_TIMEOUT" to "Checkout wasn't finished"
    )

    fun parse(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    fun clock(iso: String?): String? = parse(iso)?.let { CLOCK.format(it.atZone(CAIRO)) }

    fun date(iso: String?): String = parse(iso)?.let { DATE.format(it.atZone(CAIRO)) } ?: ""

    /** The big line on the tracking screen. [now] is the server's time. */
    fun headline(order: CustomerOrderDetailDto, now: Instant): String {
        val arrives = clock(order.promisedAt)?.let { " · arrives around $it" } ?: ""
        return when (order.status) {
            "PENDING" -> "Waiting for payment"
            "PLACED" -> if (parse(order.sentToKitchenAt)?.isAfter(now) == true) {
                "Sending to the kitchen…"
            } else {
                "Waiting for the kitchen to accept"
            }
            "PREPARING" -> "Your order is being prepared$arrives"
            "READY" -> "Ready, waiting for the driver$arrives"
            "OUT_FOR_DELIVERY" -> "On its way$arrives"
            "DELIVERED" -> "Delivered"
            "REJECTED" -> "The kitchen couldn't take your order"
            "EXPIRED" -> "The kitchen didn't answer in time"
            "CANCELLED" -> if (order.cancelledBy == "CUSTOMER") "You cancelled this order" else "This order was cancelled"
            "REFUSED" -> "The delivery didn't go through"
            else -> order.status
        }
    }

    /** Short status for a row in the Orders list. */
    fun listStatus(order: CustomerOrderSummaryDto): String = when (order.status) {
        "PLACED" -> "Waiting for the kitchen"
        "PREPARING" -> clock(order.promisedAt)?.let { "Being prepared · arrives around $it" } ?: "Being prepared"
        "READY" -> "Ready"
        "OUT_FOR_DELIVERY" -> clock(order.promisedAt)?.let { "On its way · arrives around $it" } ?: "On its way"
        "DELIVERED" -> "Delivered"
        "REJECTED" -> "Rejected"
        "EXPIRED" -> "Not answered"
        "CANCELLED" -> "Cancelled"
        "REFUSED" -> "Not delivered"
        else -> order.status
    }

    /** Why it ended badly, or null for orders that are fine. */
    fun reason(order: CustomerOrderDetailDto): String? {
        if (order.status !in setOf("REJECTED", "EXPIRED", "CANCELLED", "REFUSED")) return null
        // the headline already says "You cancelled this order"
        if (order.reasonCode == "CUSTOMER_REQUEST") return null
        val note = order.reasonNote?.takeIf { it.isNotBlank() }
        return when {
            order.reasonCode == "OTHER" && note != null -> note
            order.reasonCode != null -> listOfNotNull(REASONS[order.reasonCode], note).joinToString(": ").ifBlank { null }
            else -> note
        }
    }

    /** "Refunded" once an online payment came back. */
    fun refund(order: CustomerOrderDetailDto): String? =
        if (order.paymentStatus == "REFUNDED") "Your payment was refunded" else null

    /** Placed → Delivered with the time each step was reached. */
    fun timeline(order: CustomerOrderDetailDto): List<TimelineStep> {
        val reachedAt = order.history.associate { it.status to it.at }
        val lastReached = STEPS.indexOfLast { (status, _) -> status in reachedAt || status == order.status }
        return STEPS.mapIndexed { index, (status, label) ->
            TimelineStep(label = label, at = clock(reachedAt[status]), reached = index <= lastReached)
        }
    }

    /**
     * "Cancel · 1:42" while the customer can still cancel, null after. [now] is the server's time, so a phone
     * with a wrong clock still shows the right countdown.
     */
    fun cancelLabel(order: CustomerOrderDetailDto, now: Instant): String? {
        if (order.status != "PLACED") return null
        val until = parse(order.sentToKitchenAt) ?: return null
        val left = Duration.between(now, until)
        if (left.isNegative || left.isZero) return null
        val seconds = (left.toMillis() + 999) / 1000
        return String.format(Locale.US, "Cancel · %d:%02d", seconds / 60, seconds % 60)
    }

    /** How far the phone's clock is behind the server's, from the time the order was loaded. */
    fun serverOffset(order: CustomerOrderDetailDto, phoneNowAtLoad: Instant): Duration =
        parse(order.serverTime)?.let { Duration.between(phoneNowAtLoad, it) } ?: Duration.ZERO
}
