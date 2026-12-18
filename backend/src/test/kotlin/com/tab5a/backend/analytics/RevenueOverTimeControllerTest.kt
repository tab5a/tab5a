package com.tab5a.backend.analytics

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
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
import java.time.LocalDate

@WebMvcTest(RevenueOverTimeController::class)
@Import(SecurityConfig::class)
class RevenueOverTimeControllerTest {
    @Autowired private lateinit var mvc: MockMvc
    @MockBean private lateinit var service: RevenueOverTimeService
    @MockBean private lateinit var firebaseAuth: FirebaseAuth
    @MockBean private lateinit var userRepository: UserRepository

    private fun vendorAuth() = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid", "vendor@test.com", 77L, Role.VENDOR), null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )
    )

    @Test
    fun `vendor can request revenue with selectable grouping and uses authenticated id`() {
        val response = RevenueOverTimeResponse(
            AnalyticsPeriodDto(7, LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-18")),
            "WEEKLY", BigDecimal("45.00"), 1,
            listOf(RevenueBucketDto("Dec 12–Dec 18", LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-18"), 1, BigDecimal("45.00")))
        )
        `when`(service.get(77L, 7, "WEEKLY")).thenReturn(response)

        mvc.perform(get("/api/vendor/analytics/revenue-over-time?periodDays=7&granularity=WEEKLY").with(vendorAuth()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.granularity").value("WEEKLY"))
            .andExpect(jsonPath("$.totalRevenue").value(45.0))
    }
}
