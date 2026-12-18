package com.tab5a.mobile.feature.checkout

import com.tab5a.mobile.data.repository.CheckoutException
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the error dialog offers besides closing it. */
enum class CheckoutErrorAction {
    NONE,
    /** A dish is gone: back to the cart to remove it. */
    BACK_TO_CART,
    /** Too far: pick another address on the delivery step. */
    CHANGE_ADDRESS
}

/** An error ready for the checkout dialog. */
data class CheckoutProblem(
    val title: String,
    val message: String,
    val action: CheckoutErrorAction = CheckoutErrorAction.NONE
)

/** CART-05 (TAB-307): turns what the backend refused into a message the customer understands. */
object CheckoutProblems {
    private val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")
    private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun from(error: Throwable, fallback: String): CheckoutProblem {
        val e = error as? CheckoutException
            ?: return CheckoutProblem("Error", error.message?.takeIf { it.isNotBlank() } ?: fallback)
        return when (e.code) {
            "KITCHEN_UNAVAILABLE" -> CheckoutProblem("Kitchen not taking orders", kitchenMessage(e))
            "ITEM_UNAVAILABLE" -> CheckoutProblem(
                "Some dishes are no longer available",
                if (e.items.isEmpty()) {
                    "Some dishes in your cart can't be ordered any more. Remove them from your cart to continue."
                } else {
                    "${e.items.joinToString(", ")} ${if (e.items.size == 1) "is" else "are"} no longer available. " +
                        "Remove ${if (e.items.size == 1) "it" else "them"} from your cart to continue."
                },
                CheckoutErrorAction.BACK_TO_CART
            )
            "OUT_OF_RANGE" -> CheckoutProblem(
                "Too far for delivery",
                (e.maxDeliveryKm?.let { "This kitchen delivers up to ${km(it)} km. " }
                    ?: "This kitchen doesn't deliver to this address. ") +
                    "Choose a closer address or pick up your order.",
                CheckoutErrorAction.CHANGE_ADDRESS
            )
            else -> CheckoutProblem("Error", e.message?.takeIf { it.isNotBlank() } ?: fallback)
        }
    }

    private fun kitchenMessage(e: CheckoutException): String {
        val busyUntil = e.busyUntil?.let { runCatching { CLOCK.format(Instant.parse(it).atZone(CAIRO)) }.getOrNull() }
        val opensAt = e.opensAt?.let { runCatching { CLOCK.format(LocalTime.parse(it)) }.getOrNull() }
        return when {
            busyUntil != null -> "The kitchen is busy until $busyUntil. Please try again then."
            opensAt != null -> "The kitchen is closed right now. It opens at $opensAt."
            else -> e.message?.takeIf { it.isNotBlank() } ?: "The kitchen isn't taking orders right now."
        }
    }

    private fun km(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.1f", value)
}
