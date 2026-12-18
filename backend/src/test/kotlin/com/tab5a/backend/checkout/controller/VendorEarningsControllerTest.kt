package com.tab5a.backend.checkout.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.checkout.dto.VendorEarningsSummaryResponse
import com.tab5a.backend.checkout.service.VendorEarningsService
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
import java.math.BigDecimal

@WebMvcTest(VendorEarningsController::class)
@Import(SecurityConfig::class)
class VendorEarningsControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var vendorEarningsService: VendorEarningsService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role) =
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid-$userId", "u$userId@tab5a.com", userId, role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )

    @Test
    fun `summary allows VENDOR forbids CUSTOMER and rejects unauthenticated`() {
        mockMvc.perform(get("/api/vendor/earnings/summary"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/vendor/earnings/summary").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isForbidden)

        val dto = VendorEarningsSummaryResponse(
            totalSales = BigDecimal("500.00"),
            thisMonthSales = BigDecimal("200.00"),
            completedOrders = 2L,
            averageOrderValue = BigDecimal("250.00"),
            firstOrderAt = null,
            lastOrderAt = null
        )
        `when`(vendorEarningsService.getSummary(2L)).thenReturn(dto)

        mockMvc.perform(get("/api/vendor/earnings/summary").with(authentication(authAs(2L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.totalSales").value(500.0))
            .andExpect(jsonPath("$.completedOrders").value(2))
    }
}
