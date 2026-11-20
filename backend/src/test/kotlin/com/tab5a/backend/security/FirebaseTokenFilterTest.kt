package com.tab5a.backend.security

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseToken
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.*
import jakarta.servlet.FilterChain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional

class FirebaseTokenFilterTest {

    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var userRepository: UserRepository
    private lateinit var filterChain: FilterChain
    private lateinit var filter: FirebaseTokenFilter

    @BeforeEach
    fun setUp() {
        firebaseAuth = mockk()
        userRepository = mockk()
        filterChain = mockk(relaxed = true)
        filter = FirebaseTokenFilter(firebaseAuth, userRepository)
        SecurityContextHolder.clearContext()
    }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `should pass through without setting authentication when Authorization header is missing`() {
        val request = MockHttpServletRequest()
        val response = MockHttpServletResponse()

        filter.doFilter(request, response, filterChain)

        assertNull(SecurityContextHolder.getContext().authentication)
        verify(exactly = 1) { filterChain.doFilter(request, response) }
        verify { firebaseAuth wasNot Called }
    }

    @Test
    fun `should return 401 when Firebase token verification fails`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
        }
        val response = MockHttpServletResponse()
        val authException = mockk<FirebaseAuthException>(relaxed = true)

        every { firebaseAuth.verifyIdToken("invalid-token") } throws authException

        filter.doFilter(request, response, filterChain)

        assertEquals(401, response.status)
        assertNull(SecurityContextHolder.getContext().authentication)
        verify(exactly = 0) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should return 403 when user account is permanently banned`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-banned"
        }
        val bannedUser = User(
            id = 1L,
            firebaseUid = "uid-banned",
            email = "banned@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = true
        )

        every { firebaseAuth.verifyIdToken("valid-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-banned") } returns Optional.of(bannedUser)

        filter.doFilter(request, response, filterChain)

        assertEquals(403, response.status)
        assertTrue(response.contentAsString.contains("permanently banned"))
        verify(exactly = 0) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should return 403 when user account is temporarily locked`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-locked"
        }
        val lockedUser = User(
            id = 2L,
            firebaseUid = "uid-locked",
            email = "locked@tab5a.com",
            role = Role.CUSTOMER,
            lockUntil = Instant.now().plus(1, ChronoUnit.HOURS)
        )

        every { firebaseAuth.verifyIdToken("valid-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-locked") } returns Optional.of(lockedUser)

        filter.doFilter(request, response, filterChain)

        assertEquals(403, response.status)
        assertTrue(response.contentAsString.contains("temporarily locked"))
        verify(exactly = 0) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should authenticate existing active user with role authority`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-vendor"
            every { isEmailVerified } returns true
            every { name } returns "Chef Vendor"
        }
        val vendorUser = User(
            id = 3L,
            firebaseUid = "uid-vendor",
            email = "chef@tab5a.com",
            role = Role.VENDOR
        )

        every { firebaseAuth.verifyIdToken("valid-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-vendor") } returns Optional.of(vendorUser)

        filter.doFilter(request, response, filterChain)

        val auth = SecurityContextHolder.getContext().authentication
        assertNotNull(auth)
        val principal = auth.principal as AuthenticatedUser
        assertEquals("uid-vendor", principal.uid)
        assertEquals(3L, principal.userId)
        assertEquals(Role.VENDOR, principal.role)
        assertTrue(principal.emailVerified)
        assertTrue(auth.authorities.any { it.authority == "ROLE_VENDOR" })
        verify(exactly = 1) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should authenticate first-time Firebase user with empty authorities for sync`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer new-user-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-new"
            every { email } returns "new@tab5a.com"
            every { isEmailVerified } returns true
            every { name } returns "New User"
        }

        every { firebaseAuth.verifyIdToken("new-user-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-new") } returns Optional.empty()

        filter.doFilter(request, response, filterChain)

        val auth = SecurityContextHolder.getContext().authentication
        assertNotNull(auth)
        val principal = auth.principal as AuthenticatedUser
        assertEquals("uid-new", principal.uid)
        assertEquals("new@tab5a.com", principal.email)
        assertTrue(principal.emailVerified)
        assertEquals("New User", principal.name)
        assertNull(principal.userId)
        assertTrue(auth.authorities.isEmpty())
        verify(exactly = 1) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should return 401 when Authorization header is malformed`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Basic invalid-format")
        }
        val response = MockHttpServletResponse()

        filter.doFilter(request, response, filterChain)

        assertEquals(401, response.status)
        assertTrue(response.contentAsString.contains("Malformed Authorization header"))
        verify(exactly = 0) { filterChain.doFilter(request, response) }
        verify { firebaseAuth wasNot Called }
    }

    @Test
    fun `should return 403 when deleted account attempts normal endpoint`() {
        val request = MockHttpServletRequest("GET", "/api/users/me").apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-deleted"
        }
        val deletedUser = User(
            id = 4L,
            firebaseUid = "uid-deleted",
            email = "deleted@tab5a.com",
            role = Role.CUSTOMER,
            deletedAt = Instant.now()
        )

        every { firebaseAuth.verifyIdToken("valid-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-deleted") } returns Optional.of(deletedUser)

        filter.doFilter(request, response, filterChain)

        assertEquals(403, response.status)
        assertTrue(response.contentAsString.contains("Account has been deleted"))
        verify(exactly = 0) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should accept lowercase bearer prefix`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "bearer valid-token")
        }
        val response = MockHttpServletResponse()
        val decodedToken = mockk<FirebaseToken> {
            every { uid } returns "uid-vendor"
            every { isEmailVerified } returns true
            every { name } returns "Chef Vendor"
        }
        val vendorUser = User(id = 3L, firebaseUid = "uid-vendor", email = "chef@tab5a.com", role = Role.VENDOR)

        every { firebaseAuth.verifyIdToken("valid-token") } returns decodedToken
        every { userRepository.findByFirebaseUid("uid-vendor") } returns Optional.of(vendorUser)

        filter.doFilter(request, response, filterChain)

        assertEquals(200, response.status)
        assertNotNull(SecurityContextHolder.getContext().authentication)
        verify(exactly = 1) { filterChain.doFilter(request, response) }
    }

    @Test
    fun `should return 401 when bearer token is blank`() {
        val request = MockHttpServletRequest().apply {
            addHeader(HttpHeaders.AUTHORIZATION, "Bearer   ")
        }
        val response = MockHttpServletResponse()

        filter.doFilter(request, response, filterChain)

        assertEquals(401, response.status)
        assertTrue(response.contentAsString.contains("Missing Firebase ID token"))
        verify(exactly = 0) { filterChain.doFilter(request, response) }
        verify { firebaseAuth wasNot Called }
    }
}