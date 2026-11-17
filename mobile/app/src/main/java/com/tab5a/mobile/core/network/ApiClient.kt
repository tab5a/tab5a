package com.tab5a.mobile.core.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Retrofit API Client instance
 */
object ApiClient {
    // 10.0.2.2 points to host machine localhost:8080 from the Android emulator
    private const val BASE_URL = "http://10.0.2.2:8080"

    val authApi: AuthApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AuthApi::class.java)
}
