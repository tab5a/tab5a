package com.tab5a.backend.checkout.dto

import com.tab5a.backend.checkout.model.FulfillmentType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal

data class DeliveryDetailsRequest(
    @field:NotBlank(message = "Phone number is required")
    @field:Pattern(
        regexp = "^(01[0125]\\d{8}|\\+20(10|11|12|15)\\d{8})$",
        message = "Phone must be a valid 11-digit Egyptian number (010, 011, 012, or 015)"
    )
    val phone: String,

    @field:NotBlank(message = "Delivery address is required")
    @field:Size(max = 500, message = "Address must be at most 500 characters")
    val address: String,

    @field:Size(max = 200, message = "Building/floor must be at most 200 characters")
    val buildingFloor: String? = null,

    @field:Size(max = 1000, message = "Notes must be at most 1000 characters")
    val notes: String? = null,

    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val fulfillmentType: FulfillmentType = FulfillmentType.DELIVERY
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

data class SavedPaymentMethodDto(
    val id: Long,
    val methodId: String,
    val displayLabel: String,
    val isVerified: Boolean
)

data class PaymentMethodsResponse(
    val methods: List<PaymentMethodOptionDto>,
    val defaultMethodId: String,
    val savedMethods: List<SavedPaymentMethodDto> = emptyList()
)

data class SelectPaymentMethodRequest(
    @field:NotBlank(message = "Payment method is required")
    val paymentMethodId: String,
    val walletPhone: String? = null,
    val instapayAddress: String? = null,
    val savedMethodId: Long? = null
)

data class SelectPaymentMethodResponse(
    val paymentMethodId: String,
    val redirectUrl: String? = null,
    val clientSecret: String? = null,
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

data class SavedAddressResponse(
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)
