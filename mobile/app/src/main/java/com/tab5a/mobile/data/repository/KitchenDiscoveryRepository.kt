package com.tab5a.mobile.data.repository

import com.google.gson.JsonSyntaxException
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenDiscoveryApi
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.core.network.PopularKitchensPageResponse
import retrofit2.HttpException

open class KitchenDiscoveryRepository(
    private val kitchenDiscoveryApi: KitchenDiscoveryApi
) {
    open suspend fun getPopularKitchens(
        category: String? = null,
        query: String? = null,
        page: Int = 0,
        size: Int = 10
    ): PopularKitchensPageResponse {
        return try {
            kitchenDiscoveryApi.getPopularKitchens(
                category = category,
                query = query,
                page = page,
                size = size
            )
        } catch (e: HttpException) {
            throw RuntimeException("Server error ${e.code()}: ${e.message()}")
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse kitchen response: ${e.message}. Expected PopularKitchensPageResponse object but got different JSON structure.")
        }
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
