package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AuthApi
import com.tab5a.mobile.core.network.AuthSyncRequest
import com.tab5a.mobile.core.network.AuthSyncResponse

// auth-06: talks to the backend about the signed-in user
class AuthRepository(
    private val authApi: AuthApi
) {
    // creates the user record on first login, returns the existing one afterwards
    suspend fun syncUser(idToken: String, name: String?): AuthSyncResponse {
        return authApi.syncUser(
            authorization = "Bearer $idToken",
            request = AuthSyncRequest(name = name?.trim()?.takeIf { it.isNotEmpty() })
        )
    }
}
