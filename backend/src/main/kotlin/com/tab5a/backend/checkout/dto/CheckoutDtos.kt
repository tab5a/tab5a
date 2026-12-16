package com.tab5a.backend.checkout.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class DeliveryDetailsRequest(
    @field:NotBlank(message = "Phone number is required")
    @field:Pattern(
        regexp = "^\\+20(10|11|12|15)\\d{8}$",
        message = "Phone must be a valid Egyptian mobile number (+20xxxxxxxxxx)"
    )
    val phone: String,

    @field:NotBlank(message = "Delivery address is required")
    @field:Size(max = 500, message = "Address must be at most 500 characters")
    val address: String,

    @field:Size(max = 200, message = "Building/floor must be at most 200 characters")
    val buildingFloor: String? = null,

    @field:Size(max = 1000, message = "Notes must be at most 1000 characters")
    val notes: String? = null
)

data class DeliveryDetailsResponse(
    val orderId: Long,
    val deliveryFee: BigDecimal,
    val estimatedDeliveryMinutes: Int,
    val subtotal: BigDecimal,
    val total: BigDecimal
)

data class PaymentMethodOptionDto(
    val id: String,
    val label: String,
    val description: String,
    val icon: String?,
    val isDigital: Boolean
)

data class PaymentMethodsResponse(
    val methods: List<PaymentMethodOptionDto>,
    val defaultMethodId: String
)

data class SelectPaymentMethodRequest(
    @field:NotBlank(message = "Payment method is required")
    val paymentMethodId: String
)

data class SelectPaymentMethodResponse(
    val paymentMethodId: String,
    val redirectUrl: String? = null,
    val orderId: Long
)

data class ProcessSimulatedPaymentRequest(
    @field:NotBlank(message = "Outcome is required (SUCCESS or FAIL)")
    val outcome: String
)

data class ProcessSimulatedPaymentResponse(
    val orderId: Long,
    val status: String,
    val gatewayReference: String?,
    val message: String
)

data class CheckoutOrderResponse(
    val id: Long,
    val status: String,
    val subtotal: BigDecimal,
    val deliveryFee: BigDecimal,
    val total: BigDecimal,
    val paymentMethodId: String,
    val deliveryDetails: DeliveryDetailsRequest,
    val createdAt: String
)
