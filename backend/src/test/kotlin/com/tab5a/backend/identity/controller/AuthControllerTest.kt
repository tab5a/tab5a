package com.tab5a.backend.identity.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.service.UserSyncService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.FirebaseTokenFilter
import com.tab5a.backend.security.SecurityConfig
import io.mockk.every
import io.mockk.verify
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.web.server.ResponseStatusException

// acceptance tests for auth-06 (POST /api/auth/sync)
@WebMvcTest(controllers = [AuthController::class])
@Import(SecurityConfig::class)
class AuthControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var userSyncService: UserSyncService

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseTokenFilter: FirebaseTokenFilter

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseConfig: FirebaseConfig

    // what FirebaseTokenFilter puts in the context for a first-time Firebase user (no roles yet)
    private val unsyncedPrincipal = AuthenticatedUser(
        uid = "uid-1",
        email = "new@tab5a.com",
        emailVerified = false,
        name = null
    )

    private fun loggedInAsUnsyncedUser() =
        authentication(UsernamePasswordAuthenticationToken(unsyncedPrincipal, null, emptyList()))

    @BeforeEach
    fun setUp() {
        // forward request through the filter chain
        every { firebaseTokenFilter.doFilter(any(), any(), any()) } answers {
            val req = firstArg<ServletRequest>()
            val res = secondArg<ServletResponse>()
            val chain = thirdArg<FilterChain>()
            chain.doFilter(req, res)
        }
    }

    // 1. new user: 201 with the created record
    @Test
    fun `first login returns 201 with the created user`() {
        val user = User(id = 5L, firebaseUid = "uid-1", email = "new@tab5a.com", role = Role.CUSTOMER, name = "Nour Ahmed")
        every { userSyncService.sync(unsyncedPrincipal, "Nour Ahmed") } returns
            UserSyncService.SyncResult(user, created = true, emailVerified = false)

        mockMvc.perform(
            post("/api/auth/sync")
                .with(loggedInAsUnsyncedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name": "Nour Ahmed"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.userId").value(5))
            .andExpect(jsonPath("$.firebaseUid").value("uid-1"))
            .andExpect(jsonPath("$.name").value("Nour Ahmed"))
            .andExpect(jsonPath("$.email").value("new@tab5a.com"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.emailVerified").value(false))
    }

    // 2. returning user: 200
    @Test
    fun `repeated login returns 200`() {
        val user = User(id = 5L, firebaseUid = "uid-1", email = "new@tab5a.com", role = Role.CUSTOMER, name = "Nour Ahmed")
        every { userSyncService.sync(unsyncedPrincipal, "Nour Ahmed") } returns
            UserSyncService.SyncResult(user, created = false, emailVerified = true)

        mockMvc.perform(
            post("/api/auth/sync")
                .with(loggedInAsUnsyncedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name": "Nour Ahmed"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.emailVerified").value(true))
    }

    // 3. google login sends no body
    @Test
    fun `request without a body is accepted`() {
        val user = User(id = 6L, firebaseUid = "uid-1", email = "new@tab5a.com", role = Role.CUSTOMER, name = "Google User")
        every { userSyncService.sync(unsyncedPrincipal, null) } returns
            UserSyncService.SyncResult(user, created = true, emailVerified = true)

        mockMvc.perform(post("/api/auth/sync").with(loggedInAsUnsyncedUser()))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.name").value("Google User"))
    }

    // 4. name longer than 100 characters is rejected before the service runs
    @Test
    fun `name longer than 100 characters returns 400`() {
        mockMvc.perform(
            post("/api/auth/sync")
                .with(loggedInAsUnsyncedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name": "${"a".repeat(101)}"}""")
        )
            .andExpect(status().isBadRequest)

        verify(exactly = 0) { userSyncService.sync(any(), any()) }
    }

    // 5. service errors keep their status code
    @Test
    fun `email conflict returns 409`() {
        every { userSyncService.sync(unsyncedPrincipal, "Nour") } throws
            ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered")

        mockMvc.perform(
            post("/api/auth/sync")
                .with(loggedInAsUnsyncedUser())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name": "Nour"}""")
        )
            .andExpect(status().isConflict)
    }

    // 6. no login at all
    @Test
    fun `anonymous request returns 401`() {
        mockMvc.perform(
            post("/api/auth/sync")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name": "Nour"}""")
        )
            .andExpect(status().isUnauthorized)
    }
}
