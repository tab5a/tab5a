package com.tab5a.backend.donation.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.donation.dto.DonationImpactResponse
import com.tab5a.backend.donation.service.DonationService
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(DonationController::class)
@Import(SecurityConfig::class)
class DonationControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var donationService: DonationService

    @MockBean
    private lateinit var imageValidationService: ImageValidationService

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
    fun `unauthenticated request returns 401 and customer returns 403`() {
        mockMvc.perform(get("/api/vendor/donations/impact"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/vendor/donations/impact").with(authentication(authFor(2L, Role.CUSTOMER))))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `vendor gets impact summary`() {
        `when`(donationService.getImpact(10L)).thenReturn(
            DonationImpactResponse(mealsDonated = 24, familiesFed = 6, activeToday = 1, completedBatches = 3)
        )

        mockMvc.perform(get("/api/vendor/donations/impact").with(authentication(authFor(10L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.mealsDonated").value(24))
            .andExpect(jsonPath("$.familiesFed").value(6))
    }

    @Test
    fun `invalid create donation payload returns 400`() {
        val invalidJson = """
            {
              "title": "",
              "quantity": 0,
              "unit": "PORTIONS",
              "recipientType": "LOCAL_NEIGHBORS",
              "pickupStart": "2026-12-18T16:00:00Z",
              "pickupEnd": "2026-12-18T17:00:00Z",
              "handoffMode": "PICKUP",
              "safetyConfirmed": true
            }
        """.trimIndent()

        mockMvc.perform(
            post("/api/vendor/donations")
                .with(authentication(authFor(10L, Role.VENDOR)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson)
        ).andExpect(status().isBadRequest)
    }
}
