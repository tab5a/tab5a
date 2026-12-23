package com.tab5a.backend.onboarding.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.onboarding.dto.SubmitVendorApplicationRequest
import com.tab5a.backend.onboarding.dto.VendorApplicationResponse
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.service.VendorApplicationService
import com.tab5a.backend.onboarding.service.VendorKycService
import com.tab5a.backend.onboarding.service.WhatsAppPhoneVerificationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.FirebaseTokenFilter
import com.tab5a.backend.security.SecurityConfig
import io.mockk.every
import io.mockk.verify
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

// WebMvc acceptance tests for VendorApplicationController (VEND-01 & VEND-03)
@WebMvcTest(controllers = [VendorApplicationController::class])
@Import(SecurityConfig::class)
class VendorApplicationControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var vendorApplicationService: VendorApplicationService

    @MockkBean(relaxed = true)
    private lateinit var vendorKycService: VendorKycService

    @MockkBean(relaxed = true)
    private lateinit var whatsAppPhoneVerificationService: WhatsAppPhoneVerificationService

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

    private fun authToken(
        userId: Long?,
        role: Role
    ): UsernamePasswordAuthenticationToken {
        val principal = AuthenticatedUser(
            uid = "uid_${userId ?: "null"}",
            email = "${role.name.lowercase()}@tab5a.com",
            userId = userId,
            role = role
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    }

    private fun sampleResponse(
        status: VendorApplicationStatus = VendorApplicationStatus.PENDING,
        rejectionReason: String? = null
    ) = VendorApplicationResponse(
        applicationId = 50L,
        kitchenName = "Mama's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio = "Home cooked food",
        status = status,
        submittedAt = Instant.parse("2026-12-01T10:00:00Z"),
        reviewedAt = null,
        rejectionReason = rejectionReason
    )

    private val validSubmitJson = """
        {
          "kitchenName": "Mama's Kitchen",
          "phoneNumber": "+201012345678",
          "neighborhoodArea": "Smouha",
          "exactAddress": "12 Victor Emanuel St, Apt 4",
          "primaryCategory": "SAVORY_HOME_FEASTS",
          "kitchenBio": "Home cooked food",
          "acceptedTerms": true,
          "phoneVerificationId": "ver-123",
          "nationalIdFrontId": "doc-front",
          "nationalIdBackId": "doc-back",
          "selfieId": "doc-selfie"
        }
    """.trimIndent()

    // --- POST /api/vendor-applications ---

    @Test
    fun `POST vendor-applications returns 201 Created for valid CUSTOMER submission`() {
        val expectedRequest = SubmitVendorApplicationRequest(
            kitchenName = "Mama's Kitchen",
            phoneNumber = "+201012345678",
            neighborhoodArea = "Smouha",
            exactAddress = "12 Victor Emanuel St, Apt 4",
            primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
            kitchenBio = "Home cooked food",
            acceptedTerms = true,
            phoneVerificationId = "ver-123",
            nationalIdFrontId = "doc-front",
            nationalIdBackId = "doc-back",
            selfieId = "doc-selfie"
        )
        every { vendorApplicationService.submitApplication(10L, expectedRequest) } returns sampleResponse()

        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.applicationId").value(50))
            .andExpect(jsonPath("$.kitchenName").value("Mama's Kitchen"))
            .andExpect(jsonPath("$.status").value("PENDING"))
    }

    @Test
    fun `POST vendor-applications returns 400 when phone format is invalid or terms not accepted`() {
        val invalidJson = """
            {
              "kitchenName": "Mama's Kitchen",
              "phoneNumber": "01012345678",
              "neighborhoodArea": "Smouha",
              "exactAddress": "12 Victor Emanuel St",
              "primaryCategory": "SAVORY_HOME_FEASTS",
              "acceptedTerms": false
            }
        """.trimIndent()

        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson)
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Validation failed"))
            .andExpect(
                jsonPath("$.fieldErrors.phoneNumber")
                    .value("Phone number must be a valid Egyptian mobile number in +20 format (e.g., +201012345678)")
            )
            .andExpect(
                jsonPath("$.fieldErrors.acceptedTerms")
                    .value("You must accept the Partner Terms & Food Quality Standards")
            )

        verify(exactly = 0) { vendorApplicationService.submitApplication(any(), any()) }
    }

    @Test
    fun `POST vendor-applications returns 403 for VENDOR and ADMIN`() {
        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(20L, Role.VENDOR)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isForbidden)

        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(1L, Role.ADMIN)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `POST vendor-applications returns 401 when unauthenticated or missing userId in principal`() {
        mockMvc.perform(
            post("/api/vendor-applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isUnauthorized)

        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(null, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `POST vendor-applications propagates 409 Conflict for duplicate PENDING application`() {
        every { vendorApplicationService.submitApplication(10L, any()) } throws
            ResponseStatusException(HttpStatus.CONFLICT, "You already have a pending vendor application")

        mockMvc.perform(
            post("/api/vendor-applications")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSubmitJson)
        )
            .andExpect(status().isConflict)
    }

    // --- GET /api/vendor-applications/me ---

    @Test
    fun `GET vendor-applications me returns 200 for CUSTOMER and newly approved VENDOR`() {
        every { vendorApplicationService.getMyLatestApplication(10L) } returns
            sampleResponse(status = VendorApplicationStatus.PENDING)
        every { vendorApplicationService.getMyLatestApplication(20L) } returns
            sampleResponse(status = VendorApplicationStatus.APPROVED)

        mockMvc.perform(
            get("/api/vendor-applications/me")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("PENDING"))

        mockMvc.perform(
            get("/api/vendor-applications/me")
                .with(authentication(authToken(20L, Role.VENDOR)))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("APPROVED"))
    }

    @Test
    fun `GET vendor-applications me returns 404 when user has no application`() {
        every { vendorApplicationService.getMyLatestApplication(10L) } throws
            ResponseStatusException(HttpStatus.NOT_FOUND, "No vendor application found")

        mockMvc.perform(
            get("/api/vendor-applications/me")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `GET vendor-applications me returns 403 for ADMIN`() {
        mockMvc.perform(get("/api/vendor-applications/me"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `GET vendor-applications me returns 401 when unauthenticated or principal userId is null`() {
        mockMvc.perform(get("/api/vendor-applications/me"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(
            get("/api/vendor-applications/me")
                .with(authentication(authToken(null, Role.CUSTOMER)))
        )
            .andExpect(status().isUnauthorized)
    }

    // --- DELETE /api/vendor-applications/{id} ---

    @Test
    fun `DELETE vendor-applications returns 200 with WITHDRAWN status for owner`() {
        every { vendorApplicationService.withdrawApplication(10L, 50L) } returns
            sampleResponse(status = VendorApplicationStatus.WITHDRAWN)

        mockMvc.perform(
            delete("/api/vendor-applications/50")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.applicationId").value(50))
            .andExpect(jsonPath("$.status").value("WITHDRAWN"))
    }

    @Test
    fun `DELETE vendor-applications propagates 403 for non-owner and 409 for already decided application`() {
        every { vendorApplicationService.withdrawApplication(10L, 60L) } throws
            ResponseStatusException(HttpStatus.FORBIDDEN, "Not owner")
        every { vendorApplicationService.withdrawApplication(20L, 50L) } throws
            ResponseStatusException(HttpStatus.CONFLICT, "Already approved")

        mockMvc.perform(
            delete("/api/vendor-applications/60")
                .with(authentication(authToken(10L, Role.CUSTOMER)))
        )
            .andExpect(status().isForbidden)

        mockMvc.perform(
            delete("/api/vendor-applications/50")
                .with(authentication(authToken(20L, Role.VENDOR)))
        )
            .andExpect(status().isConflict)
    }

    @Test
    fun `DELETE vendor-applications returns 401 when unauthenticated or principal userId is null`() {
        mockMvc.perform(delete("/api/vendor-applications/50"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(
            delete("/api/vendor-applications/50")
                .with(authentication(authToken(null, Role.CUSTOMER)))
        )
            .andExpect(status().isUnauthorized)
    }
}
