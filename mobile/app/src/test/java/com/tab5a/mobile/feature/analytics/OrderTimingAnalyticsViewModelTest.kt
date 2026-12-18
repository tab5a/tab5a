package com.tab5a.mobile.feature.analytics

import com.google.gson.Gson
import com.tab5a.mobile.core.network.AnalyticsPeriodDto
import com.tab5a.mobile.core.network.OrderTimingAnalyticsResponseDto
import com.tab5a.mobile.core.network.OrderTimingTrendDto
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
class OrderTimingAnalyticsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorAnalyticsRepository
    private lateinit var viewModel: VendorAnalyticsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk()
        viewModel = VendorAnalyticsViewModel(repository)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `order timing request exposes preparation and delivery summaries`() = runTest {
        coEvery { repository.getOrderTimingAnalytics(7) } returns OrderTimingAnalyticsResponseDto(
            AnalyticsPeriodDto(7, "2026-12-12", "2026-12-18"), 20.0, 18.0, 15.0, 14.0,
            listOf(OrderTimingTrendDto("Dec 18", "2026-12-18", "2026-12-18", 2, 20.0, 1, 15.0))
        )

        viewModel.loadOrderTiming(7)
        advanceUntilIdle()

        val state = viewModel.uiState.value.orderTiming
        assertFalse(state.isLoading)
        assertEquals(20.0, state.data?.averagePreparationMinutes ?: 0.0, 0.001)
        assertEquals(14.0, state.data?.medianDeliveryMinutes ?: 0.0, 0.001)
        coVerify(exactly = 1) { repository.getOrderTimingAnalytics(7) }
    }

    @Test fun `timing response parses nullable metrics and trend from backend json`() {
        val json = """{"period":{"periodDays":7,"startDate":"2026-12-12","endDate":"2026-12-18"},"averagePreparationMinutes":20.0,"medianPreparationMinutes":18.0,"averageDeliveryMinutes":null,"medianDeliveryMinutes":null,"trend":[]}"""
        val parsed = Gson().fromJson(json, OrderTimingAnalyticsResponseDto::class.java)
        assertEquals(20.0, parsed.averagePreparationMinutes!!, 0.001)
        assertEquals(null, parsed.averageDeliveryMinutes)
    }

    @Test fun `timing request errors end loading and preserve retry message`() = runTest {
        coEvery { repository.getOrderTimingAnalytics(30) } throws java.io.IOException("offline")

        viewModel.loadOrderTiming(30)
        advanceUntilIdle()

        val state = viewModel.uiState.value.orderTiming
        assertFalse(state.isLoading)
        assertEquals("Check your connection and try again.", state.errorMessage)
    }
}
