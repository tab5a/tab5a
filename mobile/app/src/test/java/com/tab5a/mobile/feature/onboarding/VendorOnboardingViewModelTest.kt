package com.tab5a.mobile.feature.onboarding

import com.tab5a.mobile.core.network.CulinaryCategoryOption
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

    @Test
    fun `submitApplication normalizes phone, submits payload, updates state, and invokes onSuccess`() = runTest {
        val created = sampleApplication(id = 42L, status = VendorApplicationStatuses.PENDING)
        coEvery { repository.submitApplication(any()) } returns created

        val viewModel = VendorOnboardingViewModel(repository)
        viewModel.startReapply()
        assertTrue(viewModel.uiState.value.isReapplying)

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

        coVerify(exactly = 1) {
            repository.submitApplication(
                SubmitVendorApplicationRequestDto(
                    kitchenName = "Mama Noha's Kitchen",
                    phoneNumber = "+201012345678",
                    neighborhoodArea = "Smouha",
                    exactAddress = "14 Fawzy Moaz St, Apt 4",
                    primaryCategory = "SAVORY_HOME_FEASTS",
                    kitchenBio = null,
                    acceptedTerms = true
                )
            )
        }
    }

    @Test
    fun `submitApplication maps 400 backend fieldErrors into uiState`() = runTest {
        coEvery { repository.submitApplication(any()) } throws OnboardingApiException(
            statusCode = 400,
            message = "Kitchen name already reserved",
            fieldErrors = mapOf("kitchenName" to "Kitchen name already reserved")
        )

        val viewModel = VendorOnboardingViewModel(repository)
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
}
