package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

data class VendorNotificationDto(
    val id: Long,
    val type: String,
    val title: String,
    val message: String,
    val createdAt: String,
    val readAt: String? = null
)

data class VendorNotificationPageDto(
    val content: List<VendorNotificationDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

interface VendorNotificationsApi {
    @GET("/api/vendor/notifications")
    suspend fun listNotifications(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): Response<VendorNotificationPageDto>
}
