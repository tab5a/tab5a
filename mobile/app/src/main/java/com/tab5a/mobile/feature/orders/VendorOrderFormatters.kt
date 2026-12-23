package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The four columns of the vendor's queue (ORD-02) and which order status each one shows. */
enum class OrderSection(val label: String, val status: String) {
    NEW("New", "PLACED"),
    PREPARING("Preparing", "PREPARING"),
    READY("Ready", "READY"),
    ON_THE_WAY("On the way", "OUT_FOR_DELIVERY")
}

/** How urgent a card's timer looks. */
enum class TimerTone { NORMAL, SOON, LATE }

data class OrderTimer(val text: String, val tone: TimerTone)

/** Text for the vendor's order cards. Pure functions of the order and "now", so they're easy to test. */
object VendorOrderFormatters {

    private val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")
    private val CLOCK_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private const val SOON_MINUTES = 10L

    fun parse(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    /** "Just now", "5 min ago", "1 h 12 min ago": time since the order reached the kitchen. */
    fun elapsed(sinceIso: String?, now: Instant): String {
        val since = parse(sinceIso) ?: return ""
        val minutes = Duration.between(since, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "$minutes min ago"
            else -> "${minutes / 60} h ${minutes % 60} min ago"
        }
    }

    /**
     * The card's timer: for a new order the time left to accept, for one being prepared or ready the time left
     * to the promised time (amber within 10 minutes, red when late). Null when there's nothing to count.
     */
    fun timer(order: VendorOrderDto, now: Instant): OrderTimer? = when (order.status) {
        "PLACED" -> parse(order.acceptDeadline)?.let { deadline ->
            val left = Duration.between(now, deadline)
            if (left.isNegative || left.isZero) {
                OrderTimer("Accept time is up", TimerTone.LATE)
            } else {
                val tone = if (left.toMinutes() < 2) TimerTone.SOON else TimerTone.NORMAL
                OrderTimer("Accept within ${minSec(left)}", tone)
            }
        }
        "PREPARING", "READY", "OUT_FOR_DELIVERY" -> parse(order.promisedAt)?.let { promised ->
            val left = Duration.between(now, promised)
            val minutesLeft = ceilMinutes(left.seconds)
            when {
                left.isNegative -> OrderTimer("${ceilMinutes(-left.seconds)} min late", TimerTone.LATE)
                minutesLeft <= SOON_MINUTES -> OrderTimer("Due in $minutesLeft min", TimerTone.SOON)
                else -> OrderTimer("Due in $minutesLeft min", TimerTone.NORMAL)
            }
        }
        else -> null
    }

    /** "2 × Mahshi Tray". */
    fun itemLine(quantity: Int, name: String): String = "$quantity × $name"

    /** "Cash on delivery · Collect 405 EGP" or "Paid by card · 405 EGP". */
    fun payment(order: VendorOrderDto): String {
        val collect = order.collectAmount
        if (collect != null) return "Cash on delivery · Collect ${KitchenFormatters.money(collect)}"
        val method = when (order.paymentMethodId.lowercase(Locale.US)) {
            "card" -> "Paid by card"
            "vf" -> "Paid with Vodafone Cash"
            "instapay" -> "Paid with InstaPay"
            else -> "Paid online"
        }
        return "$method · ${KitchenFormatters.money(order.total)}"
    }

    /** "Smouha · 2.4 km", "Pickup" or "Meeting point · Smouha". */
    fun destination(order: VendorOrderDto): String {
        val where = listOfNotNull(order.address.takeIf { it.isNotBlank() }, order.buildingFloor).joinToString(", ")
        return when (order.fulfillmentType) {
            "PICKUP" -> "Pickup"
            "MEETING_POINT" -> "Meeting point · $where"
            else -> listOfNotNull(where, order.distanceKm?.let { km(it) }).joinToString(" · ")
        }
    }

    private fun km(distance: Double): String =
        if (distance % 1.0 == 0.0) "${distance.toLong()} km" else String.format(Locale.US, "%.1f km", distance)

    /** What customers see right now, and why: "Open", "Busy until 8:30 PM", "Closed: outside your hours (opens 9:00 AM)". */
    fun availability(dto: VendorKitchenAvailabilityDto): String = when (dto.effectiveStatus) {
        "OPEN" -> "Open · taking orders"
        "BUSY" -> parse(dto.busyUntil)?.let { "Busy until ${CLOCK_TIME.format(it.atZone(CAIRO))}" } ?: "Busy"
        else -> when (dto.closedReason) {
            "OUTSIDE_HOURS" -> "Closed: outside your hours" + (dto.opensAt?.let { " (opens ${hhmm(it)})" } ?: "")
            else -> "Closed · not taking orders"
        }
    }

    private fun hhmm(value: String): String =
        runCatching { CLOCK_TIME.format(java.time.LocalTime.parse(value)) }.getOrDefault(value)

    /** Whole minutes, rounded up (Math.ceilDiv needs a newer Android than our minSdk). */
    private fun ceilMinutes(seconds: Long): Long = (seconds + 59) / 60

    private fun minSec(d: Duration): String {
        val total = d.seconds
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }
}
