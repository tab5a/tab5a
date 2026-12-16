package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.VendorNotificationPageDto
import com.tab5a.mobile.core.network.VendorNotificationsApi

class VendorNotificationsRepository(private val api: VendorNotificationsApi) {
    suspend fun listNotifications(): VendorNotificationPageDto {
        val response = api.listNotifications()
        if (!response.isSuccessful) {
            val body = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
            val message = Regex("\"(?:message|error)\"\\s*:\\s*\"([^\"]+)\"")
                .find(body)?.groupValues?.getOrNull(1)
            throw IllegalStateException(message ?: "Could not load vendor notifications (HTTP ${response.code()}).")
        }
        return response.body() ?: throw IllegalStateException("The server returned an empty notification list.")
    }
}
