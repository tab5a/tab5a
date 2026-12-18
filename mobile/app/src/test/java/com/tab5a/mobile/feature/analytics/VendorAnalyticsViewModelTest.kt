package com.tab5a.mobile.feature.analytics

import com.tab5a.mobile.core.network.VendorAnalyticsOverviewResponseDto
import com.tab5a.mobile.data.repository.VendorAnalyticsRepository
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VendorAnalyticsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: VendorAnalyticsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadOverview ignores invalid period and loads MOM and YOY`() = runTest {
        coEvery { repo.getOverview("MOM") } returns VendorAnalyticsOverviewResponseDto(period = "MOM", totalRevenue = 1200.0, hasCostData = false)
        coEvery { repo.getOverview("YOY") } returns VendorAnalyticsOverviewResponseDto(period = "YOY", totalRevenue = 14000.0, hasCostData = true, netProfit = 5000.0)

        val vm = VendorAnalyticsViewModel(repo)
        vm.loadOverview("WEEK")
        advanceUntilIdle()
        coVerify(exactly = 0) { repo.getOverview(any()) }

        vm.loadOverview("MOM")
        advanceUntilIdle()
        assertEquals(1200.0, vm.uiState.value.overview?.totalRevenue)
        assertFalse(vm.uiState.value.overview!!.hasCostData)

        vm.loadOverview("yoy")
        advanceUntilIdle()
        assertEquals("YOY", vm.uiState.value.overviewPeriod)
        assertEquals(5000.0, vm.uiState.value.overview?.netProfit)
    }

    @Test
    fun `loadOverview exposes friendly error on failure and clears on reset`() = runTest {
        coEvery { repo.getOverview("MOM") } throws RuntimeException("boom")
        val vm = VendorAnalyticsViewModel(repo)
        vm.loadOverview("MOM")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.overviewError)

        vm.reset()
        assertNull(vm.uiState.value.overviewError)
        assertNull(vm.uiState.value.overview)
    }
}
