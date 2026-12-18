package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.core.network.CustomerOrderPageDto
import com.tab5a.mobile.core.network.CustomerOrderSummaryDto
import com.tab5a.mobile.data.repository.CustomerOrdersRepository
import com.tab5a.mobile.data.repository.OrderActionException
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
import java.time.Duration
import java.time.Instant

// ORD-05 (TAB-324 / TAB-325): the customer's Orders tab and tracking
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerOrdersViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: CustomerOrdersRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun summary(id: Long, active: Boolean) = CustomerOrderSummaryDto(id = id, status = if (active) "PREPARING" else "DELIVERED", active = active)

    @Test
    fun `the list splits active and past orders and pages on`() = runTest {
        coEvery { repository.listOrders(0, 20) } returns CustomerOrderPageDto(listOf(summary(1, true), summary(2, false)), 0, 20, hasMore = true)
        coEvery { repository.listOrders(1, 20) } returns CustomerOrderPageDto(listOf(summary(2, false), summary(3, false)), 1, 20, hasMore = false)
        val viewModel = CustomerOrdersViewModel(repository)

        viewModel.load()
        advanceUntilIdle()
        assertEquals(listOf(1L), viewModel.uiState.value.active.map { it.id })
        assertTrue(viewModel.uiState.value.hasMore)

        viewModel.loadMore()
        advanceUntilIdle()
        // the order that slid onto page 2 isn't shown twice
        assertEquals(listOf(2L, 3L), viewModel.uiState.value.past.map { it.id })
        assertFalse(viewModel.uiState.value.hasMore)
    }

    @Test
    fun `refresh starts again from the first page`() = runTest {
        coEvery { repository.listOrders(0, 20) } returns CustomerOrderPageDto(listOf(summary(1, true)), 0, 20, hasMore = false)
        val viewModel = CustomerOrdersViewModel(repository)
        viewModel.load()
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.listOrders(0, 20) }
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `a failed load shows an error`() = runTest {
        coEvery { repository.listOrders(0, 20) } throws RuntimeException("offline")
        val viewModel = CustomerOrdersViewModel(repository)

        viewModel.load()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    // tracking

    private val phoneNow = Instant.parse("2026-12-18T18:00:00Z")

    private fun detail(status: String = "PLACED", serverTime: Instant = phoneNow) =
        CustomerOrderDetailDto(id = 55, status = status, serverTime = serverTime.toString())

    @Test
    fun `tracking keeps the server's clock offset for the countdown`() = runTest {
        coEvery { repository.getOrder(55) } returns detail(serverTime = phoneNow.plusSeconds(30))
        val viewModel = OrderTrackingViewModel(repository) { phoneNow }

        viewModel.open(55)
        advanceUntilIdle()

        assertEquals(Duration.ofSeconds(30), viewModel.uiState.value.serverOffset)
        assertEquals(phoneNow.plusSeconds(30), viewModel.serverNow())
    }

    @Test
    fun `cancelling in time shows the cancelled order`() = runTest {
        coEvery { repository.getOrder(55) } returns detail()
        coEvery { repository.cancel(55) } returns detail(status = "CANCELLED")
        val viewModel = OrderTrackingViewModel(repository) { phoneNow }
        viewModel.open(55)
        advanceUntilIdle()

        viewModel.cancel()
        advanceUntilIdle()

        assertEquals("CANCELLED", viewModel.uiState.value.order?.status)
        assertEquals("Your order was cancelled", viewModel.uiState.value.message)
        assertFalse(viewModel.uiState.value.isCancelling)
    }

    @Test
    fun `cancelling too late says so and reloads the order`() = runTest {
        coEvery { repository.getOrder(55) } returnsMany listOf(detail(), detail(status = "PREPARING"))
        coEvery { repository.cancel(55) } throws OrderActionException("CANCEL_WINDOW_CLOSED", "The kitchen already has this order")
        val viewModel = OrderTrackingViewModel(repository) { phoneNow }
        viewModel.open(55)
        advanceUntilIdle()

        viewModel.cancel()
        advanceUntilIdle()

        assertEquals("Too late to cancel: the kitchen already has your order", viewModel.uiState.value.message)
        assertEquals("PREPARING", viewModel.uiState.value.order?.status)
    }

    @Test
    fun `closing tracking drops a late answer`() = runTest {
        coEvery { repository.getOrder(55) } returns detail()
        val viewModel = OrderTrackingViewModel(repository) { phoneNow }

        viewModel.open(55)
        viewModel.close()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.order)
    }
}
