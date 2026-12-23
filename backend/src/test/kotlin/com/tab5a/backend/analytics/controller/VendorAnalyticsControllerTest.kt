package com.tab5a.backend.analytics.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.analytics.dto.AnalyticsComparisonPeriod
import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
import com.tab5a.backend.analytics.dto.CancellationAnalyticsResponse
import com.tab5a.backend.analytics.dto.VendorAnalyticsOverviewResponse
import com.tab5a.backend.analytics.service.VendorAnalyticsOverviewService
import com.tab5a.backend.analytics.service.VendorAnalyticsService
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

@WebMvcTest(VendorAnalyticsController::class)
@Import(SecurityConfig::class)
class VendorAnalyticsControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var analyticsService: VendorAnalyticsService

    @MockBean
    private lateinit var overviewService: VendorAnalyticsOverviewService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authFor(userId: Long, role: Role) = UsernamePasswordAuthenticationToken(
        AuthenticatedUser(uid = "uid-$userId", email = "u$userId@test.com", userId = userId, role = role),
        null,
        listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
    )

    @Test
    fun `overview endpoint enforces VENDOR role`() {
        mockMvc.perform(get("/api/vendor/analytics/overview"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/vendor/analytics/overview").with(authentication(authFor(2L, Role.CUSTOMER))))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `overview and existing cancellations endpoint both return 200 for VENDOR`() {
        val today = LocalDate.of(2026, 12, 18)
        `when`(overviewService.getOverview(10L, "MOM")).thenReturn(
            VendorAnalyticsOverviewResponse(
                period = AnalyticsComparisonPeriod.MOM,
                startDate = today.withDayOfMonth(1),
                endDate = today,
                totalRevenue = BigDecimal("1500.00"),
                totalRevenueDeltaPercent = null,
                deliveredOrderCount = 3,
                netProfit = null,
                netProfitDeltaPercent = null,
                avgProfitMarginPercent = null,
                avgProfitMarginDeltaPoints = null,
                hasCostData = false,
                costCoveragePercent = 0.0,
                topSellingDish = null,
                lowProfitAlert = null,
                dishProfitComparison = emptyList(),
                growthSeries = emptyList(),
                frequentlyOrderedTogether = emptyList(),
                multiItemOrderCount = 0
            )
        )
        `when`(analyticsService.getCancellationAnalytics(10L, 7)).thenReturn(
            CancellationAnalyticsResponse(
                period = AnalyticsPeriodDto(7, today.minusDays(6), today),
                totalOrders = 5,
                cancelledOrders = 1,
                cancellationRatePercent = 20.0,
                reasons = emptyList()
            )
        )

        mockMvc.perform(get("/api/vendor/analytics/overview?period=MOM").with(authentication(authFor(10L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.totalRevenue").value(1500.00))
            .andExpect(jsonPath("$.hasCostData").value(false))

        mockMvc.perform(get("/api/vendor/analytics/cancellations?periodDays=7").with(authentication(authFor(10L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.cancelledOrders").value(1))
    }
}
