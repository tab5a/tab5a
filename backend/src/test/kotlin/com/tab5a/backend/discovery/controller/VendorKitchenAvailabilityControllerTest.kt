package com.tab5a.backend.discovery.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.discovery.dto.UpdateKitchenAvailabilityRequest
import com.tab5a.backend.discovery.dto.VendorKitchenAvailabilityResponse
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.service.VendorKitchenAvailabilityService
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
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant
import java.time.LocalTime

@WebMvcTest(VendorKitchenAvailabilityController::class)
@Import(SecurityConfig::class)
class VendorKitchenAvailabilityControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var availabilityService: VendorKitchenAvailabilityService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long = 7L) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser(uid = "uid-$userId", email = "user$userId@test.com", userId = userId, role = role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    )

    @Test
    fun `GET returns the vendor's availability`() {
        `when`(availabilityService.getAvailability(7L)).thenReturn(
            VendorKitchenAvailabilityResponse(
                chosenStatus = KitchenAvailabilityStatus.OPEN,
                effectiveStatus = KitchenAvailabilityStatus.OPEN,
                closedReason = null,
                busyUntil = null,
                opensAt = LocalTime.of(9, 0),
                closesAt = LocalTime.of(2, 0)
            )
        )

        mockMvc.perform(get("/api/vendor/kitchen/availability").with(authAs(Role.VENDOR)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.chosenStatus").value("OPEN"))
            .andExpect(jsonPath("$.effectiveStatus").value("OPEN"))
            .andExpect(jsonPath("$.opensAt").value("09:00"))
            .andExpect(jsonPath("$.closesAt").value("02:00"))
    }

    @Test
    fun `PATCH sets busy for the signed-in vendor`() {
        val until = Instant.parse("2026-12-13T10:30:00Z")
        `when`(
            availabilityService.updateAvailability(7L, UpdateKitchenAvailabilityRequest(KitchenAvailabilityStatus.BUSY, 30))
        ).thenReturn(
            VendorKitchenAvailabilityResponse(
                chosenStatus = KitchenAvailabilityStatus.BUSY,
                effectiveStatus = KitchenAvailabilityStatus.BUSY,
                closedReason = null,
                busyUntil = until,
                opensAt = null,
                closesAt = null
            )
        )

        mockMvc.perform(
            patch("/api/vendor/kitchen/availability")
                .with(authAs(Role.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status":"BUSY","busyMinutes":30}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.effectiveStatus").value("BUSY"))
            .andExpect(jsonPath("$.busyUntil").value("2026-12-13T10:30:00Z"))
    }

    @Test
    fun `customers cannot read or change kitchen availability`() {
        mockMvc.perform(get("/api/vendor/kitchen/availability").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isForbidden)

        mockMvc.perform(
            patch("/api/vendor/kitchen/availability")
                .with(authAs(Role.CUSTOMER))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status":"CLOSED"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `unauthenticated requests get 401`() {
        mockMvc.perform(get("/api/vendor/kitchen/availability"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `unknown status value is a 400`() {
        mockMvc.perform(
            patch("/api/vendor/kitchen/availability")
                .with(authAs(Role.VENDOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status":"SLEEPING"}""")
        )
            .andExpect(status().isBadRequest)
    }
}
