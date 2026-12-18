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
import java.time.LocalDate

@WebMvcTest(OrderTimingAnalyticsController::class)
@Import(SecurityConfig::class)
class OrderTimingAnalyticsControllerTest {
    @Autowired private lateinit var mvc: MockMvc
    @MockBean private lateinit var service: OrderTimingAnalyticsService
    @MockBean private lateinit var firebaseAuth: FirebaseAuth
    @MockBean private lateinit var userRepository: UserRepository

    private fun vendorAuth() = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid", "vendor@test.com", 77L, Role.VENDOR), null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )
    )

    @Test
    fun `timing endpoint returns aggregate durations for authenticated vendor`() {
        val period = AnalyticsPeriodDto(7, LocalDate.parse("2026-12-12"), LocalDate.parse("2026-12-18"))
        `when`(service.get(77L, 7)).thenReturn(OrderTimingAnalyticsResponse(period, 22.0, 20.0, 16.0, 15.0, emptyList()))

        mvc.perform(get("/api/vendor/analytics/order-preparation-delivery-time?periodDays=7").with(vendorAuth()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.averagePreparationMinutes").value(22.0))
            .andExpect(jsonPath("$.medianDeliveryMinutes").value(15.0))
    }
}
