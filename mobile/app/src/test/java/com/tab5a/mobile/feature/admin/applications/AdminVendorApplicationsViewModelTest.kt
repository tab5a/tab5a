package com.tab5a.mobile.feature.admin.applications

import com.tab5a.mobile.core.network.AdminVendorApplicationDetailDto
import com.tab5a.mobile.core.network.AdminVendorApplicationPageResponseDto
import com.tab5a.mobile.core.network.AdminVendorApplicationSummaryDto
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.data.repository.AdminVendorApplicationsRepository
import com.tab5a.mobile.data.repository.OnboardingApiException
import com.tab5a.mobile.feature.admin.applications.ui.formatReviewerLabel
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
class AdminVendorApplicationsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: AdminVendorApplicationsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleSummary(
        id: Long = 101L,
        kitchenName: String = "Nonna's Mahshi House",
        status: String = VendorApplicationStatuses.PENDING
    ) = AdminVendorApplicationSummaryDto(
        applicationId = id,
        userId = 50L + id,
        applicantName = "Noha Mansour",
        applicantEmail = "noha@tab5a.eg",
        kitchenName = kitchenName,
        neighborhoodArea = "Smouha",
        primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue,
        status = status,
        submittedAt = "2026-12-01T09:30:00Z",
        reviewedAt = if (status != VendorApplicationStatuses.PENDING) "2026-12-02T12:00:00Z" else null,
        reviewedByAdminId = if (status != VendorApplicationStatuses.PENDING) 1L else null,
        reviewedByAdminName = if (status != VendorApplicationStatuses.PENDING) "Admin Lead" else null
    )

    private fun sampleDetail(
        id: Long = 101L,
        status: String = VendorApplicationStatuses.PENDING,
        rejectionReason: String? = null
    ) = AdminVendorApplicationDetailDto(
        applicationId = id,
        userId = 50L + id,
        applicantName = "Noha Mansour",
        applicantEmail = "noha@tab5a.eg",
        applicantRole = "CUSTOMER",
        kitchenName = "Nonna's Mahshi House",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "14 Fawzy Moaz St, Floor 4, Apt 12",
        primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue,
        kitchenBio = "Traditional Alexandrian dishes.",
        acceptedTerms = true,
        status = status,
        submittedAt = "2026-12-01T09:30:00Z",
        reviewedByAdminId = if (status != VendorApplicationStatuses.PENDING) 1L else null,
        reviewedByAdminName = if (status != VendorApplicationStatuses.PENDING) "Admin Lead" else null,
        reviewedAt = if (status != VendorApplicationStatuses.PENDING) "2026-12-02T12:00:00Z" else null,
        rejectionReason = rejectionReason
    )

    @Test
    fun `loadApplications populates queue items, pagination, and tab counts`() = runTest {
        val page0 = AdminVendorApplicationPageResponseDto(
            content = listOf(sampleSummary(101L), sampleSummary(102L, "Sweet Alexandria")),
            page = 0,
            size = 20,
            totalElements = 2,
            totalPages = 1,
            hasNext = false,
            pendingCount = 5,
            approvedCount = 12,
            rejectedCount = 3
        )
        coEvery {
            repository.listApplications(
                status = VendorApplicationStatuses.PENDING,
                neighborhood = null,
                category = null,
                search = null,
                page = 0,
                size = 20
            )
        } returns page0

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.loadApplications()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(2, state.items.size)
        assertEquals(5L, state.pendingCount)
        assertEquals(12L, state.approvedCount)
        assertEquals(3L, state.rejectedCount)
        assertFalse(state.hasNext)
        assertNull(state.items.first().reviewedByAdminId)
        assertNull(state.items.first().reviewedByAdminName)
        assertNull(state.items.first().reviewedAt)
    }

    @Test
    fun `loadApplications retains reviewer metadata for decided applications`() = runTest {
        val approved = sampleSummary(101L, status = VendorApplicationStatuses.APPROVED)
        coEvery {
            repository.listApplications(any(), any(), any(), any(), any(), any())
        } returns AdminVendorApplicationPageResponseDto(content = listOf(approved))

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.loadApplications()
        advanceUntilIdle()

        val loaded = viewModel.uiState.value.items.single()
        assertEquals(1L, loaded.reviewedByAdminId)
        assertEquals("Admin Lead", loaded.reviewedByAdminName)
        assertEquals("2026-12-02T12:00:00Z", loaded.reviewedAt)
    }

    @Test
    fun `formatReviewerLabel includes reviewer name and ID with safe fallbacks`() {
        assertEquals("Admin Lead (#7)", formatReviewerLabel("Admin Lead", 7L))
        assertEquals("Admin #7", formatReviewerLabel(null, 7L))
        assertEquals("admin@example.com", formatReviewerLabel("admin@example.com", null))
        assertNull(formatReviewerLabel(null, null))
    }

    @Test
    fun `filter and search actions query repository with exact params and clearFilters resets them`() = runTest {
        coEvery {
            repository.listApplications(any(), any(), any(), any(), any(), any())
        } returns AdminVendorApplicationPageResponseDto()

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.selectStatus(VendorApplicationStatuses.APPROVED)
        advanceUntilIdle()

        viewModel.selectNeighborhood("Gleem")
        advanceUntilIdle()

        viewModel.selectCategory(CulinaryCategoryOption.SWEET_DESSERTS.apiValue)
        advanceUntilIdle()

        viewModel.onSearchQueryChange("  Noha  ")
        viewModel.submitSearch()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repository.listApplications(
                status = VendorApplicationStatuses.APPROVED,
                neighborhood = "Gleem",
                category = "SWEET_DESSERTS",
                search = "Noha",
                page = 0,
                size = 20
            )
        }

        viewModel.clearFilters()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.selectedNeighborhood)
        assertNull(viewModel.uiState.value.selectedCategory)
        assertEquals("", viewModel.uiState.value.searchQuery)
        coVerify(exactly = 2) {
            repository.listApplications(
                status = VendorApplicationStatuses.APPROVED,
                neighborhood = null,
                category = null,
                search = null,
                page = 0,
                size = 20
            )
        }
    }

    @Test
    fun `loadApplications loadNextPage appends distinct page 1 items and ignores when hasNext is false`() = runTest {
        val page0 = AdminVendorApplicationPageResponseDto(
            content = listOf(sampleSummary(1L)),
            page = 0,
            size = 20,
            totalElements = 2,
            totalPages = 2,
            hasNext = true,
            pendingCount = 2
        )
        val page1 = AdminVendorApplicationPageResponseDto(
            content = listOf(sampleSummary(1L), sampleSummary(2L, "Alex Cloud Hub")),
            page = 1,
            size = 20,
            totalElements = 2,
            totalPages = 2,
            hasNext = false,
            pendingCount = 2
        )
        coEvery {
            repository.listApplications(VendorApplicationStatuses.PENDING, null, null, null, 0, 20)
        } returns page0
        coEvery {
            repository.listApplications(VendorApplicationStatuses.PENDING, null, null, null, 1, 20)
        } returns page1

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.loadApplications()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.items.size)
        assertTrue(viewModel.uiState.value.hasNext)

        viewModel.loadApplications(loadNextPage = true)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.items.size)
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.items.map { it.applicationId })
        assertFalse(viewModel.uiState.value.hasNext)

        // second loadNextPage should be a no-op since hasNext is false
        viewModel.loadApplications(loadNextPage = true)
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.listApplications(any(), any(), any(), any(), 1, 20) }
    }

    @Test
    fun `openApplicationDetail loads full detail including private exactAddress and dismissDetail clears it`() = runTest {
        val detail = sampleDetail(101L)
        coEvery { repository.getApplicationDetail(101L) } returns detail

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.openApplicationDetail(101L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingDetail)
        assertNull(state.detailErrorMessage)
        assertEquals("14 Fawzy Moaz St, Floor 4, Apt 12", state.selectedDetail?.exactAddress)

        viewModel.dismissDetail()
        assertNull(viewModel.uiState.value.selectedDetail)
    }

    @Test
    fun `openApplicationDetail exposes error message on 404 or 403`() = runTest {
        coEvery { repository.getApplicationDetail(999L) } throws OnboardingApiException(
            statusCode = 404,
            message = "Vendor application not found."
        )

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.openApplicationDetail(999L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoadingDetail)
        assertEquals("Vendor application not found.", viewModel.uiState.value.detailErrorMessage)
    }

    @Test
    fun `approveApplication calls decideApplication APPROVED, updates detail, and refreshes queue`() = runTest {
        val initialDetail = sampleDetail(101L, VendorApplicationStatuses.PENDING)
        val approvedDetail = sampleDetail(101L, VendorApplicationStatuses.APPROVED)
        coEvery { repository.getApplicationDetail(101L) } returns initialDetail
        coEvery { repository.decideApplication(101L, VendorApplicationStatuses.APPROVED, null) } returns approvedDetail
        coEvery {
            repository.listApplications(any(), any(), any(), any(), any(), any())
        } returns AdminVendorApplicationPageResponseDto(pendingCount = 0, approvedCount = 1)

        val viewModel = AdminVendorApplicationsViewModel(repository)
        viewModel.openApplicationDetail(101L)
        advanceUntilIdle()

        viewModel.approveApplication(101L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isDeciding)
        assertEquals(VendorApplicationStatuses.APPROVED, state.selectedDetail?.status)
        assertTrue(state.actionFeedbackMessage?.contains("approved") == true)
        assertEquals(1L, state.approvedCount)
        coVerify(exactly = 1) { repository.decideApplication(101L, VendorApplicationStatuses.APPROVED, null) }
        coVerify(exactly = 1) { repository.listApplications(any(), any(), any(), any(), 0, 20) }
    }

    @Test
    fun `approveApplication exposes conflict and access errors for confirmation dialog`() = runTest {
        val failures = listOf(
            OnboardingApiException(409, "This application has already been decided or cannot be updated."),
            OnboardingApiException(403, "Admin access is required to review applications."),
            IllegalStateException("Network unavailable")
        )

        failures.forEach { failure ->
            coEvery {
                repository.decideApplication(101L, VendorApplicationStatuses.APPROVED, null)
            } throws failure

            val viewModel = AdminVendorApplicationsViewModel(repository)
            viewModel.approveApplication(101L)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isDeciding)
            assertEquals(failure.message, viewModel.uiState.value.decisionErrorMessage)
        }
    }

    @Test
    fun `rejectApplication validates blank and over-500-char reason without calling repository`() = runTest {
        val viewModel = AdminVendorApplicationsViewModel(repository)
        var succeeded = false

        viewModel.rejectApplication(101L, "   ") { succeeded = true }
        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.decisionErrorMessage)

        viewModel.clearDecisionError()
        assertNull(viewModel.uiState.value.decisionErrorMessage)

        viewModel.rejectApplication(101L, "a".repeat(501)) { succeeded = true }
        assertFalse(succeeded)
        assertTrue(viewModel.uiState.value.decisionErrorMessage?.contains("500") == true)

        coVerify(exactly = 0) { repository.decideApplication(any(), any(), any()) }
    }

    @Test
    fun `rejectApplication trims reason, invokes onSuccess, updates state, and refreshes queue`() = runTest {
        val rejectedDetail = sampleDetail(
            id = 101L,
            status = VendorApplicationStatuses.REJECTED,
            rejectionReason = "Address incomplete"
        )
        coEvery {
            repository.decideApplication(101L, VendorApplicationStatuses.REJECTED, "Address incomplete")
        } returns rejectedDetail
        coEvery {
            repository.listApplications(any(), any(), any(), any(), any(), any())
        } returns AdminVendorApplicationPageResponseDto(pendingCount = 0, rejectedCount = 1)

        val viewModel = AdminVendorApplicationsViewModel(repository)
        var succeeded = false
        viewModel.rejectApplication(101L, "  Address incomplete  ") { succeeded = true }
        advanceUntilIdle()

        assertTrue(succeeded)
        assertFalse(viewModel.uiState.value.isDeciding)
        assertTrue(viewModel.uiState.value.actionFeedbackMessage?.contains("declined") == true)
        assertEquals(1L, viewModel.uiState.value.rejectedCount)
        coVerify(exactly = 1) {
            repository.decideApplication(101L, VendorApplicationStatuses.REJECTED, "Address incomplete")
        }
    }

    @Test
    fun `rejectApplication sets decisionErrorMessage on 409 conflict`() = runTest {
        coEvery {
            repository.decideApplication(101L, VendorApplicationStatuses.REJECTED, "Duplicate")
        } throws OnboardingApiException(
            statusCode = 409,
            message = "This application has already been decided or cannot be updated."
        )

        val viewModel = AdminVendorApplicationsViewModel(repository)
        var succeeded = false
        viewModel.rejectApplication(101L, "Duplicate") { succeeded = true }
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals(
            "This application has already been decided or cannot be updated.",
            viewModel.uiState.value.decisionErrorMessage
        )
    }
}
