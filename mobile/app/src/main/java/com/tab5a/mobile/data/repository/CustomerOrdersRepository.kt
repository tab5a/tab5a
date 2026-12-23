package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.core.network.CustomerOrderPageDto
import com.tab5a.mobile.core.network.CustomerOrdersApi

open class CustomerOrdersRepository(
    private val api: CustomerOrdersApi
) {
    open suspend fun listOrders(page: Int, size: Int): CustomerOrderPageDto = api.listOrders(page, size)

    open suspend fun getOrder(orderId: Long): CustomerOrderDetailDto = api.getOrder(orderId)

    /** `OrderActionException` with CANCEL_WINDOW_CLOSED once the kitchen has the order. */
    open suspend fun cancel(orderId: Long): CustomerOrderDetailDto = withErrorCode { api.cancel(orderId) }
}
