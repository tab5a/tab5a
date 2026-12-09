package com.tab5a.mobile.core.network

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Attaches the Firebase ID Token as a Bearer token to protected API requests.
 */
class AuthInterceptor(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val tokenProvider: (FirebaseUser, Boolean) -> String? = { user, forceRefresh ->
        Tasks.await(user.getIdToken(forceRefresh)).token
    }
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        if (isPublicRequest(originalRequest.url.encodedPath, originalRequest.method)) {
            return chain.proceed(originalRequest)
        }

        val user = firebaseAuth.currentUser
            ?: throw IOException("Authentication required: please sign in again")

        val idToken = try {
            tokenProvider(user, false)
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

        val response = chain.proceed(authenticatedRequest)
        if (response.code != 401) return response

        val refreshedIdToken = try {
            tokenProvider(user, true)
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            return response
        } catch (_: Exception) {
            return response
        }

        if (refreshedIdToken.isNullOrBlank() || refreshedIdToken == idToken) return response

        response.close()
        val refreshedRequest = originalRequest.newBuilder()
            .header("Authorization", "Bearer $refreshedIdToken")
            .build()
        return chain.proceed(refreshedRequest)
    }

    private fun isPublicRequest(path: String, method: String): Boolean {
        if (path == "/actuator/health" || path == "/actuator/info") return true
        if (method == "OPTIONS") return true
        if (method == "GET" && (path.startsWith("/api/recipes") || path.startsWith("/api/kitchens"))) return true
        return false
    }
}
