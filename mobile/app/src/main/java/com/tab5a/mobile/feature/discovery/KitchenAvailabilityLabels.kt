package com.tab5a.mobile.feature.discovery

import com.tab5a.mobile.core.network.KitchenAvailabilityDto
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** ORD-01 (TAB-311): what customers see when a kitchen isn't taking orders. */
object KitchenAvailabilityLabels {
    private val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    /** A missing availability (an older backend, or an empty cart) counts as open. */
    fun isOpen(availability: KitchenAvailabilityDto?): Boolean =
        availability == null || !availability.status.equals("BUSY", true) && !availability.status.equals("CLOSED", true)

    /** The badge: "Closed · opens 9:00 AM", "Busy · back around 8:30 PM", or null when open. */
    fun badge(availability: KitchenAvailabilityDto?): String? {
        if (isOpen(availability)) return null
        return if (availability!!.status.equals("BUSY", true)) {
            busyUntil(availability)?.let { "Busy · back around $it" } ?: "Busy"
        } else {
            opensAt(availability)?.let { "Closed · opens $it" } ?: "Closed"
        }
    }

    /** Why the cart can't be checked out, or null when the kitchen is open. */
    fun checkoutReason(availability: KitchenAvailabilityDto?, kitchenName: String?): String? {
        if (isOpen(availability)) return null
        val kitchen = kitchenName?.takeIf { it.isNotBlank() } ?: "This kitchen"
        return if (availability!!.status.equals("BUSY", true)) {
            "$kitchen is busy" + (busyUntil(availability)?.let { " until $it" } ?: " right now") +
                ". You can order once it's back."
        } else {
            "$kitchen is closed" + (opensAt(availability)?.let { " and opens at $it" } ?: " right now") +
                ". You can order once it opens."
        }
    }

    private fun busyUntil(a: KitchenAvailabilityDto): String? =
        a.busyUntil?.let { runCatching { CLOCK.format(Instant.parse(it).atZone(CAIRO)) }.getOrNull() }

    private fun opensAt(a: KitchenAvailabilityDto): String? =
        a.opensAt?.let { runCatching { CLOCK.format(LocalTime.parse(it)) }.getOrNull() }
}
