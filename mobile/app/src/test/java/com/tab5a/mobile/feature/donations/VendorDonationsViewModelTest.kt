package com.tab5a.mobile.feature.donations

import androidx.lifecycle.SavedStateHandle
import com.tab5a.mobile.core.network.CharityPartnerDto
import com.tab5a.mobile.core.network.DonationBatchDto
import com.tab5a.mobile.core.network.DonationImpactDto
import com.tab5a.mobile.core.network.DonationPageDto
import com.tab5a.mobile.data.repository.VendorDonationsRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class VendorDonationsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-18T12:00:00Z") // 14:00 Cairo
    private lateinit var repo: VendorDonationsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = mockk()
        coEvery { repo.getImpact() } returns DonationImpactDto(mealsDonated = 20, familiesFed = 5, activeToday = 1)
        coEvery { repo.listCharityPartners() } returns listOf(
            CharityPartnerDto(id = 1L, name = "Resala", branchArea = "Sidi Gaber", distanceKm = 1.2)
        )
        coEvery { repo.listDonations(any(), any(), any()) } returns DonationPageDto(activeCount = 1, completedCount = 2)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `validateDraft rejects missing safety confirmation, empty title, and invalid pickup window`() {
        val base = DonationFormDraft(
            title = "Molokhia",
            quantity = 4,
            pickupDateIso = "2026-12-18",
            startTimeHm = "16:00",
            endTimeHm = "17:00",
            safetyConfirmed = true
        )
        assertNull(VendorDonationsViewModel.validateDraft(base, now))
        assertNotNull(VendorDonationsViewModel.validateDraft(base.copy(title = "   "), now))
        assertNotNull(VendorDonationsViewModel.validateDraft(base.copy(safetyConfirmed = false), now))
        assertNotNull(VendorDonationsViewModel.validateDraft(base.copy(startTimeHm = "17:00", endTimeHm = "16:00"), now))
        assertNotNull(VendorDonationsViewModel.validateDraft(base.copy(pickupDateIso = "2026-12-17"), now))
        assertNotNull(VendorDonationsViewModel.validateDraft(base.copy(recipientType = "SPECIFIC_PARTNER", partnerId = null), now))
    }

    @Test
    fun `draft state survives SavedStateHandle recreation`() {
        val handle = SavedStateHandle()
        val vm1 = VendorDonationsViewModel(handle, repo) { now }
        vm1.startNewDraft(DonationSource.CUSTOM)
        vm1.updateDraft { it.copy(title = "Vine Leaves", quantity = 3, unit = DonationUnitOption.TRAYS, safetyConfirmed = true) }

        val vm2 = VendorDonationsViewModel(handle, repo) { now }
        val restored = vm2.uiState.value.draft
        assertEquals("Vine Leaves", restored.title)
        assertEquals(3, restored.quantity)
        assertEquals(DonationUnitOption.TRAYS, restored.unit)
        assertTrue(restored.safetyConfirmed)
    }

    @Test
    fun `submitDraft creates donation and reloads hub`() = runTest {
        val created = DonationBatchDto(
            id = 42L, title = "Vine Leaves", quantity = 2, unit = "TRAYS", estimatedMeals = 10,
            recipientType = "NEAREST_CHARITY", pickupStart = "2026-12-18T14:30:00Z",
            pickupEnd = "2026-12-18T15:30:00Z", handoffMode = "PICKUP", status = "AWAITING_PICKUP"
        )
        coEvery { repo.createDonation(any()) } returns created

        val vm = VendorDonationsViewModel(SavedStateHandle(), repo) { now }
        vm.startNewDraft(DonationSource.CUSTOM)
        vm.updateDraft {
            it.copy(title = "Vine Leaves", quantity = 2, unit = DonationUnitOption.TRAYS, safetyConfirmed = true)
        }
        var succeeded = false
        vm.submitDraft(photo = null) { succeeded = true }
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(vm.uiState.value.formError)
        coVerify(exactly = 1) { repo.createDonation(any()) }
    }

    @Test
    fun `markHandedOver calls repository and refreshes impact`() = runTest {
        coEvery { repo.markHandedOver(9L) } returns DonationBatchDto(
            id = 9L, title = "Meal", quantity = 4, unit = "PORTIONS",
            recipientType = "LOCAL_NEIGHBORS", pickupStart = "2026-12-18T14:00:00Z",
            pickupEnd = "2026-12-18T15:00:00Z", handoffMode = "PICKUP", status = "COMPLETED"
        )
        val vm = VendorDonationsViewModel(SavedStateHandle(), repo) { now }
        vm.markHandedOver(9L)
        advanceUntilIdle()

        coVerify(exactly = 1) { repo.markHandedOver(9L) }
        coVerify(atLeast = 1) { repo.getImpact() }
    }
}
