package com.tab5a.backend.discovery.dto

import java.math.BigDecimal

/**
 * Delivery quote for one kitchen and one customer location.
 *
 * - No customer location, or a kitchen without coordinates: [distanceKm], [fee] and the ETA are null,
 *   and the app shows "Delivery from [baseFee] EGP".
 * - [outOfRange]: the customer is beyond the kitchen's maximum delivery distance; [fee] and the ETA are null.
 */
data class DeliveryQuoteResponse(
    val locationProvided: Boolean,
    val outOfRange: Boolean,
    val distanceKm: BigDecimal?,
    val fee: BigDecimal?,
    val baseFee: BigDecimal,
    val etaMinMinutes: Int?,
    val etaMaxMinutes: Int?
)
