package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AcceptOrderRequestDto
import com.tab5a.mobile.core.network.ExtendEtaRequestDto
import com.tab5a.mobile.core.network.OrderReasonRequestDto
import com.tab5a.mobile.core.network.UpdateKitchenAvailabilityRequestDto
import com.tab5a.mobile.core.network.VendorAvailabilityApi
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.network.VendorOrderSummaryDto
import com.tab5a.mobile.core.network.VendorOrdersApi
import com.tab5a.mobile.core.network.VendorPastOrdersPageDto


open class VendorOrdersRepository(
    private val ordersApi: VendorOrdersApi,
    private val availabilityApi: VendorAvailabilityApi
) {
    open suspend fun getActiveOrders(): List<VendorOrderDto> = ordersApi.getActiveOrders()

    open suspend fun getOrderSummary(): VendorOrderSummaryDto = ordersApi.getOrderSummary()

    open suspend fun getPastOrders(
        page: Int = 0,
        size: Int = 20,
        search: String? = null,
        filter: String = "ALL"
    ): VendorPastOrdersPageDto = ordersApi.getPastOrders(page, size, search?.takeIf { it.isNotBlank() }, filter)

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
}
