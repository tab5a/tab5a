package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.core.network.CustomerOrderPageDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.push.OrderPush
import com.tab5a.mobile.data.repository.CustomerOrdersRepository
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// ORD-06 (TAB-329): a push only makes the open screen re-fetch; what's shown always comes from the API
@OptIn(ExperimentalCoroutinesApi::class)
class OrderPushRefreshTest {

    private val testDispatcher = StandardTestDispatcher()
    private val pushes = MutableSharedFlow<OrderPush>(extraBufferCapacity = 8)

    @Before
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the vendor queue re-fetches on a push once it has loaded`() = runTest {
        val repository = mockk<VendorOrdersRepository>()
        coEvery { repository.getActiveOrders() } returns listOf(VendorOrderDto(id = 1, status = "PLACED"))
        val viewModel = VendorOrdersViewModel(repository, pushes)
        advanceUntilIdle()

        pushes.emit(OrderPush("NEW_ORDER", 2))
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.getActiveOrders() }

        viewModel.load()
        advanceUntilIdle()
        coEvery { repository.getActiveOrders() } returns listOf(
            VendorOrderDto(id = 1, status = "PLACED"), VendorOrderDto(id = 2, status = "PLACED")
        )
        pushes.emit(OrderPush("NEW_ORDER", 2))
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.getActiveOrders() }
        assertEquals(listOf(1L, 2L), viewModel.uiState.value.orders.map { it.id })
    }

    @Test
    fun `the customer's list re-fetches on a push once shown`() = runTest {
        val repository = mockk<CustomerOrdersRepository>()
        coEvery { repository.listOrders(0, 20) } returns CustomerOrderPageDto(emptyList(), 0, 20, hasMore = false)
        val viewModel = CustomerOrdersViewModel(repository, pushes)
        viewModel.load()
        advanceUntilIdle()

        pushes.emit(OrderPush("ORDER_ACCEPTED", 9))
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.listOrders(0, 20) }
    }

    @Test
    fun `tracking re-fetches only for the order on screen`() = runTest {
        val repository = mockk<CustomerOrdersRepository>()
        coEvery { repository.getOrder(55) } returns CustomerOrderDetailDto(id = 55, status = "PLACED")
        val viewModel = OrderTrackingViewModel(repository, pushes)
        viewModel.open(55)
        advanceUntilIdle()

        pushes.emit(OrderPush("ORDER_ACCEPTED", 54))
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.getOrder(55) }

        coEvery { repository.getOrder(55) } returns CustomerOrderDetailDto(id = 55, status = "PREPARING")
        pushes.emit(OrderPush("ORDER_ACCEPTED", 55))
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.getOrder(55) }
        assertEquals("PREPARING", viewModel.uiState.value.order?.status)
    }
}
