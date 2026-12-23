package com.tab5a.mobile.feature.analytics

import com.google.gson.Gson
import com.tab5a.mobile.core.network.AnalyticsPeriodDto
import com.tab5a.mobile.core.network.NewReturningCustomersResponseDto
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
class NewReturningCustomersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorAnalyticsRepository
    private lateinit var viewModel: VendorAnalyticsViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk()
        viewModel = VendorAnalyticsViewModel(repository)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `customer segment request exposes new returning and total counts`() = runTest {
        coEvery { repository.getNewVsReturningCustomers(30) } returns NewReturningCustomersResponseDto(
            AnalyticsPeriodDto(30, "2026-11-19", "2026-12-18"), 5, 3, 8
        )

        viewModel.loadNewVsReturningCustomers(30)
        advanceUntilIdle()

        val state = viewModel.uiState.value.newReturningCustomers
        assertFalse(state.isLoading)
        assertEquals(5L, state.data?.newCustomers)
        assertEquals(3L, state.data?.returningCustomers)
        assertEquals(8L, state.data?.totalCustomers)
        coVerify(exactly = 1) { repository.getNewVsReturningCustomers(30) }
    }

    @Test fun `new versus returning response parses backend json`() {
        val json = """{"period":{"periodDays":30,"startDate":"2026-11-19","endDate":"2026-12-18"},"newCustomers":5,"returningCustomers":3,"totalCustomers":8}"""
        val parsed = Gson().fromJson(json, NewReturningCustomersResponseDto::class.java)
        assertEquals(5L, parsed.newCustomers)
        assertEquals(3L, parsed.returningCustomers)
        assertEquals(8L, parsed.totalCustomers)
    }

    @Test fun `customer segment handles request errors`() = runTest {
        coEvery { repository.getNewVsReturningCustomers(7) } throws java.io.IOException("offline")

        viewModel.loadNewVsReturningCustomers(7)
        advanceUntilIdle()

        val state = viewModel.uiState.value.newReturningCustomers
        assertFalse(state.isLoading)
        assertEquals("Check your connection and try again.", state.errorMessage)
    }
}
