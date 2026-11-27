package com.tab5a.mobile.core.network

import com.google.firebase.auth.FirebaseAuth
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertThrows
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
}
