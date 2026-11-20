package com.tab5a.mobile.core.network

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Attaches the Firebase ID Token as a Bearer token to protected API requests.
 */
class AuthInterceptor(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        if (isPublicRequest(originalRequest.url.encodedPath, originalRequest.method)) {
            return chain.proceed(originalRequest)
        }

        val user = firebaseAuth.currentUser
            ?: throw IOException("Authentication required: please sign in again")

        val idToken = try {
            Tasks.await(user.getIdToken(false)).token
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Unable to retrieve Firebase authentication token", exception)
        } catch (exception: Exception) {
            throw IOException("Unable to retrieve Firebase authentication token", exception)
        }

        if (idToken.isNullOrBlank()) {
            throw IOException("Unable to retrieve Firebase authentication token")
        }

        val authenticatedRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer $idToken")
            .build()

        return chain.proceed(authenticatedRequest)
    }

    private fun isPublicRequest(path: String, method: String): Boolean {
        if (path == "/actuator/health" || path == "/actuator/info") return true
        if (method == "OPTIONS") return true
        if (method == "GET" && (path.startsWith("/api/recipes") || path.startsWith("/api/kitchens"))) return true
        return false
    }
}
