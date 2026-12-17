package com.tab5a.backend.onboarding.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationDetailDto
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationPageResponse
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationSummaryDto
import com.tab5a.backend.onboarding.dto.VendorApplicationDecision
import com.tab5a.backend.onboarding.dto.VendorApplicationDecisionRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.service.AdminVendorApplicationService
import com.tab5a.backend.onboarding.service.VendorKycService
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

// WebMvc acceptance tests for AdminVendorApplicationController (VEND-04, ADM-04, ADM-05)
@WebMvcTest(controllers = [AdminVendorApplicationController::class])
@Import(SecurityConfig::class)
class AdminVendorApplicationControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var adminVendorApplicationService: AdminVendorApplicationService

    @MockkBean(relaxed = true)
    private lateinit var vendorKycService: VendorKycService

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

    private fun adminAuth(adminId: Long? = 1L): UsernamePasswordAuthenticationToken {
        val principal = AuthenticatedUser(
            uid = "admin_uid_${adminId ?: "null"}",
            email = "admin@tab5a.com",
            userId = adminId,
            role = Role.ADMIN
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )
    }

    private fun sampleDetail(
        status: VendorApplicationStatus = VendorApplicationStatus.PENDING,
        rejectionReason: String? = null
    ) = AdminVendorApplicationDetailDto(
        applicationId = 42L,
        userId = 10L,
        applicantName = "Salma Hassan",
        applicantEmail = "salma@tab5a.com",
        applicantRole = if (status == VendorApplicationStatus.APPROVED) Role.VENDOR else Role.CUSTOMER,
        kitchenName = "Mama's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "12 Victor Emanuel St, Apt 4",
        primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio = "Home cooked food",
        acceptedTerms = true,
        status = status,
        submittedAt = Instant.parse("2026-12-01T10:00:00Z"),
        reviewedByAdminId = if (status == VendorApplicationStatus.PENDING) null else 1L,
        reviewedByAdminName = if (status == VendorApplicationStatus.PENDING) null else "Admin Ali",
        reviewedAt = if (status == VendorApplicationStatus.PENDING) null else Instant.parse("2026-12-02T12:00:00Z"),
        rejectionReason = rejectionReason
    )

    // --- GET /api/admin/vendor-applications ---

    @Test
    fun `GET admin vendor-applications returns 200 with paginated filtered results and tab counts`() {
        val summary = AdminVendorApplicationSummaryDto(
            applicationId = 42L,
            userId = 10L,
            applicantName = "Salma Hassan",
            applicantEmail = "salma@tab5a.com",
            kitchenName = "Mama's Kitchen",
            neighborhoodArea = "Smouha",
            primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
            status = VendorApplicationStatus.APPROVED,
            submittedAt = Instant.parse("2026-12-01T10:00:00Z"),
            reviewedByAdminId = 1L,
            reviewedByAdminName = "Admin Ali",
            reviewedAt = Instant.parse("2026-12-02T12:00:00Z")
        )
        val pageResponse = AdminVendorApplicationPageResponse(
            content = listOf(summary),
            page = 0,
            size = 10,
            totalElements = 1L,
            totalPages = 1,
            hasNext = false,
            pendingCount = 4L,
            approvedCount = 7L,
            rejectedCount = 2L
        )
        every {
            adminVendorApplicationService.listApplications(
                status = VendorApplicationStatus.APPROVED,
                neighborhood = "Smouha",
                category = CulinaryCategory.SAVORY_HOME_FEASTS,
                search = "Mama",
                pageable = match { it.pageNumber == 0 && it.pageSize == 10 }
            )
        } returns pageResponse

        mockMvc.perform(
            get("/api/admin/vendor-applications")
                .param("status", "APPROVED")
                .param("neighborhood", "Smouha")
                .param("category", "SAVORY_HOME_FEASTS")
                .param("search", "Mama")
                .param("page", "0")
                .param("size", "10")
                .with(authentication(adminAuth()))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].applicationId").value(42))
            .andExpect(jsonPath("$.content[0].kitchenName").value("Mama's Kitchen"))
            .andExpect(jsonPath("$.content[0].reviewedByAdminId").value(1))
            .andExpect(jsonPath("$.content[0].reviewedByAdminName").value("Admin Ali"))
            .andExpect(jsonPath("$.content[0].reviewedAt").value("2026-12-02T12:00:00Z"))
            .andExpect(jsonPath("$.pendingCount").value(4))
            .andExpect(jsonPath("$.approvedCount").value(7))
            .andExpect(jsonPath("$.rejectedCount").value(2))
    }

    @Test
    fun `GET admin vendor-applications returns 400 for invalid status enum`() {
        mockMvc.perform(
            get("/api/admin/vendor-applications")
                .param("status", "INVALID_STATUS")
                .with(authentication(adminAuth()))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `GET admin vendor-applications returns 403 for CUSTOMER`() {
        mockMvc.perform(get("/api/admin/vendor-applications"))
            .andExpect(status().isForbidden)
    }

    @Test
    @WithMockUser(roles = ["VENDOR"])
    fun `GET admin vendor-applications returns 403 for VENDOR`() {
        mockMvc.perform(get("/api/admin/vendor-applications"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `GET admin vendor-applications returns 401 when unauthenticated`() {
        mockMvc.perform(get("/api/admin/vendor-applications"))
            .andExpect(status().isUnauthorized)
    }

    // --- GET /api/admin/vendor-applications/{id} ---

    @Test
    fun `GET admin vendor-application detail returns 200 with private exactAddress for ADMIN`() {
        every { adminVendorApplicationService.getApplicationDetail(42L) } returns
            sampleDetail(status = VendorApplicationStatus.APPROVED)

        mockMvc.perform(
            get("/api/admin/vendor-applications/42")
                .with(authentication(adminAuth()))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.applicationId").value(42))
            .andExpect(jsonPath("$.exactAddress").value("12 Victor Emanuel St, Apt 4"))
            .andExpect(jsonPath("$.applicantEmail").value("salma@tab5a.com"))
            .andExpect(jsonPath("$.reviewedByAdminId").value(1))
            .andExpect(jsonPath("$.reviewedByAdminName").value("Admin Ali"))
            .andExpect(jsonPath("$.reviewedAt").value("2026-12-02T12:00:00Z"))
    }

    @Test
    fun `GET admin vendor-application detail returns 404 when application not found`() {
        every { adminVendorApplicationService.getApplicationDetail(999L) } throws
            ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor application not found")

        mockMvc.perform(
            get("/api/admin/vendor-applications/999")
                .with(authentication(adminAuth()))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `GET admin vendor-application detail returns 403 for non-admin`() {
        mockMvc.perform(get("/api/admin/vendor-applications/42"))
            .andExpect(status().isForbidden)
    }

    // --- PUT /api/admin/vendor-applications/{id}/decision ---

    @Test
    fun `PUT decision APPROVED returns 200 and passes actingAdminId from CurrentUser`() {
        val expectedReq = VendorApplicationDecisionRequest(
            decision = VendorApplicationDecision.APPROVED,
            reason = null
        )
        every { adminVendorApplicationService.decideApplication(42L, expectedReq, 1L) } returns
            sampleDetail(status = VendorApplicationStatus.APPROVED)

        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(1L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.applicantRole").value("VENDOR"))
            .andExpect(jsonPath("$.reviewedByAdminId").value(1))
    }

    @Test
    fun `PUT decision REJECTED with reason returns 200`() {
        val expectedReq = VendorApplicationDecisionRequest(
            decision = VendorApplicationDecision.REJECTED,
            reason = "Incomplete details"
        )
        every { adminVendorApplicationService.decideApplication(42L, expectedReq, 1L) } returns
            sampleDetail(status = VendorApplicationStatus.REJECTED, rejectionReason = "Incomplete details")

        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(1L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "REJECTED", "reason": "Incomplete details"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Incomplete details"))
    }

    @Test
    fun `PUT decision returns 400 when decision value is invalid or reason exceeds max length`() {
        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(1L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "PENDING"}""")
        )
            .andExpect(status().isBadRequest)

        val longReason = "a".repeat(501)
        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(1L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "REJECTED", "reason": "$longReason"}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Validation failed"))
            .andExpect(jsonPath("$.fieldErrors.reason").value("Rejection reason must be at most 500 characters"))

        verify(exactly = 0) { adminVendorApplicationService.decideApplication(any(), any(), any()) }
    }

    @Test
    fun `PUT decision propagates 409 Conflict for already decided application`() {
        every { adminVendorApplicationService.decideApplication(42L, any(), 1L) } throws
            ResponseStatusException(HttpStatus.CONFLICT, "Only pending applications can be decided")

        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(1L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isConflict)
    }

    @Test
    fun `PUT decision returns 401 when unauthenticated or admin principal userId is null`() {
        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isUnauthorized)

        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .with(authentication(adminAuth(null)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `PUT decision returns 403 for CUSTOMER`() {
        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    @WithMockUser(roles = ["VENDOR"])
    fun `PUT decision returns 403 for VENDOR`() {
        mockMvc.perform(
            put("/api/admin/vendor-applications/42/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"decision": "APPROVED"}""")
        )
            .andExpect(status().isForbidden)
    }
}
