package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.data.repository.VendorOrdersRepository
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

// ORD-02 (TAB-315) and TAB-312: the vendor's queue and Open / Busy / Closed switch
@OptIn(ExperimentalCoroutinesApi::class)
class VendorOrdersViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorOrdersRepository

    private val open = VendorKitchenAvailabilityDto(chosenStatus = "OPEN", effectiveStatus = "OPEN")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        coEvery { repository.getAvailability() } returns open
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun order(id: Long, status: String) = VendorOrderDto(id = id, status = status)

    @Test
    fun `load fills the sections with their counts`() = runTest {
        coEvery { repository.getActiveOrders() } returns listOf(
            order(1, "PLACED"), order(2, "PLACED"), order(3, "PREPARING"), order(4, "OUT_FOR_DELIVERY")
        )
        val viewModel = VendorOrdersViewModel(repository)

        viewModel.load()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasLoaded)
        assertEquals(2, state.count(OrderSection.NEW))
        assertEquals(1, state.count(OrderSection.PREPARING))
        assertEquals(0, state.count(OrderSection.READY))
        assertEquals(listOf(4L), state.ordersIn(OrderSection.ON_THE_WAY).map { it.id })
        assertEquals("OPEN", state.availability?.effectiveStatus)
    }

    @Test
    fun `a failed load shows an error and keeps the last orders`() = runTest {
        coEvery { repository.getActiveOrders() } returns listOf(order(1, "PLACED"))
        val viewModel = VendorOrdersViewModel(repository)
        viewModel.load()
        advanceUntilIdle()

        coEvery { repository.getActiveOrders() } throws RuntimeException("offline")
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.error)
        assertFalse(state.isRefreshing)
        assertEquals(1, state.orders.size)
    }

    @Test
    fun `the status failing to load doesn't hide the orders`() = runTest {
        coEvery { repository.getActiveOrders() } returns listOf(order(1, "PLACED"))
        coEvery { repository.getAvailability() } throws RuntimeException("offline")
        val viewModel = VendorOrdersViewModel(repository)

        viewModel.load()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertEquals(1, viewModel.uiState.value.orders.size)
        assertNotNull(viewModel.uiState.value.availabilityError)
    }

    @Test
    fun `busy for 30 minutes sends BUSY with 30 and shows the answer`() = runTest {
        val busy = VendorKitchenAvailabilityDto(chosenStatus = "BUSY", effectiveStatus = "BUSY", busyUntil = "2026-12-18T18:30:00Z")
        coEvery { repository.setAvailability("BUSY", 30) } returns busy
        val viewModel = VendorOrdersViewModel(repository)

        viewModel.setAvailability(AvailabilityChoice.BUSY_30)
        advanceUntilIdle()

        coVerify { repository.setAvailability("BUSY", 30) }
        assertEquals(busy, viewModel.uiState.value.availability)
        assertFalse(viewModel.uiState.value.isUpdatingAvailability)
    }

    @Test
    fun `a failed status change shows an error`() = runTest {
        coEvery { repository.setAvailability("CLOSED", null) } throws RuntimeException("offline")
        val viewModel = VendorOrdersViewModel(repository)

        viewModel.setAvailability(AvailabilityChoice.CLOSED)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.availabilityError)
        assertFalse(viewModel.uiState.value.isUpdatingAvailability)
    }

    @Test
    fun `reset drops an answer that arrives after logout`() = runTest {
        coEvery { repository.getActiveOrders() } returns listOf(order(1, "PLACED"))
        val viewModel = VendorOrdersViewModel(repository)

        viewModel.load()
        viewModel.reset()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.orders.isEmpty())
        assertFalse(viewModel.uiState.value.hasLoaded)
    }
}
