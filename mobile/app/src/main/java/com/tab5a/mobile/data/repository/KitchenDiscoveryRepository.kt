package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenDiscoveryApi
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.core.network.PopularKitchensPageResponse

open class KitchenDiscoveryRepository(
    private val kitchenDiscoveryApi: KitchenDiscoveryApi
) {
    open suspend fun getPopularKitchens(
        category: String? = null,
        query: String? = null,
        page: Int = 0,
        size: Int = 10
    ): PopularKitchensPageResponse {
        return kitchenDiscoveryApi.getPopularKitchens(
            category = category,
            query = query,
            page = page,
            size = size
        )
    }

    open suspend fun getKitchenDetails(
        kitchenId: Long,
        lat: Double? = null,
        lng: Double? = null
    ): KitchenDetailsDto {
        return kitchenDiscoveryApi.getKitchenDetails(kitchenId = kitchenId, lat = lat, lng = lng)
    }

    open suspend fun getKitchenMenu(kitchenId: Long): KitchenMenuDto {
        return kitchenDiscoveryApi.getKitchenMenu(kitchenId = kitchenId)
    }
}
