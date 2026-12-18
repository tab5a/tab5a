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

@WebMvcTest(NewReturningCustomersController::class)
@Import(SecurityConfig::class)
class NewReturningCustomersControllerTest {
    @Autowired private lateinit var mvc: MockMvc
    @MockBean private lateinit var service: NewReturningCustomersService
    @MockBean private lateinit var firebaseAuth: FirebaseAuth
    @MockBean private lateinit var userRepository: UserRepository

    private fun vendorAuth() = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid", "vendor@test.com", 77L, Role.VENDOR), null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )
    )

    @Test
    fun `new and returning endpoint returns counts for the authenticated vendor`() {
        val period = AnalyticsPeriodDto(30, LocalDate.parse("2026-11-19"), LocalDate.parse("2026-12-18"))
        `when`(service.get(77L, 30)).thenReturn(NewReturningCustomersResponse(period, 4, 3, 7))

        mvc.perform(get("/api/vendor/analytics/new-vs-returning-customers?periodDays=30").with(vendorAuth()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.newCustomers").value(4))
            .andExpect(jsonPath("$.returningCustomers").value(3))
            .andExpect(jsonPath("$.totalCustomers").value(7))
    }
}
