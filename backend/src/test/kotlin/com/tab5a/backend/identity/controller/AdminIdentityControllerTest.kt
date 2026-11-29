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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AdminIdentityController::class])
@Import(SecurityConfig::class)
class AdminIdentityControllerTest {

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
        every { firebaseTokenFilter.doFilter(any(), any(), any()) } answers {
            val req = firstArg<ServletRequest>()
            val res = secondArg<ServletResponse>()
            val chain = thirdArg<FilterChain>()
            chain.doFilter(req, res)
        }
    }

    @Test
    fun `admin can fetch own identity and unique id`() {
        val principal = AuthenticatedUser(
            uid = "admin_uid_42",
            email = "admin@tab5a.com",
            userId = 42L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
        every { adminUserService.getAdmin(42L) } returns UserResponse(
            id = 42L,
            firebaseUid = "admin_uid_42",
            email = "admin@tab5a.com",
            role = Role.ADMIN,
            isBanned = false
        )

        mockMvc.perform(get("/api/admin/me").with(authentication(auth)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.email").value("admin@tab5a.com"))
            .andExpect(jsonPath("$.role").value("ADMIN"))
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `customer cannot fetch admin identity`() {
        mockMvc.perform(get("/api/admin/me"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `unauthenticated caller cannot fetch admin identity`() {
        mockMvc.perform(get("/api/admin/me"))
            .andExpect(status().isUnauthorized)
    }
}
