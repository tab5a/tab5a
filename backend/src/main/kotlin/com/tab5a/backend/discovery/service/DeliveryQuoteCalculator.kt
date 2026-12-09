package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.DeliveryQuoteResponse
import com.tab5a.backend.discovery.model.Kitchen
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Quotes delivery fee and ETA from straight-line distance, without any maps API:
 *
 * - distance = haversine distance × [ROAD_FACTOR], rounded to 1 decimal
 * - fee = base fee + fee per km × distance, rounded up to a whole EGP
 * - ETA = prep time + [MINUTES_PER_KM] per km, shown as a [ETA_WINDOW_MINUTES]-minute window
 */
@Component
class DeliveryQuoteCalculator {

    fun quote(kitchen: Kitchen, customerLat: Double?, customerLng: Double?): DeliveryQuoteResponse {
        val baseFee = kitchen.baseDeliveryFee.setScale(2, RoundingMode.HALF_UP)
        val locationProvided = customerLat != null && customerLng != null
        val kitchenLat = kitchen.latitude
        val kitchenLng = kitchen.longitude

        if (!locationProvided || kitchenLat == null || kitchenLng == null) {
            return DeliveryQuoteResponse(
                locationProvided = locationProvided,
                outOfRange = false,
                distanceKm = null,
                fee = null,
                baseFee = baseFee,
                etaMinMinutes = null,
                etaMaxMinutes = null
            )
        }

        val straightKm = haversineKm(kitchenLat.toDouble(), kitchenLng.toDouble(), customerLat!!, customerLng!!)
        val distanceKm = BigDecimal(straightKm * ROAD_FACTOR).setScale(1, RoundingMode.HALF_UP)

        if (distanceKm > kitchen.maxDeliveryKm) {
            return DeliveryQuoteResponse(
                locationProvided = true,
                outOfRange = true,
                distanceKm = distanceKm,
                fee = null,
                baseFee = baseFee,
                etaMinMinutes = null,
                etaMaxMinutes = null
            )
        }

        val fee = (kitchen.baseDeliveryFee + kitchen.deliveryFeePerKm * distanceKm)
            .setScale(0, RoundingMode.CEILING)
            .setScale(2)
        val etaMin = kitchen.prepTimeMinutes + ceil(distanceKm.toDouble() * MINUTES_PER_KM).toInt()

        return DeliveryQuoteResponse(
            locationProvided = true,
            outOfRange = false,
            distanceKm = distanceKm,
            fee = fee,
            baseFee = baseFee,
            etaMinMinutes = etaMin,
            etaMaxMinutes = etaMin + ETA_WINDOW_MINUTES
        )
    }

    private fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(a))
    }

    companion object {
        const val EARTH_RADIUS_KM = 6371.0
        const val ROAD_FACTOR = 1.3
        const val MINUTES_PER_KM = 3.0
        const val ETA_WINDOW_MINUTES = 10
    }
}
