package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.KitchenDiscoveryApi
import com.tab5a.mobile.core.network.PopularKitchenDto

open class KitchenDiscoveryRepository(
    private val kitchenDiscoveryApi: KitchenDiscoveryApi
) {
    open suspend fun getPopularKitchens(
        category: String? = null,
        query: String? = null,
        limit: Int = 50
    ): List<PopularKitchenDto> {
        return kitchenDiscoveryApi.getPopularKitchens(
            category = category,
            query = query,
            limit = limit
        )
    }
}
