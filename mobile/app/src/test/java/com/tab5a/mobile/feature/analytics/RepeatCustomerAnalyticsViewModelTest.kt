package com.tab5a.mobile.feature.analytics

import com.google.gson.Gson
import com.tab5a.mobile.core.network.AnalyticsPeriodDto
import com.tab5a.mobile.core.network.CustomerRateTrendDto
import com.tab5a.mobile.core.network.RepeatCustomerRateResponseDto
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
class RepeatCustomerAnalyticsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorAnalyticsRepository
    private lateinit var viewModel: VendorAnalyticsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk()
        viewModel = VendorAnalyticsViewModel(repository)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `repeat rate request exposes customer totals and trend`() = runTest {
        val period = AnalyticsPeriodDto(7, "2026-12-12", "2026-12-18")
        coEvery { repository.getRepeatCustomerRate(7) } returns RepeatCustomerRateResponseDto(
            period, 2, 4, 50.0,
            listOf(CustomerRateTrendDto("Dec 18", "2026-12-18", "2026-12-18", 2, 4, 50.0))
        )

        viewModel.loadRepeatCustomerRate(7)
        advanceUntilIdle()

        val state = viewModel.uiState.value.repeatCustomerRate
        assertFalse(state.isLoading)
        assertEquals(2L, state.data?.repeatCustomerCount)
        assertEquals(4L, state.data?.totalCustomerCount)
        assertEquals(50.0, state.data?.trend?.single()?.repeatRatePercent ?: 0.0, 0.001)
        coVerify(exactly = 1) { repository.getRepeatCustomerRate(7) }
    }

    @Test fun `repeat rate response parses from backend json`() {
        val json = """{"period":{"periodDays":7,"startDate":"2026-12-12","endDate":"2026-12-18"},"repeatCustomerCount":1,"totalCustomerCount":2,"repeatRatePercent":50.0,"trend":[]}"""
        val parsed = Gson().fromJson(json, RepeatCustomerRateResponseDto::class.java)
        assertEquals(1L, parsed.repeatCustomerCount)
        assertEquals(50.0, parsed.repeatRatePercent, 0.001)
    }

    @Test fun `repeat rate exposes API failures as retryable state`() = runTest {
        coEvery { repository.getRepeatCustomerRate(30) } throws java.io.IOException("offline")

        viewModel.loadRepeatCustomerRate(30)
        advanceUntilIdle()

        val state = viewModel.uiState.value.repeatCustomerRate
        assertFalse(state.isLoading)
        assertEquals("Check your connection and try again.", state.errorMessage)
    }
}
