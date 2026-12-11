package com.tab5a.backend.identity.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.dto.AdminIdentityResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.service.AdminIdentityService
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant

@WebMvcTest(controllers = [AdminIdentityController::class])
@Import(SecurityConfig::class)
class AdminIdentityControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var adminIdentityService: AdminIdentityService

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseTokenFilter: FirebaseTokenFilter

    @MockkBean(relaxed = true)
    private lateinit var firebaseConfig: FirebaseConfig

    @BeforeEach
    fun setUp() {
        every { firebaseTokenFilter.doFilter(any(), any(), any()) } answers {
            val request = firstArg<ServletRequest>()
            val response = secondArg<ServletResponse>()
            val chain = thirdArg<FilterChain>()
            chain.doFilter(request, response)
        }
    }

    @Test
    fun `admin receives their own profile`() {
        every { adminIdentityService.getCurrentAdmin(17L) } returns AdminIdentityResponse(
            id = 17L,
            adminCode = "ADM-000017",
            name = "Admin Seventeen",
            email = "admin17@example.com",
            role = Role.ADMIN,
            createdAt = Instant.parse("2026-11-29T10:00:00Z")
        )

        mockMvc.perform(get("/api/admin/me").with(adminAuthentication(17L)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(17))
            .andExpect(jsonPath("$.adminCode").value("ADM-000017"))
            .andExpect(jsonPath("$.name").value("Admin Seventeen"))
            .andExpect(jsonPath("$.email").value("admin17@example.com"))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.createdAt").value("2026-11-29T10:00:00Z"))
    }

    @Test
    fun `customer is forbidden from admin identity endpoint`() {
        mockMvc.perform(get("/api/admin/me").with(
            authentication(
                UsernamePasswordAuthenticationToken(
                    AuthenticatedUser("customer-uid", "customer@example.com", 22L, Role.CUSTOMER),
                    null,
                    listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
                )
            )
        )).andExpect(status().isForbidden)
    }

    @Test
    fun `vendor is forbidden from admin identity endpoint`() {
        mockMvc.perform(get("/api/admin/me").with(
            authentication(
                UsernamePasswordAuthenticationToken(
                    AuthenticatedUser("vendor-uid", "vendor@example.com", 23L, Role.VENDOR),
                    null,
                    listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
                )
            )
        )).andExpect(status().isForbidden)
    }

    @Test
    fun `unauthenticated request is unauthorized`() {
        mockMvc.perform(get("/api/admin/me"))
            .andExpect(status().isUnauthorized)
    }

    private fun adminAuthentication(userId: Long) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("admin-uid-$userId", "admin$userId@example.com", userId, Role.ADMIN),
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    )
}
