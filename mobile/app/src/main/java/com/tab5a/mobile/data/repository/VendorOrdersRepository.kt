package com.tab5a.mobile.data.repository

import com.google.gson.JsonParser
import com.tab5a.mobile.core.network.AcceptOrderRequestDto
import com.tab5a.mobile.core.network.ExtendEtaRequestDto
import com.tab5a.mobile.core.network.OrderReasonRequestDto
import com.tab5a.mobile.core.network.UpdateKitchenAvailabilityRequestDto
import com.tab5a.mobile.core.network.VendorAvailabilityApi
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.network.VendorOrdersApi
import retrofit2.HttpException

/** The backend said no to an order action: [code] is its error code, e.g. ORDER_STATUS_CHANGED (ORD-03). */
class VendorOrderActionException(val code: String?, message: String) : RuntimeException(message)

open class VendorOrdersRepository(
    private val ordersApi: VendorOrdersApi,
    private val availabilityApi: VendorAvailabilityApi
) {
    open suspend fun getActiveOrders(): List<VendorOrderDto> = ordersApi.getActiveOrders()

    open suspend fun getAvailability(): VendorKitchenAvailabilityDto = availabilityApi.getAvailability()

    open suspend fun setAvailability(status: String, busyMinutes: Int? = null): VendorKitchenAvailabilityDto =
        availabilityApi.updateAvailability(UpdateKitchenAvailabilityRequestDto(status, busyMinutes))

    open suspend fun accept(orderId: Long, prepTimeMinutes: Int): VendorOrderDto =
        withErrorCode { ordersApi.accept(orderId, AcceptOrderRequestDto(prepTimeMinutes)) }

    open suspend fun reject(orderId: Long, reasonCode: String, note: String?): VendorOrderDto =
        withErrorCode { ordersApi.reject(orderId, OrderReasonRequestDto(reasonCode, note)) }

    open suspend fun markReady(orderId: Long): VendorOrderDto = withErrorCode { ordersApi.markReady(orderId) }

    open suspend fun markOutForDelivery(orderId: Long): VendorOrderDto =
        withErrorCode { ordersApi.markOutForDelivery(orderId) }

    open suspend fun markDelivered(orderId: Long): VendorOrderDto = withErrorCode { ordersApi.markDelivered(orderId) }

    open suspend fun markRefused(orderId: Long, reasonCode: String, note: String?): VendorOrderDto =
        withErrorCode { ordersApi.markRefused(orderId, OrderReasonRequestDto(reasonCode, note)) }

    open suspend fun cancel(orderId: Long, reasonCode: String, note: String?): VendorOrderDto =
        withErrorCode { ordersApi.cancel(orderId, OrderReasonRequestDto(reasonCode, note)) }

    open suspend fun extendEta(orderId: Long, extraMinutes: Int): VendorOrderDto =
        withErrorCode { ordersApi.extendEta(orderId, ExtendEtaRequestDto(extraMinutes)) }

    private suspend fun <T> withErrorCode(call: suspend () -> T): T = try {
        call()
    } catch (e: HttpException) {
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val json = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
        val code = json?.get("code")?.takeIf { it.isJsonPrimitive }?.asString
        val message = json?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
        throw VendorOrderActionException(code, message ?: "Something went wrong. Please try again.")
    }
}
