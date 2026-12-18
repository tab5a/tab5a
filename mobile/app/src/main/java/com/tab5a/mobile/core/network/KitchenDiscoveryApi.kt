package com.tab5a.mobile.core.network

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query


/**
 * ORD-01 (TAB-311): whether a kitchen takes orders right now. [status] is OPEN, BUSY or CLOSED;
 * [opensAt] is Cairo "HH:mm" when closed by its hours, [busyUntil] an ISO instant when busy.
 */
data class KitchenAvailabilityDto(
    @SerializedName("status") val status: String = "OPEN",
    @SerializedName("closedReason") val closedReason: String? = null,
    @SerializedName("opensAt") val opensAt: String? = null,
    @SerializedName("busyUntil") val busyUntil: String? = null
)

data class PopularKitchenDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("neighborhoodArea") val neighborhoodArea: String,
    @SerializedName("primaryCategory") val primaryCategory: String,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("rating") val rating: Double,
    @SerializedName("ratingCount") val ratingCount: Int,
    @SerializedName("followerCount") val followerCount: Int,
    @SerializedName("availability") val availability: KitchenAvailabilityDto? = null
)

data class PopularKitchensPageResponse(
    @SerializedName("content") val content: List<PopularKitchenDto>,
    @SerializedName("page") val page: Int,
    @SerializedName("size") val size: Int,
    @SerializedName("totalElements") val totalElements: Long,
    @SerializedName("totalPages") val totalPages: Int,
    @SerializedName("hasNext") val hasNext: Boolean
)

data class DeliveryQuoteDto(
    @SerializedName("locationProvided") val locationProvided: Boolean,
    @SerializedName("outOfRange") val outOfRange: Boolean,
    @SerializedName("distanceKm") val distanceKm: Double? = null,
    @SerializedName("fee") val fee: Double? = null,
    @SerializedName("baseFee") val baseFee: Double,
    @SerializedName("etaMinMinutes") val etaMinMinutes: Int? = null,
    @SerializedName("etaMaxMinutes") val etaMaxMinutes: Int? = null
)

data class KitchenDetailsDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("phoneNumber") val phoneNumber: String,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("neighborhoodArea") val neighborhoodArea: String,
    @SerializedName("primaryCategory") val primaryCategory: String,
    @SerializedName("rating") val rating: Double,
    @SerializedName("ratingCount") val ratingCount: Int,
    @SerializedName("followerCount") val followerCount: Int,
    @SerializedName("dishCount") val dishCount: Long,
    @SerializedName("delivery") val delivery: DeliveryQuoteDto,
    @SerializedName("availability") val availability: KitchenAvailabilityDto? = null,
    @SerializedName("ownerUserId") val ownerUserId: Long? = null,
    @SerializedName("followStatusByMe") val followStatusByMe: String? = null
)

/** Kitchen menu (KIT-02 / TAB-181): ordered sections of dishes. */
data class KitchenMenuDto(
    val kitchenId: Long,
    val sections: List<MenuSectionDto> = emptyList()
)

data class MenuSectionDto(
    val key: String,
    val title: String,
    val items: List<CustomerMenuItemDto> = emptyList()
)

data class CustomerMenuItemDto(
    val id: Long,
    val name: String,
    val description: String = "",
    val imageUrl: String? = null,
    val price: Double,
    val offerPrice: Double? = null,
    val offerEndsAt: String? = null,
    val isSoldOut: Boolean = false,
    val maxQuantityPerOrder: Int? = null,
    val dailyBatchLimit: Int? = null,
    val portionsOrderedToday: Int = 0,
    val remainingDailyPortions: Int? = null,
    val allergens: List<String> = emptyList(),
    val hasOptions: Boolean = false,
    val optionGroups: List<MenuOptionGroupDto> = emptyList()
)

data class MenuOptionGroupDto(
    val id: Long,
    val name: String,
    val isRequired: Boolean,
    val minSelect: Int,
    val maxSelect: Int,
    val options: List<MenuOptionDto> = emptyList()
)

data class MenuOptionDto(
    val id: Long,
    val name: String,
    val extraPrice: Double
)

interface KitchenDiscoveryApi {
    @GET("/api/kitchens/popular")
    suspend fun getPopularKitchens(
        @Query("category") category: String? = null,
        @Query("query") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PopularKitchensPageResponse

    @GET("/api/kitchens/{id}")
    suspend fun getKitchenDetails(
        @Path("id") kitchenId: Long,
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null
    ): KitchenDetailsDto

    @GET("/api/kitchens/{id}/menu")
    suspend fun getKitchenMenu(@Path("id") kitchenId: Long): KitchenMenuDto
}
