package com.tab5a.mobile.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Checkout flow APIs (CART-02 / TAB-186, CART-03 / TAB-187).
 */
data class DeliveryDetailsRequestDto(
    val phone: String,           // Egyptian format: 010xxxxxxxx or +20xxxxxxxxxx
    val address: String,         // Selected/GPS delivery address
    val buildingFloor: String?,  // Optional: building, floor, apartment
    val notes: String? = null,   // Optional special instructions
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val fulfillmentType: String = "DELIVERY"
)

data class DeliveryDetailsResponseDto(
    val orderId: Long,
    val deliveryFee: Double,
    val estimatedDeliveryMinutes: Int,
    val subtotal: Double,
    val total: Double
)

data class PaymentMethodDto(
    val id: String,              // "cod" | "instapay" | "vf"
    val label: String,           // Display name
    val description: String,     // Brief description
    val icon: String?,           // Icon identifier
    val isDigital: Boolean       // True for InstaPay/VF, false for COD
)

data class SavedPaymentMethodDto(
    val id: Long,
    val methodId: String,
    val displayLabel: String,
    val isVerified: Boolean
)

data class PaymentMethodsResponseDto(
    val methods: List<PaymentMethodDto>,
    val defaultMethodId: String,
    val savedMethods: List<SavedPaymentMethodDto> = emptyList()
)

data class SelectPaymentMethodRequestDto(
    val paymentMethodId: String
)

data class SelectPaymentMethodResponseDto(
    val paymentMethodId: String,
    val redirectUrl: String? = null,  // Non-null for digital payments
    val clientSecret: String? = null,
    val orderId: Long
)

data class ProcessSimulatedPaymentRequestDto(
    val outcome: String
)

data class ProcessSimulatedPaymentResponseDto(
    val orderId: Long,
    val status: String,
    val gatewayReference: String? = null,
    val message: String
)

/**
 * Order statuses from the backend (CART-05). PENDING = checkout not finished. Once paid (or cash chosen) the
 * order is PLACED and moves on from there; how it was paid is a separate payment status.
 */
object OrderStatuses {
    const val PENDING = "PENDING"
    const val PLACED = "PLACED"

    private val PLACED_OR_LATER = setOf(PLACED, "PREPARING", "READY", "OUT_FOR_DELIVERY", "DELIVERED")

    /** True once checkout went through: the kitchen has the order (it may already have accepted it). */
    fun isPlaced(status: String?): Boolean = status?.uppercase() in PLACED_OR_LATER
}

data class CheckoutOrderDto(
    val id: Long,
    val status: String,          // see OrderStatuses
    val subtotal: Double,
    val deliveryFee: Double,
    val total: Double,
    val paymentMethodId: String,
    val deliveryDetails: DeliveryDetailsRequestDto,
    val createdAt: String
)

data class SavedAddressDto(
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

interface CheckoutApi {
    // CART-02: Delivery Details & Saved Addresses
    @GET("/api/checkout/saved-addresses")
    suspend fun getSavedAddresses(): List<SavedAddressDto>

    @POST("/api/checkout/delivery-details")
    suspend fun submitDeliveryDetails(@Body request: DeliveryDetailsRequestDto): DeliveryDetailsResponseDto

    // CART-03: Payment Methods
    @GET("/api/checkout/payment-methods")
    suspend fun getPaymentMethods(): PaymentMethodsResponseDto

    @POST("/api/checkout/select-payment")
    suspend fun selectPaymentMethod(@Body request: SelectPaymentMethodRequestDto): SelectPaymentMethodResponseDto

    // Optional: Get order summary after payment
    @GET("/api/checkout/order/{orderId}")
    suspend fun getOrder(@Path("orderId") orderId: Long): CheckoutOrderDto

    // CART-03: Simulated payment gateway callback (SUCCESS | FAIL)
    @POST("/api/orders/{orderId}/payment")
    suspend fun processSimulatedPayment(
        @Path("orderId") orderId: Long,
        @Body request: ProcessSimulatedPaymentRequestDto
    ): ProcessSimulatedPaymentResponseDto
}
