package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.UpdateKitchenAvailabilityRequestDto
import com.tab5a.mobile.core.network.VendorAvailabilityApi
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.network.VendorOrdersApi

open class VendorOrdersRepository(
    private val ordersApi: VendorOrdersApi,
    private val availabilityApi: VendorAvailabilityApi
) {
    open suspend fun getActiveOrders(): List<VendorOrderDto> = ordersApi.getActiveOrders()

    open suspend fun getAvailability(): VendorKitchenAvailabilityDto = availabilityApi.getAvailability()

    open suspend fun setAvailability(status: String, busyMinutes: Int? = null): VendorKitchenAvailabilityDto =
        availabilityApi.updateAvailability(UpdateKitchenAvailabilityRequestDto(status, busyMinutes))
}
