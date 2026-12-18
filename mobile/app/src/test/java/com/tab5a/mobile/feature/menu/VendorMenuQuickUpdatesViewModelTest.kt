package com.tab5a.mobile.feature.menu

import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.data.repository.VendorMenuRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class VendorMenuQuickUpdatesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-12-18T12:00:00Z")
    private lateinit var repo: VendorMenuRepository

    private val dish = MenuItemDto(
        id = 1L, name = "Tagine", description = "", price = 190.0, category = "Single Portions",
        maxQuantityPerOrder = null, isSoldOut = false, isAvailable = true, version = 2L,
        createdAt = "2026-12-01T00:00:00Z", updatedAt = "2026-12-01T00:00:00Z"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = mockk()
        coEvery { repo.getCategories() } returns listOf("Single Portions", "Trays & Feasts")
        coEvery { repo.getMenuItems() } returns listOf(dish)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `toggleAvailability rolls back optimistic state on failure`() = runTest {
        coEvery { repo.updateAvailability(1L, false) } throws RuntimeException("Network down")
        val vm = VendorMenuViewModel(repo) { now }
        advanceUntilIdle()

        vm.toggleAvailability(1L, false)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.items.single().isAvailable)
        assertEquals("Network down", vm.uiState.value.errorMessage)
    }

    @Test
    fun `updateQuickPrice and updateQuickOffer validate inputs before calling repository`() = runTest {
        val vm = VendorMenuViewModel(repo) { now }
        advanceUntilIdle()

        var priceErr: String? = null
        vm.updateQuickPrice(1L, "-5", 2L, onError = { priceErr = it })
        assertNotNull(priceErr)

        var offerErr: String? = null
        vm.updateQuickOffer(1L, 190.0, "200", "", 2L, onError = { offerErr = it })
        assertNotNull(offerErr)
        coVerify(exactly = 0) { repo.updatePrice(any(), any(), any()) }
        coVerify(exactly = 0) { repo.updateOffer(any(), any(), any(), any()) }

        coEvery { repo.updatePrice(1L, 210.0, 2L) } returns dish.copy(price = 210.0, version = 3L)
        var ok = false
        vm.updateQuickPrice(1L, "210", 2L, onSuccess = { ok = true })
        advanceUntilIdle()
        assertTrue(ok)
        assertEquals(210.0, vm.uiState.value.items.single().price, 0.001)
    }
}
