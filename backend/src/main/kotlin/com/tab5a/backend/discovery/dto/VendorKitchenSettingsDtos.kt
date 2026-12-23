package com.tab5a.backend.discovery.dto

import com.tab5a.backend.discovery.model.PaymentMethod
import java.math.BigDecimal
import java.time.LocalTime

// kit-06: DTOs for GET and PUT /api/vendor/kitchen
data class VendorKitchenSettingsResponse(
    val id: Long,
    val name: String,
    val bio: String?,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val imageUrl: String?,
    val latitude: BigDecimal?,
    val longitude: BigDecimal?,
    val baseDeliveryFee: BigDecimal,
    val deliveryFeePerKm: BigDecimal,
    val maxDeliveryKm: BigDecimal,
    val prepTimeMinutes: Int,
    val opensAt: LocalTime?,
    val closesAt: LocalTime?,
    val acceptedPaymentMethods: Set<PaymentMethod> = setOf(PaymentMethod.CASH_ON_DELIVERY)
)

data class UpdateVendorKitchenSettingsRequest(
    val name: String,
    val bio: String? = null,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val imageUrl: String? = null,
    val latitude: BigDecimal? = null,
    val longitude: BigDecimal? = null,
    val baseDeliveryFee: BigDecimal,
    val deliveryFeePerKm: BigDecimal,
    val maxDeliveryKm: BigDecimal,
    val prepTimeMinutes: Int,
    val opensAt: LocalTime? = null,
    val closesAt: LocalTime? = null,
    val acceptedPaymentMethods: Set<PaymentMethod> = setOf(PaymentMethod.CASH_ON_DELIVERY)
)

data class UpdateKitchenHoursRequest(
    val opensAt: LocalTime? = null,
    val closesAt: LocalTime? = null
)
