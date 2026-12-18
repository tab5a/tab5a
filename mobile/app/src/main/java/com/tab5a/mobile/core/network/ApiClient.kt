package com.tab5a.mobile.core.network

import android.util.Log
import com.tab5a.mobile.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit API Client instance
 */
object ApiClient {
    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d("OkHttp", message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    internal val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor())
        .addNetworkInterceptor(loggingInterceptor)
        .build()

    // Configured via mobile/local.properties (BASE_URL), falling back to http://10.0.2.2:8080/ for emulator
    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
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

    val profileApi: ProfileApi =
        retrofit.create(ProfileApi::class.java)

    val followApi: FollowApi =
        retrofit.create(FollowApi::class.java)

    val vendorEarningsApi: VendorEarningsApi =
        retrofit.create(VendorEarningsApi::class.java)

    val communityApi: CommunityApi =
        retrofit.create(CommunityApi::class.java)

    val vendorOrdersApi: VendorOrdersApi =
        retrofit.create(VendorOrdersApi::class.java)

    val vendorAvailabilityApi: VendorAvailabilityApi =
        retrofit.create(VendorAvailabilityApi::class.java)

    val customerOrdersApi: CustomerOrdersApi =
        retrofit.create(CustomerOrdersApi::class.java)

    val deviceTokenApi: DeviceTokenApi =
        retrofit.create(DeviceTokenApi::class.java)

    val vendorDonationsApi: VendorDonationsApi =
        retrofit.create(VendorDonationsApi::class.java)
}
