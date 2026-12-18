package com.tab5a.mobile.core.network

import retrofit2.http.Body
import retrofit2.http.HTTP
import retrofit2.http.PUT

data class DeviceTokenRequestDto(val token: String)

/** ORD-06: this phone's FCM token, so the backend can push order updates to it. */
interface DeviceTokenApi {
    @PUT("/api/users/me/device-token")
    suspend fun register(@Body request: DeviceTokenRequestDto)

    @HTTP(method = "DELETE", path = "/api/users/me/device-token", hasBody = true)
    suspend fun unregister(@Body request: DeviceTokenRequestDto)
}
