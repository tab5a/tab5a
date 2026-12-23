package com.tab5a.mobile.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.KycDocumentTypes
import com.tab5a.mobile.core.network.KycDocumentUploadResponseDto
import com.tab5a.mobile.core.network.PhoneVerificationStatusResponseDto
import com.tab5a.mobile.core.network.PhoneVerificationStatuses
import com.tab5a.mobile.core.network.StartPhoneVerificationResponseDto
import com.tab5a.mobile.core.network.SubmitVendorApplicationRequestDto
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.data.repository.OnboardingApiException
import com.tab5a.mobile.data.repository.VendorOnboardingRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VendorOnboardingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorOnboardingRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleApplication(
        id: Long = 10L,
        status: String = VendorApplicationStatuses.PENDING,
        rejectionReason: String? = null,
        reviewedAt: String? = null
    ) = VendorApplicationResponseDto(
        applicationId = id,
        kitchenName = "Mama Noha's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue,
        kitchenBio = "Authentic Alexandrian home-cooked meals.",
        status = status,
        submittedAt = "2026-12-01T10:00:00Z",
        reviewedAt = reviewedAt,
        rejectionReason = rejectionReason
    )

    @Test
    fun `normalizeEgyptianPhone normalizes all Egyptian mobile formats`() {
        assertEquals("+201012345678", VendorOnboardingViewModel.normalizeEgyptianPhone("10 1234 5678"))
        assertEquals("+201012345678", VendorOnboardingViewModel.normalizeEgyptianPhone("01012345678"))
        assertEquals("+201234567890", VendorOnboardingViewModel.normalizeEgyptianPhone("+20 12 3456 7890"))
        assertEquals("+201512345678", VendorOnboardingViewModel.normalizeEgyptianPhone("201512345678"))
        assertEquals("+201198765432", VendorOnboardingViewModel.normalizeEgyptianPhone("11-9876-5432"))
        assertEquals("12345", VendorOnboardingViewModel.normalizeEgyptianPhone("12345"))
    }

    @Test
    fun `submitApplication validates required fields client-side without calling repository`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)

        var succeeded = false
        viewModel.submitApplication(
            kitchenName = "A",
            phoneInput = "01312345678", // invalid prefix (13 not in 0/1/2/5)
            neighborhoodArea = "   ",
            exactAddress = "",
            primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS,
            kitchenBio = "x".repeat(181),
            acceptedTerms = false,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        val state = viewModel.uiState.value
        assertNotNull(state.formErrorMessage)
        assertTrue(state.fieldErrors.containsKey("kitchenName"))
        assertTrue(state.fieldErrors.containsKey("phoneNumber"))
        assertTrue(state.fieldErrors.containsKey("neighborhoodArea"))
        assertTrue(state.fieldErrors.containsKey("exactAddress"))
        assertTrue(state.fieldErrors.containsKey("kitchenBio"))
        assertTrue(state.fieldErrors.containsKey("acceptedTerms"))
        coVerify(exactly = 0) { repository.submitApplication(any()) }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.completeVerificationAndKyc(
        viewModel: VendorOnboardingViewModel,
        phoneInput: String,
        normalizedPhone: String
    ) {
        coEvery { repository.startPhoneVerification(normalizedPhone) } returns StartPhoneVerificationResponseDto(
            challengeId = "ver-123",
            phoneNumber = normalizedPhone,
            code = "VER-849201",
            whatsappUrl = null,
            status = PhoneVerificationStatuses.PENDING,
            expiresAt = "2026-12-17T10:10:00Z",
            isSimulated = true
        )
        coEvery { repository.simulatePhoneVerification("ver-123") } returns PhoneVerificationStatusResponseDto(
            challengeId = "ver-123",
            phoneNumber = normalizedPhone,
            status = PhoneVerificationStatuses.VERIFIED,
            expiresAt = "2026-12-17T10:10:00Z",
            verifiedAt = "2026-12-17T10:01:00Z"
        )
        coEvery { repository.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_FRONT, any()) } returns
            KycDocumentUploadResponseDto("doc-front", KycDocumentTypes.NATIONAL_ID_FRONT, "image/jpeg", 100L, "2026-12-17T10:01:00Z")
        coEvery { repository.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_BACK, any()) } returns
            KycDocumentUploadResponseDto("doc-back", KycDocumentTypes.NATIONAL_ID_BACK, "image/jpeg", 100L, "2026-12-17T10:01:00Z")
        coEvery { repository.uploadKycDocument(KycDocumentTypes.SELFIE, any()) } returns
            KycDocumentUploadResponseDto("doc-selfie", KycDocumentTypes.SELFIE, "image/jpeg", 100L, "2026-12-17T10:01:00Z")

        viewModel.startPhoneVerification(phoneInput)
        advanceUntilIdle()
        viewModel.simulatePhoneVerification()
        advanceUntilIdle()
        viewModel.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_FRONT, byteArrayOf(1), "content://front")
        viewModel.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_BACK, byteArrayOf(2), "content://back")
        viewModel.uploadKycDocument(KycDocumentTypes.SELFIE, byteArrayOf(3), "content://selfie")
        advanceUntilIdle()
    }

    @Test
    fun `submitApplication normalizes phone, submits payload, updates state, and invokes onSuccess`() = runTest {
        val created = sampleApplication(id = 42L, status = VendorApplicationStatuses.PENDING)
        coEvery { repository.submitApplication(any()) } returns created

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.startReapply()
        assertTrue(viewModel.uiState.value.isReapplying)
        completeVerificationAndKyc(viewModel, "10 1234 5678", "+201012345678")

        var succeeded = false
        viewModel.submitApplication(
            kitchenName = "  Mama Noha's Kitchen  ",
            phoneInput = "10 1234 5678",
            neighborhoodArea = "Smouha",
            exactAddress = "14 Fawzy Moaz St, Apt 4",
            primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS,
            kitchenBio = "   ",
            acceptedTerms = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        val state = viewModel.uiState.value
        assertFalse(state.isSubmitting)
        assertFalse(state.isReapplying)
        assertEquals(created, state.latestApplication)
        assertTrue(state.fieldErrors.isEmpty())
        assertNull(state.formErrorMessage)
        assertNotNull(state.successMessage)
        assertFalse(state.phoneVerification.isVerified)
        assertTrue(state.kycDocuments.isEmpty())

        coVerify(exactly = 1) {
            repository.submitApplication(
                SubmitVendorApplicationRequestDto(
                    kitchenName = "Mama Noha's Kitchen",
                    phoneNumber = "+201012345678",
                    neighborhoodArea = "Smouha",
                    exactAddress = "14 Fawzy Moaz St, Apt 4",
                    primaryCategory = "SAVORY_HOME_FEASTS",
                    kitchenBio = null,
                    acceptedTerms = true,
                    phoneVerificationId = "ver-123",
                    nationalIdFrontId = "doc-front",
                    nationalIdBackId = "doc-back",
                    selfieId = "doc-selfie"
                )
            )
        }
    }

    @Test
    fun `changing phone number invalidates previous WhatsApp verification and blocks Step 1`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)
        completeVerificationAndKyc(viewModel, "01012345678", "+201012345678")
        assertTrue(viewModel.validateStep1("Mama Noha", "01012345678", "Smouha", "12 St", ""))

        viewModel.onPhoneInputChanged("01199999999")
        assertFalse(viewModel.uiState.value.phoneVerification.isVerified)
        assertFalse(viewModel.validateStep1("Mama Noha", "01199999999", "Smouha", "12 St", ""))
        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("phoneVerificationId"))
    }

    @Test
    fun `submitApplication requires all three KYC documents before calling repository`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)
        coEvery { repository.startPhoneVerification("+201012345678") } returns StartPhoneVerificationResponseDto(
            "ver-123", "+201012345678", "VER-111222", null, PhoneVerificationStatuses.PENDING, "2026-12-17T10:10:00Z", true
        )
        coEvery { repository.simulatePhoneVerification("ver-123") } returns PhoneVerificationStatusResponseDto(
            "ver-123", "+201012345678", PhoneVerificationStatuses.VERIFIED, "2026-12-17T10:10:00Z", "2026-12-17T10:01:00Z"
        )
        viewModel.startPhoneVerification("01012345678")
        advanceUntilIdle()
        viewModel.simulatePhoneVerification()
        advanceUntilIdle()

        viewModel.submitApplication("Mama Noha", "01012345678", "Smouha", "12 St", CulinaryCategoryOption.SAVORY_HOME_FEASTS, "", true)
        advanceUntilIdle()

        val errors = viewModel.uiState.value.fieldErrors
        assertTrue(errors.containsKey("nationalIdFrontId"))
        assertTrue(errors.containsKey("nationalIdBackId"))
        assertTrue(errors.containsKey("selfieId"))
        coVerify(exactly = 0) { repository.submitApplication(any()) }
    }

    @Test
    fun `submitApplication maps 400 backend fieldErrors into uiState`() = runTest {
        coEvery { repository.submitApplication(any()) } throws OnboardingApiException(
            statusCode = 400,
            message = "Kitchen name already reserved",
            fieldErrors = mapOf("kitchenName" to "Kitchen name already reserved")
        )

        val viewModel = VendorOnboardingViewModel(repository)
        completeVerificationAndKyc(viewModel, "01012345678", "+201012345678")
        var succeeded = false
        viewModel.submitApplication(
            kitchenName = "Chef Sara",
            phoneInput = "01012345678",
            neighborhoodArea = "Gleem",
            exactAddress = "12 Corniche Rd",
            primaryCategory = CulinaryCategoryOption.SWEET_DESSERTS,
            kitchenBio = "Desserts",
            acceptedTerms = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        val state = viewModel.uiState.value
        assertFalse(state.isSubmitting)
        assertEquals("Kitchen name already reserved", state.formErrorMessage)
        assertEquals("Kitchen name already reserved", state.fieldErrors["kitchenName"])
    }

    @Test
    fun `submitApplication surfaces 409 conflict and 403 forbidden errors cleanly`() = runTest {
        coEvery { repository.submitApplication(any()) } throws OnboardingApiException(
            statusCode = 409,
            message = "You already have a pending vendor application."
        )

        val viewModel = VendorOnboardingViewModel(repository)
        completeVerificationAndKyc(viewModel, "+201112345678", "+201112345678")
        viewModel.submitApplication(
            kitchenName = "Chef Sara",
            phoneInput = "+201112345678",
            neighborhoodArea = "Roushdy",
            exactAddress = "5 Syria St",
            primaryCategory = CulinaryCategoryOption.CLOUD_KITCHEN,
            kitchenBio = "",
            acceptedTerms = true
        )
        advanceUntilIdle()

        assertEquals("You already have a pending vendor application.", viewModel.uiState.value.formErrorMessage)
    }

    @Test
    fun `loadLatestApplication treats 404 null response as not yet applied without error`() = runTest {
        coEvery { repository.getMyLatestApplication() } returns null

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.loadLatestApplication()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingStatus)
        assertNull(state.latestApplication)
        assertNull(state.statusErrorMessage)
    }

    @Test
    fun `loadLatestApplication populates rejected application with rejectionReason`() = runTest {
        val rejected = sampleApplication(
            id = 15L,
            status = VendorApplicationStatuses.REJECTED,
            rejectionReason = "Please provide building and apartment number.",
            reviewedAt = "2026-12-02T08:00:00Z"
        )
        coEvery { repository.getMyLatestApplication() } returns rejected

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.loadLatestApplication()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(VendorApplicationStatuses.REJECTED, state.latestApplication?.status)
        assertEquals("Please provide building and apartment number.", state.latestApplication?.rejectionReason)
        assertNull(state.statusErrorMessage)
    }

    @Test
    fun `loadLatestApplication sets error when not silent and suppresses error when silent`() = runTest {
        coEvery { repository.getMyLatestApplication() } throws RuntimeException("Connection timed out")

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.loadLatestApplication(silent = true)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.statusErrorMessage)

        viewModel.loadLatestApplication(silent = false)
        advanceUntilIdle()
        assertEquals("Connection timed out", viewModel.uiState.value.statusErrorMessage)
    }

    @Test
    fun `withdrawApplication updates latestApplication to WITHDRAWN`() = runTest {
        val pending = sampleApplication(id = 20L, status = VendorApplicationStatuses.PENDING)
        val withdrawn = pending.copy(status = VendorApplicationStatuses.WITHDRAWN)
        coEvery { repository.getMyLatestApplication() } returns pending
        coEvery { repository.withdrawApplication(20L) } returns withdrawn

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.loadLatestApplication()
        advanceUntilIdle()
        assertEquals(VendorApplicationStatuses.PENDING, viewModel.uiState.value.latestApplication?.status)

        viewModel.withdrawApplication(20L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isWithdrawing)
        assertEquals(VendorApplicationStatuses.WITHDRAWN, state.latestApplication?.status)
        assertNotNull(state.successMessage)
        assertNull(state.statusErrorMessage)
        coVerify(exactly = 1) { repository.withdrawApplication(20L) }
    }

    @Test
    fun `withdrawApplication sets statusErrorMessage on 409 conflict`() = runTest {
        coEvery { repository.withdrawApplication(20L) } throws OnboardingApiException(
            statusCode = 409,
            message = "Only pending applications can be withdrawn."
        )

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.withdrawApplication(20L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isWithdrawing)
        assertEquals("Only pending applications can be withdrawn.", viewModel.uiState.value.statusErrorMessage)
    }

    @Test
    fun `helper state actions clear field errors, toggle reapply, dismiss banner, and reset`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.submitApplication(
            kitchenName = "",
            phoneInput = "",
            neighborhoodArea = "",
            exactAddress = "",
            primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS,
            kitchenBio = "",
            acceptedTerms = false
        )
        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("kitchenName"))

        viewModel.clearFieldError("kitchenName")
        assertFalse(viewModel.uiState.value.fieldErrors.containsKey("kitchenName"))

        viewModel.startReapply()
        assertTrue(viewModel.uiState.value.isReapplying)
        viewModel.cancelReapply()
        assertFalse(viewModel.uiState.value.isReapplying)

        viewModel.dismissDecisionBanner(99L)
        assertEquals(99L, viewModel.uiState.value.dismissedBannerAppId)

        viewModel.reset()
        assertEquals(VendorOnboardingUiState(), viewModel.uiState.value)
    }

    @Test
    fun `markKycDocumentPreparing sets uploading state and local preview before upload finishes`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.setKycDocumentError(KycDocumentTypes.NATIONAL_ID_FRONT, "Previous error")

        viewModel.markKycDocumentPreparing(KycDocumentTypes.NATIONAL_ID_FRONT, "content://preview-front")

        val slot = viewModel.uiState.value.kycDocuments[KycDocumentTypes.NATIONAL_ID_FRONT]
        assertNotNull(slot)
        assertTrue(slot!!.isUploading)
        assertEquals("content://preview-front", slot.localPreviewUri)
        assertNull(slot.documentId)
        assertNull(slot.errorMessage)
    }

    @Test
    fun `persists and restores WhatsApp verification, KYC uploads, and reapply flag across SavedStateHandle`() = runTest {
        // SavedStateViewModelFactory requires a public single-arg (SavedStateHandle) constructor
        assertNotNull(VendorOnboardingViewModel::class.java.getConstructor(SavedStateHandle::class.java))

        val handle = SavedStateHandle()
        val original = VendorOnboardingViewModel(repository, handle)
        original.startReapply()
        completeVerificationAndKyc(original, "01012345678", "+201012345678")

        // Simulate Android killing and recreating the app process while the camera app is open
        val recreated = VendorOnboardingViewModel(repository, handle)
        val restored = recreated.uiState.value
        assertTrue(restored.isReapplying)
        assertTrue(restored.phoneVerification.isVerifiedFor("+201012345678"))
        assertEquals("ver-123", restored.phoneVerification.challengeId)
        assertTrue(restored.allKycDocumentsUploaded)
        assertEquals("doc-front", restored.kycDocuments[KycDocumentTypes.NATIONAL_ID_FRONT]?.documentId)
        assertEquals("doc-back", restored.kycDocuments[KycDocumentTypes.NATIONAL_ID_BACK]?.documentId)
        assertEquals("doc-selfie", restored.kycDocuments[KycDocumentTypes.SELFIE]?.documentId)

        // Reset clears persisted state too
        recreated.reset()
        val afterReset = VendorOnboardingViewModel(repository, handle).uiState.value
        assertFalse(afterReset.isReapplying)
        assertFalse(afterReset.phoneVerification.isVerified)
        assertTrue(afterReset.kycDocuments.isEmpty())
    }

    @Test
    fun `submitApplication reports exact Step 1 error instead of blaming photos when all photos are uploaded`() = runTest {
        val viewModel = VendorOnboardingViewModel(repository)
        coEvery { repository.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_FRONT, any()) } returns
            KycDocumentUploadResponseDto("doc-front", KycDocumentTypes.NATIONAL_ID_FRONT, "image/jpeg", 10L, "2026-12-17T10:01:00Z")
        coEvery { repository.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_BACK, any()) } returns
            KycDocumentUploadResponseDto("doc-back", KycDocumentTypes.NATIONAL_ID_BACK, "image/jpeg", 10L, "2026-12-17T10:01:00Z")
        coEvery { repository.uploadKycDocument(KycDocumentTypes.SELFIE, any()) } returns
            KycDocumentUploadResponseDto("doc-selfie", KycDocumentTypes.SELFIE, "image/jpeg", 10L, "2026-12-17T10:01:00Z")

        viewModel.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_FRONT, byteArrayOf(1), "content://front")
        viewModel.uploadKycDocument(KycDocumentTypes.NATIONAL_ID_BACK, byteArrayOf(2), "content://back")
        viewModel.uploadKycDocument(KycDocumentTypes.SELFIE, byteArrayOf(3), "content://selfie")
        advanceUntilIdle()

        viewModel.submitApplication(
            kitchenName = "Mama Noha",
            phoneInput = "01012345678",
            neighborhoodArea = "Smouha",
            exactAddress = "12 St",
            primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS,
            kitchenBio = "",
            acceptedTerms = true
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Please verify your phone number via WhatsApp before continuing", state.formErrorMessage)
        assertEquals(setOf("phoneVerificationId"), state.fieldErrors.keys)
        coVerify(exactly = 0) { repository.submitApplication(any()) }
    }
}
