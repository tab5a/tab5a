package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AdminVendorApplicationDetailDto
import com.tab5a.mobile.core.network.AdminVendorApplicationPageResponseDto
import com.tab5a.mobile.core.network.AdminVendorApplicationsApi
import com.tab5a.mobile.core.network.KycDocumentTypes
import com.tab5a.mobile.core.network.KycDocumentUploadResponseDto
import com.tab5a.mobile.core.network.PhoneVerificationStatuses
import com.tab5a.mobile.core.network.StartPhoneVerificationRequestDto
import com.tab5a.mobile.core.network.StartPhoneVerificationResponseDto
import com.tab5a.mobile.core.network.SubmitVendorApplicationRequestDto
import com.tab5a.mobile.core.network.VendorApplicationDecisionRequestDto
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.core.network.VendorOnboardingApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class OnboardingRepositoriesTest {

    private lateinit var onboardingApi: VendorOnboardingApi
    private lateinit var adminApi: AdminVendorApplicationsApi
    private lateinit var onboardingRepository: VendorOnboardingRepository
    private lateinit var adminRepository: AdminVendorApplicationsRepository

    private val jsonMediaType = "application/json".toMediaType()

    @Before
    fun setUp() {
        onboardingApi = mockk()
        adminApi = mockk()
        onboardingRepository = VendorOnboardingRepository(onboardingApi)
        adminRepository = AdminVendorApplicationsRepository(adminApi)
    }

    private fun sampleSubmitRequest() = SubmitVendorApplicationRequestDto(
        kitchenName = "Mama Noha's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "14 Fawzy Moaz St",
        primaryCategory = "SAVORY_HOME_FEASTS",
        kitchenBio = "Home cooked",
        acceptedTerms = true
    )

    private fun sampleAppResponse(status: String = VendorApplicationStatuses.PENDING) = VendorApplicationResponseDto(
        applicationId = 7L,
        kitchenName = "Mama Noha's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        primaryCategory = "SAVORY_HOME_FEASTS",
        kitchenBio = "Home cooked",
        status = status,
        submittedAt = "2026-12-01T10:00:00Z"
    )

    private fun sampleAdminDetail(status: String = VendorApplicationStatuses.PENDING) = AdminVendorApplicationDetailDto(
        applicationId = 7L,
        userId = 22L,
        applicantName = "Noha",
        applicantEmail = "noha@tab5a.eg",
        kitchenName = "Mama Noha's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "14 Fawzy Moaz St, Apt 4",
        primaryCategory = "SAVORY_HOME_FEASTS",
        status = status,
        submittedAt = "2026-12-01T10:00:00Z"
    )

    @Test
    fun `submitApplication returns body on 201 and parses structured 400 fieldErrors`() = runTest {
        val dto = sampleAppResponse()
        coEvery { onboardingApi.submitApplication(any()) } returns Response.success(201, dto)

        val result = onboardingRepository.submitApplication(sampleSubmitRequest())
        assertEquals(7L, result.applicationId)

        val errorJson = """
            {
              "status": 400,
              "error": "Bad Request",
              "message": "Validation failed",
              "fieldErrors": {
                "phoneNumber": "Must be a valid Egyptian mobile number"
              }
            }
        """.trimIndent()
        coEvery { onboardingApi.submitApplication(any()) } returns Response.error(
            400,
            errorJson.toResponseBody(jsonMediaType)
        )

        try {
            onboardingRepository.submitApplication(sampleSubmitRequest())
            fail("Expected OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(400, ex.statusCode)
            assertEquals("Must be a valid Egyptian mobile number", ex.fieldErrors["phoneNumber"])
            assertEquals("Must be a valid Egyptian mobile number", ex.message)
        }
    }

    @Test
    fun `submitApplication maps 403 and 409 to user-friendly messages`() = runTest {
        coEvery { onboardingApi.submitApplication(any()) } returns Response.error(
            403,
            "{}".toResponseBody(jsonMediaType)
        )
        try {
            onboardingRepository.submitApplication(sampleSubmitRequest())
            fail("Expected 403 OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(403, ex.statusCode)
            assertEquals("Only eligible customer accounts can submit a vendor application.", ex.message)
        }

        coEvery { onboardingApi.submitApplication(any()) } returns Response.error(
            409,
            "{}".toResponseBody(jsonMediaType)
        )
        try {
            onboardingRepository.submitApplication(sampleSubmitRequest())
            fail("Expected 409 OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(409, ex.statusCode)
            assertEquals("You already have a pending vendor application.", ex.message)
        }
    }

    @Test
    fun `getMyLatestApplication returns null on 404 and body on 200`() = runTest {
        coEvery { onboardingApi.getMyLatestApplication() } returns Response.error(
            404,
            """{"status":404,"message":"Not found"}""".toResponseBody(jsonMediaType)
        )
        assertNull(onboardingRepository.getMyLatestApplication())

        val dto = sampleAppResponse()
        coEvery { onboardingApi.getMyLatestApplication() } returns Response.success(dto)
        assertEquals(dto, onboardingRepository.getMyLatestApplication())
    }

    @Test
    fun `withdrawApplication returns updated DTO on 200 and maps 409 conflict`() = runTest {
        val withdrawn = sampleAppResponse(VendorApplicationStatuses.WITHDRAWN)
        coEvery { onboardingApi.withdrawApplication(7L) } returns Response.success(withdrawn)
        assertEquals(VendorApplicationStatuses.WITHDRAWN, onboardingRepository.withdrawApplication(7L).status)

        coEvery { onboardingApi.withdrawApplication(7L) } returns Response.error(
            409,
            "{}".toResponseBody(jsonMediaType)
        )
        try {
            onboardingRepository.withdrawApplication(7L)
            fail("Expected 409 OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(409, ex.statusCode)
            assertEquals("Only pending applications can be withdrawn.", ex.message)
        }
    }

    @Test
    fun `admin listApplications normalizes blank filters to null and maps 403`() = runTest {
        val page = AdminVendorApplicationPageResponseDto(pendingCount = 3)
        coEvery {
            adminApi.listApplications(
                status = "PENDING",
                neighborhood = null,
                category = null,
                search = null,
                page = 0,
                size = 20,
                sort = "createdAt,desc"
            )
        } returns Response.success(page)

        val result = adminRepository.listApplications(
            status = "PENDING",
            neighborhood = "   ",
            category = "",
            search = "  "
        )
        assertEquals(3L, result.pendingCount)

        coEvery {
            adminApi.listApplications(any(), any(), any(), any(), any(), any(), any())
        } returns Response.error(403, "{}".toResponseBody(jsonMediaType))

        try {
            adminRepository.listApplications()
            fail("Expected 403 OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(403, ex.statusCode)
            assertEquals("Admin access is required to view vendor applications.", ex.message)
        }
    }

    @Test
    fun `admin getApplicationDetail and decideApplication handle success and errors`() = runTest {
        val detail = sampleAdminDetail()
        coEvery { adminApi.getApplicationDetail(7L) } returns Response.success(detail)
        assertEquals("14 Fawzy Moaz St, Apt 4", adminRepository.getApplicationDetail(7L).exactAddress)

        coEvery { adminApi.getApplicationDetail(8L) } returns Response.error(
            404,
            "{}".toResponseBody(jsonMediaType)
        )
        try {
            adminRepository.getApplicationDetail(8L)
            fail("Expected 404 OnboardingApiException")
        } catch (ex: OnboardingApiException) {
            assertEquals(404, ex.statusCode)
            assertEquals("Vendor application not found.", ex.message)
        }

        val rejected = sampleAdminDetail(VendorApplicationStatuses.REJECTED)
        coEvery {
            adminApi.decideApplication(
                7L,
                VendorApplicationDecisionRequestDto(
                    decision = VendorApplicationStatuses.REJECTED,
                    reason = "Incomplete kitchen address"
                )
            )
        } returns Response.success(rejected)

        val decided = adminRepository.decideApplication(7L, VendorApplicationStatuses.REJECTED, "  Incomplete kitchen address  ")
        assertEquals(VendorApplicationStatuses.REJECTED, decided.status)
        coVerify(exactly = 1) {
            adminApi.decideApplication(
                7L,
                VendorApplicationDecisionRequestDto("REJECTED", "Incomplete kitchen address")
            )
        }
    }

    @Test
    fun `startPhoneVerification and uploadKycDocument return parsed bodies`() = runTest {
        val started = StartPhoneVerificationResponseDto(
            challengeId = "ver-1",
            phoneNumber = "+201012345678",
            code = "VER-849201",
            whatsappUrl = "https://wa.me/201200000000?text=VERIFY%20VER-849201",
            status = PhoneVerificationStatuses.PENDING,
            expiresAt = "2026-12-17T10:10:00Z",
            isSimulated = false
        )
        coEvery { onboardingApi.startPhoneVerification(StartPhoneVerificationRequestDto("+201012345678")) } returns Response.success(started)
        assertEquals("VER-849201", onboardingRepository.startPhoneVerification("+201012345678").code)

        val uploaded = KycDocumentUploadResponseDto(
            documentId = "doc-1",
            documentType = KycDocumentTypes.SELFIE,
            contentType = "image/jpeg",
            sizeBytes = 3L,
            uploadedAt = "2026-12-17T10:02:00Z"
        )
        coEvery { onboardingApi.uploadKycDocument(KycDocumentTypes.SELFIE, any()) } returns Response.success(201, uploaded)
        assertEquals("doc-1", onboardingRepository.uploadKycDocument(KycDocumentTypes.SELFIE, byteArrayOf(1, 2, 3)).documentId)
        coVerify(exactly = 1) { onboardingApi.uploadKycDocument(KycDocumentTypes.SELFIE, any()) }
    }
}
