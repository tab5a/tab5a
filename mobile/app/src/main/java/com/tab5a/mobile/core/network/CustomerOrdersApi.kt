package com.tab5a.mobile.core.network

import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** One row of the customer's Orders tab (ORD-05). Times are UTC ISO strings. */
data class CustomerOrderSummaryDto(
    val id: Long,
    val kitchenName: String = "",
    val status: String,
    val active: Boolean = false,
    val paymentMethodId: String = "",
    val paymentStatus: String = "PENDING",
    val total: Double = 0.0,
    val itemCount: Int = 0,
    val placedAt: String? = null,
    val promisedAt: String? = null
)

data class CustomerOrderPageDto(
    val items: List<CustomerOrderSummaryDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val hasMore: Boolean = false
)

/** The tracking screen (ORD-05). */
data class CustomerOrderDetailDto(
    val id: Long,
    val status: String,
    val kitchenName: String = "",
    /** Only once the kitchen accepted the order. */
    val kitchenPhone: String? = null,
    val items: List<CustomerOrderItemDto> = emptyList(),
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val total: Double = 0.0,
    val paymentMethodId: String = "",
    val paymentStatus: String = "PENDING",
    val address: String = "",
    val buildingFloor: String? = null,
    val notes: String? = null,
    val placedAt: String? = null,
    /** The cancel countdown ends here. */
    val sentToKitchenAt: String? = null,
    val acceptedAt: String? = null,
    val promisedAt: String? = null,
    val deliveredAt: String? = null,
    val reasonCode: String? = null,
    val reasonNote: String? = null,
    val cancelledBy: String? = null,
    val history: List<OrderStatusStepDto> = emptyList(),
    /** The server's clock when this was sent; the countdown uses it instead of the phone's clock. */
    val serverTime: String? = null
)

data class CustomerOrderItemDto(
    val name: String,
    val quantity: Int,
    val optionsText: String? = null,
    val totalPrice: Double = 0.0
)

data class OrderStatusStepDto(val status: String, val at: String)

interface CustomerOrdersApi {
    @GET("/api/orders")
    suspend fun listOrders(@Query("page") page: Int, @Query("size") size: Int): CustomerOrderPageDto

    @GET("/api/orders/{orderId}")
    suspend fun getOrder(@Path("orderId") orderId: Long): CustomerOrderDetailDto

    @POST("/api/orders/{orderId}/cancel")
    suspend fun cancel(@Path("orderId") orderId: Long): CustomerOrderDetailDto
}
