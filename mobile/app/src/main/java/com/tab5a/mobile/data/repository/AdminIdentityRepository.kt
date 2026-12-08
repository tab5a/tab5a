package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AdminIdentityApi
import com.tab5a.mobile.core.network.AdminIdentityDto

class AdminIdentityRepository(private val api: AdminIdentityApi) {
    suspend fun getCurrentAdmin(): AdminIdentityDto = api.getCurrentAdmin()
}
