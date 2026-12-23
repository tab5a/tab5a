package com.tab5a.mobile.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** One card in the vendor's live order queue (ORD-02). Times are UTC ISO strings. */
data class VendorOrderDto(
    val id: Long,
    val status: String,                 // PLACED | PREPARING | READY | OUT_FOR_DELIVERY (or final ones for /{id})
    val sentToKitchenAt: String? = null,
    val acceptDeadline: String? = null,
    val promisedAt: String? = null,
    val items: List<VendorOrderItemDto> = emptyList(),
    val notes: String? = null,
    val fulfillmentType: String = "DELIVERY",
    val address: String = "",
    val buildingFloor: String? = null,
    val distanceKm: Double? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val paymentMethodId: String = "",
    val paymentStatus: String = "PENDING",
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val total: Double = 0.0,
    /** Cash to collect at the door; null when it's paid online. */
    val collectAmount: Double? = null,
    /** The kitchen's usual prep time, pre-filled in the Accept sheet (ORD-03). */
    val defaultPrepTimeMinutes: Int? = null,
    val orderNumber: String? = null,
    val placedAt: String? = null,
    val acceptedAt: String? = null,
    val deliveredAt: String? = null,
    val reasonCode: String? = null,
    val reasonNote: String? = null,
    val cancelledBy: String? = null,
    val rating: Double? = null
)

data class AcceptOrderRequestDto(val prepTimeMinutes: Int)

/** Reject (ORD-03), refused and cancel (ORD-04). */
data class OrderReasonRequestDto(val reasonCode: String, val note: String? = null)

data class ExtendEtaRequestDto(val extraMinutes: Int)

data class VendorOrderItemDto(
    val name: String,
    val quantity: Int,
    val optionsText: String? = null,
    val allergens: List<String> = emptyList(),
    val unitPrice: Double? = null,
    val totalPrice: Double? = null,
    val isOffer: Boolean = false
)

data class VendorOrderSummaryDto(
    val activeCount: Long = 0,
    val needsConfirmationCount: Long = 0,
    val preparingCount: Long = 0,
    val pastCount: Long = 0,
    val completedCount: Long = 0,
    val averageRating: Double? = null,
    val ratingCount: Int = 0,
    val prepSpeedPercent: Int? = null,
    val onTimeSampleSize: Long = 0,
    val avgAcceptSeconds: Long? = null,
    val kitchenArea: String? = null
)

data class VendorPastOrdersPageDto(
    val orders: List<VendorOrderDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val hasNext: Boolean = false,
    val totalElements: Long = 0,
    val completedCount: Long = 0,
    val averageRating: Double? = null,
    val ratingCount: Int = 0
)

interface VendorOrdersApi {
    @GET("/api/vendor/orders/active")
    suspend fun getActiveOrders(): List<VendorOrderDto>

    @GET("/api/vendor/orders/summary")
    suspend fun getOrderSummary(): VendorOrderSummaryDto

    @GET("/api/vendor/orders/past")
    suspend fun getPastOrders(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("search") search: String? = null,
        @Query("filter") filter: String = "ALL"
    ): VendorPastOrdersPageDto

    @GET("/api/vendor/orders/{orderId}")
    suspend fun getOrder(@Path("orderId") orderId: Long): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/accept")
    suspend fun accept(@Path("orderId") orderId: Long, @Body request: AcceptOrderRequestDto): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/reject")
    suspend fun reject(@Path("orderId") orderId: Long, @Body request: OrderReasonRequestDto): VendorOrderDto

    // ORD-04: moving an accepted order along

    @POST("/api/vendor/orders/{orderId}/ready")
    suspend fun markReady(@Path("orderId") orderId: Long): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/out-for-delivery")
    suspend fun markOutForDelivery(@Path("orderId") orderId: Long): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/delivered")
    suspend fun markDelivered(@Path("orderId") orderId: Long): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/refused")
    suspend fun markRefused(@Path("orderId") orderId: Long, @Body request: OrderReasonRequestDto): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/cancel")
    suspend fun cancel(@Path("orderId") orderId: Long, @Body request: OrderReasonRequestDto): VendorOrderDto

    @POST("/api/vendor/orders/{orderId}/extend-eta")
    suspend fun extendEta(@Path("orderId") orderId: Long, @Body request: ExtendEtaRequestDto): VendorOrderDto
}

/** The vendor's Open / Busy / Closed switch (ORD-01). */
data class VendorKitchenAvailabilityDto(
    val chosenStatus: String,           // OPEN | BUSY | CLOSED (what the vendor picked)
    val effectiveStatus: String,        // what customers see right now
    val closedReason: String? = null,   // CLOSED_BY_VENDOR | OUTSIDE_HOURS
    val busyUntil: String? = null,
    val opensAt: String? = null,        // "HH:mm", Cairo time
    val closesAt: String? = null
)

data class UpdateKitchenAvailabilityRequestDto(
    val status: String,
    val busyMinutes: Int? = null
)

interface VendorAvailabilityApi {
    @GET("/api/vendor/kitchen/availability")
    suspend fun getAvailability(): VendorKitchenAvailabilityDto

    @PATCH("/api/vendor/kitchen/availability")
    suspend fun updateAvailability(@Body request: UpdateKitchenAvailabilityRequestDto): VendorKitchenAvailabilityDto
}
