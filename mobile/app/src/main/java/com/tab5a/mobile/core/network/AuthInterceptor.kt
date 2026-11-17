package com.tab5a.mobile.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches the Firebase ID Token as a Bearer token to requests
 * Assigned to: Jana / Esraa (AUTH-05 verification)
 */
class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        // TODO: Retrieve current Firebase ID token and add "Authorization: Bearer <token>"
        return chain.proceed(chain.request())
    }
}
