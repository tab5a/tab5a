package com.tab5a.mobile.core.network

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertThrows
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException

class AuthInterceptorTest {

    @Test
    fun `public endpoint passes without Firebase user`() {
        val firebaseAuth = mockk<FirebaseAuth> {
            every { currentUser } returns null
        }
        val interceptor = AuthInterceptor(firebaseAuth)
        val request = Request.Builder()
            .url("http://localhost:8080/api/recipes")
            .get()
            .build()
        val chain = mockk<Interceptor.Chain>()
        val response = mockk<Response>(relaxed = true)

        every { chain.request() } returns request
        every { chain.proceed(request) } returns response

        assert(interceptor.intercept(chain) === response)
        verify(exactly = 1) { chain.proceed(request) }
        verify(exactly = 0) { firebaseAuth.currentUser }
    }

    @Test
    fun `protected endpoint rejects signed-out user`() {
        val firebaseAuth = mockk<FirebaseAuth> {
            every { currentUser } returns null
        }
        val interceptor = AuthInterceptor(firebaseAuth)
        val request = Request.Builder()
            .url("http://localhost:8080/api/admin/users")
            .get()
            .build()
        val chain = mockk<Interceptor.Chain>()

        every { chain.request() } returns request

        assertThrows(IOException::class.java) {
            interceptor.intercept(chain)
        }
        verify(exactly = 0) { chain.proceed(any()) }
    }

    @Test
    fun `protected endpoint refreshes Firebase token once after unauthorized response`() {
        val user = mockk<FirebaseUser>()
        val auth = mockk<FirebaseAuth> {
            every { currentUser } returns user
        }
        val interceptor = AuthInterceptor(auth) { _, forceRefresh ->
            if (forceRefresh) "refreshed-token" else "stale-token"
        }
        val request = Request.Builder()
            .url("http://localhost:8080/api/auth/sync")
            .post("{}".toRequestBody())
            .build()
        val firstRequest = request.newBuilder().header("Authorization", "Bearer stale-token").build()
        val refreshedRequest = request.newBuilder().header("Authorization", "Bearer refreshed-token").build()
        val unauthorized = response(401, firstRequest)
        val success = response(200, refreshedRequest)
        val chain = mockk<Interceptor.Chain>()

        every { chain.request() } returns request
        every { chain.proceed(match { it.header("Authorization") == "Bearer stale-token" }) } returns unauthorized
        every { chain.proceed(match { it.header("Authorization") == "Bearer refreshed-token" }) } returns success

        assertSame(success, interceptor.intercept(chain))
        verify(exactly = 1) { chain.proceed(match { it.header("Authorization") == "Bearer stale-token" }) }
        verify(exactly = 1) { chain.proceed(match { it.header("Authorization") == "Bearer refreshed-token" }) }
    }

    private fun response(code: Int, request: Request) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code == 401) "Unauthorized" else "OK")
        .body("".toResponseBody())
        .build()
}
