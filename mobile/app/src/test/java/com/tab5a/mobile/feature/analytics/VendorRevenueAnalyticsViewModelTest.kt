package com.tab5a.mobile.feature.analytics

import com.google.gson.Gson
import com.tab5a.mobile.core.network.AnalyticsPeriodDto
import com.tab5a.mobile.core.network.RevenueOverTimeResponseDto
import com.tab5a.mobile.core.network.RevenueBucketDto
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VendorRevenueAnalyticsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorAnalyticsRepository
    private lateinit var viewModel: VendorAnalyticsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk()
        viewModel = VendorAnalyticsViewModel(repository)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `revenue request carries date period and granularity and updates chart state`() = runTest {
        val response = RevenueOverTimeResponseDto(
            AnalyticsPeriodDto(30, "2026-11-19", "2026-12-18"), "MONTHLY", 120.5, 2,
            listOf(RevenueBucketDto("Dec", "2026-12-01", "2026-12-18", 2, 120.5))
        )
        coEvery { repository.getRevenueOverTime(30, "MONTHLY") } returns response

        viewModel.loadRevenueOverTime(30, "MONTHLY")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.revenueOverTime.isLoading)
        assertEquals("MONTHLY", viewModel.uiState.value.revenueGranularity)
        assertEquals(120.5, viewModel.uiState.value.revenueOverTime.data?.totalRevenue ?: 0.0, 0.001)
        coVerify(exactly = 1) { repository.getRevenueOverTime(30, "MONTHLY") }
    }

    @Test fun `revenue response parses buckets from backend json`() {
        val json = """{"period":{"periodDays":7,"startDate":"2026-12-12","endDate":"2026-12-18"},"granularity":"DAILY","totalRevenue":45.25,"orderCount":1,"buckets":[{"label":"Dec 18","startDate":"2026-12-18","endDate":"2026-12-18","orderCount":1,"revenue":45.25}]}"""
        val parsed = Gson().fromJson(json, RevenueOverTimeResponseDto::class.java)
        assertEquals(45.25, parsed.buckets.single().revenue, 0.001)
        assertEquals("DAILY", parsed.granularity)
    }

    @Test fun `revenue load exposes recoverable error and rejects unsupported selectors`() = runTest {
        coEvery { repository.getRevenueOverTime(7, "DAILY") } throws java.io.IOException("offline")

        viewModel.loadRevenueOverTime(7, "DAILY")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.revenueOverTime.isLoading)
        assertEquals("Check your connection and try again.", viewModel.uiState.value.revenueOverTime.errorMessage)

        viewModel.loadRevenueOverTime(7, "YEARLY")
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.getRevenueOverTime(any(), any()) }
    }
}
