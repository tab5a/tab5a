package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.DeliveryQuoteDto
import java.util.Locale
import kotlin.math.roundToLong

/** Text helpers for the kitchen page, kept free of Compose so they can be unit tested. */
object KitchenFormatters {

    /** 950 -> "950", 2400 -> "2.4k", 12000 -> "12k", 1_500_000 -> "1.5M". */
    fun compactCount(value: Long): String = when {
        value < 1_000 -> value.toString()
        value < 1_000_000 -> shortened(value / 1_000.0, "k")
        else -> shortened(value / 1_000_000.0, "M")
    }

    private fun shortened(value: Double, suffix: String): String {
        val oneDecimal = (value * 10).toLong() / 10.0 // truncate, so 2,499 never shows as 2.5k
        return if (oneDecimal % 1.0 == 0.0 || oneDecimal >= 10) {
            "${oneDecimal.toLong()}$suffix"
        } else {
            String.format(Locale.US, "%.1f%s", oneDecimal, suffix)
        }
    }

    fun rating(value: Double): String = String.format(Locale.US, "%.1f", value)

    /** "25 EGP", or "27.50 EGP" when there are piasters. */
    fun money(amount: Double): String =
        if (amount % 1.0 == 0.0) "${amount.roundToLong()} EGP"
        else String.format(Locale.US, "%.2f EGP", amount)

    /** Area chip: "Sidi Gaber · 1.8 km", or just the area when the distance is unknown. */
    fun areaChip(area: String, delivery: DeliveryQuoteDto): String {
        val distance = delivery.distanceKm ?: return area
        return String.format(Locale.US, "%s · %.1f km", area, distance)
    }

    /** Delivery chip: "25 EGP · 35–45 min", "Delivery from 15 EGP" or "Outside delivery area". */
    fun deliveryChip(delivery: DeliveryQuoteDto): String {
        if (delivery.outOfRange) return "Outside delivery area"
        val fee = delivery.fee ?: return "Delivery from ${money(delivery.baseFee)}"
        val etaMin = delivery.etaMinMinutes
        val etaMax = delivery.etaMaxMinutes
        return if (etaMin != null && etaMax != null) {
            "${money(fee)} · $etaMin–$etaMax min"
        } else {
            money(fee)
        }
    }

    /** ["GLUTEN", "DAIRY"] -> "Contains gluten, dairy"; null when there are none. */
    fun allergens(tags: List<String>): String? {
        if (tags.isEmpty()) return null
        return "Contains " + tags.joinToString(", ") { it.lowercase(Locale.US).replace('_', ' ') }
    }
}
