package com.tab5a.backend.identity.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.service.AdminUserService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.FirebaseTokenFilter
import com.tab5a.backend.security.SecurityConfig
import io.mockk.every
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
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.web.server.ResponseStatusException

// acceptance tests for auth-11 (admin user ban / unban)
@WebMvcTest(controllers = [AdminUserController::class])
@Import(SecurityConfig::class)
class AdminUserControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var adminUserService: AdminUserService

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseTokenFilter: FirebaseTokenFilter

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseConfig: FirebaseConfig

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

    // 1. admin can ban a user (200 ok)
    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `admin can ban a user successfully - 200 OK`() {
        val expectedResponse = UserResponse(
            id = 1L,
            firebaseUid = "uid_123",
            email = "target@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = true
        )
        every { adminUserService.setUserBanStatus(1L, true, any()) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
        .andExpect(status().isOk)
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.email").value("target@tab5a.com"))
        .andExpect(jsonPath("$.isBanned").value(true))
    }

    // 2. admin can unban a user (200 ok)
    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `admin can unban a user successfully - 200 OK`() {
        val expectedResponse = UserResponse(
            id = 1L,
            firebaseUid = "uid_123",
            email = "target@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = false
        )
        every { adminUserService.setUserBanStatus(1L, false, any()) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": false}""")
        )
        .andExpect(status().isOk)
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.isBanned").value(false))
    }

    // 3. customer is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `regular customer cannot update user ban status - 403 Forbidden`() {
        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
        .andExpect(status().isForbidden)
    }

    // 4. unauthenticated caller is blocked (401 unauthorized)
    @Test
    fun `unauthenticated caller cannot update user ban status - 401 Unauthorized`() {
        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
        .andExpect(status().isUnauthorized)
    }

    // 5. admin cannot ban their own account (400 bad request)
    @Test
    fun `admin cannot ban their own account - 400 Bad Request`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.setUserBanStatus(1L, true, 1L) } throws ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Admins cannot ban their own account"
        )

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
        .andExpect(status().isBadRequest)
    }
}
