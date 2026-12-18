package com.tab5a.mobile.core.network

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Retrofit API Client instance
 */
object ApiClient {
    // 10.0.2.2 points to host machine localhost:8080 from the Android emulator
private const val BASE_URL = "http://10.0.2.2:8080"
    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d("OkHttp", message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor())
        .addNetworkInterceptor(loggingInterceptor)
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val authApi: AuthApi = retrofit.create(AuthApi::class.java)

    val vendorMenuApi: VendorMenuApi = retrofit.create(VendorMenuApi::class.java)

    val vendorAnalyticsApi: VendorAnalyticsApi = retrofit.create(VendorAnalyticsApi::class.java)

    val customerComplaintsApi: CustomerComplaintsApi = retrofit.create(CustomerComplaintsApi::class.java)

    val kitchenReviewsApi: KitchenReviewsApi = retrofit.create(KitchenReviewsApi::class.java)

    val vendorSupportApi: VendorSupportApi = retrofit.create(VendorSupportApi::class.java)

    val vendorOnboardingApi: VendorOnboardingApi = retrofit.create(VendorOnboardingApi::class.java)

    val adminVendorApplicationsApi: AdminVendorApplicationsApi =
        retrofit.create(AdminVendorApplicationsApi::class.java)

    val cartApi: CartApi = retrofit.create(CartApi::class.java)

    val adminIdentityApi: AdminIdentityApi =
        retrofit.create(AdminIdentityApi::class.java)

    val adminUsersApi: AdminUsersApi =
        retrofit.create(AdminUsersApi::class.java)

    val adminMenuModerationApi: AdminMenuModerationApi =
        retrofit.create(AdminMenuModerationApi::class.java)

    val vendorNotificationsApi: VendorNotificationsApi =
        retrofit.create(VendorNotificationsApi::class.java)

    val kitchenDiscoveryApi: KitchenDiscoveryApi =
        retrofit.create(KitchenDiscoveryApi::class.java)

    val checkoutApi: CheckoutApi =
        retrofit.create(CheckoutApi::class.java)

    val vendorKitchenSettingsApi: VendorKitchenSettingsApi =
        retrofit.create(VendorKitchenSettingsApi::class.java)
}
