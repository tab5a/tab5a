package com.tab5a.backend.checkout.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.checkout.service.VendorOrderService
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(VendorOrderController::class)
@Import(SecurityConfig::class)
class VendorOrderControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var vendorOrderService: VendorOrderService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long = 20L) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser(uid = "uid-$userId", email = "user$userId@test.com", userId = userId, role = role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    )

    @Test
    fun `a vendor gets their own queue`() {
        `when`(vendorOrderService.getActiveOrders(20L)).thenReturn(emptyList())

        mockMvc.perform(get("/api/vendor/orders/active").with(authAs(Role.VENDOR)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
    }

    @Test
    fun `a customer can't see a vendor queue`() {
        mockMvc.perform(get("/api/vendor/orders/active").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `nobody signed in gets 401`() {
        mockMvc.perform(get("/api/vendor/orders/active"))
            .andExpect(status().isUnauthorized)
    }
}
