package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.MenuSectionDto
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

/**
 * Offer helpers for the kitchen page (KIT-04 / TAB-183). The server decides which offers are active
 * and sends `offerEndsAt` as a UTC ISO time; the app only counts down. Pure so it can be unit tested.
 */
object MenuOffers {

    const val OFFERS_KEY = "offers"

    fun isOffersSection(section: MenuSectionDto): Boolean = section.key == OFFERS_KEY

    /** "2026-12-11T18:00:00Z" -> Instant; null when missing or unreadable. */
    fun parseEndsAt(value: String?): Instant? = try {
        value?.let(Instant::parse)
    } catch (e: DateTimeParseException) {
        null
    }

    fun hasOffer(item: CustomerMenuItemDto): Boolean = item.offerPrice != null && item.offerPrice < item.price

    /** Rounded percentage off, e.g. 145 -> 115 is 21. */
    fun discountPercent(item: CustomerMenuItemDto): Int? {
        val offer = item.offerPrice ?: return null
        if (offer >= item.price || item.price <= 0.0) return null
        return ((1 - offer / item.price) * 100).roundToInt().coerceAtLeast(1)
    }

    /**
     * "Ends in 04h 22m", "Ends in 2d 05h" or "Ends in 00h 01m"; minutes are rounded up so it never
     * shows 0 while the offer is still on. Null when there is no end time or it has passed.
     */
    fun endsInLabel(endsAt: Instant?, now: Instant): String? {
        if (endsAt == null || !endsAt.isAfter(now)) return null
        val totalMinutes = (Duration.between(now, endsAt).toMillis() + 59_999) / 60_000
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes / 60) % 24
        val minutes = totalMinutes % 60
        return if (days > 0) {
            "Ends in ${days}d %02dh".format(hours)
        } else {
            "Ends in %02dh %02dm".format(hours, minutes)
        }
    }

    /** The soonest offer end still in the future, so the menu can be reloaded when it passes. */
    fun nextExpiry(menu: KitchenMenuDto?, now: Instant): Instant? =
        menu?.sections.orEmpty()
            .flatMap { it.items }
            .mapNotNull { parseEndsAt(it.offerEndsAt) }
            .filter { it.isAfter(now) }
            .minOrNull()

    fun offerCount(sections: List<MenuSectionDto>): Int =
        sections.firstOrNull(::isOffersSection)?.items?.size ?: 0
}
