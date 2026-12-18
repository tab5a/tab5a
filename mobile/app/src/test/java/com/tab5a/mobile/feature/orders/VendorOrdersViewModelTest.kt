package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.data.repository.VendorOrderActionException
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

    // ORD-03 (TAB-318): accept and reject

    private suspend fun loaded(vararg orders: VendorOrderDto): VendorOrdersViewModel {
        coEvery { repository.getActiveOrders() } returns orders.toList()
        return VendorOrdersViewModel(repository).also { it.load() }
    }

    @Test
    fun `accepting moves the card to Preparing`() = runTest {
        val viewModel = loaded(order(7, "PLACED"))
        advanceUntilIdle()
        coEvery { repository.accept(7, 40) } returns order(7, "PREPARING")

        viewModel.accept(7, 40)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(0, state.count(OrderSection.NEW))
        assertEquals(listOf(7L), state.ordersIn(OrderSection.PREPARING).map { it.id })
        assertEquals("Order #7 accepted", state.message)
        assertTrue(state.busyOrderIds.isEmpty())
    }

    @Test
    fun `rejecting takes the card out of the queue and sends the note only when there is one`() = runTest {
        val viewModel = loaded(order(7, "PLACED"), order(8, "PLACED"))
        advanceUntilIdle()
        coEvery { repository.reject(any(), any(), any()) } returns order(7, "REJECTED")

        viewModel.reject(7, OrderReasons.REJECT.first { it.code == "TOO_BUSY" }, "  ")
        advanceUntilIdle()

        coVerify { repository.reject(7, "TOO_BUSY", null) }
        assertEquals(listOf(8L), viewModel.uiState.value.orders.map { it.id })
        assertEquals("Order #7 rejected", viewModel.uiState.value.message)
    }

    @Test
    fun `an order someone else already updated shows a message and reloads the queue`() = runTest {
        val viewModel = loaded(order(7, "PLACED"))
        advanceUntilIdle()
        coEvery { repository.accept(7, 30) } throws VendorOrderActionException("ORDER_STATUS_CHANGED", "This order is already EXPIRED")
        coEvery { repository.getActiveOrders() } returns emptyList()

        viewModel.accept(7, 30)
        advanceUntilIdle()

        assertEquals("This order was already updated", viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.orders.isEmpty())
        coVerify(exactly = 2) { repository.getActiveOrders() }
    }

    @Test
    fun `other errors show the server's message and keep the card`() = runTest {
        val viewModel = loaded(order(7, "PLACED"))
        advanceUntilIdle()
        coEvery { repository.reject(7, "OTHER", "x") } throws VendorOrderActionException("NOTE_REQUIRED", "Tell the customer why")

        viewModel.reject(7, OrderReasons.REJECT.last(), "x")
        advanceUntilIdle()

        assertEquals("Tell the customer why", viewModel.uiState.value.message)
        assertEquals(1, viewModel.uiState.value.count(OrderSection.NEW))
        assertTrue(viewModel.uiState.value.busyOrderIds.isEmpty())
    }

    @Test
    fun `a second tap while an answer is on its way is ignored`() = runTest {
        val viewModel = loaded(order(7, "PLACED"))
        advanceUntilIdle()
        coEvery { repository.accept(7, 30) } returns order(7, "PREPARING")

        viewModel.accept(7, 30)
        viewModel.accept(7, 30)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.accept(7, 30) }
    }

    // ORD-04 (TAB-321): moving an accepted order along

    @Test
    fun `mark ready and out for delivery move the card to the next section`() = runTest {
        val viewModel = loaded(order(7, "PREPARING"))
        advanceUntilIdle()
        coEvery { repository.markReady(7) } returns order(7, "READY")
        coEvery { repository.markOutForDelivery(7) } returns order(7, "OUT_FOR_DELIVERY")

        viewModel.markReady(7)
        advanceUntilIdle()
        assertEquals(listOf(7L), viewModel.uiState.value.ordersIn(OrderSection.READY).map { it.id })

        viewModel.markOutForDelivery(7)
        advanceUntilIdle()
        assertEquals(listOf(7L), viewModel.uiState.value.ordersIn(OrderSection.ON_THE_WAY).map { it.id })
        assertEquals("Order #7 is on its way", viewModel.uiState.value.message)
    }

    @Test
    fun `delivered, refused and cancelled orders leave the queue`() = runTest {
        val viewModel = loaded(order(1, "OUT_FOR_DELIVERY"), order(2, "OUT_FOR_DELIVERY"), order(3, "READY"))
        advanceUntilIdle()
        coEvery { repository.markDelivered(1) } returns order(1, "DELIVERED")
        coEvery { repository.markRefused(2, "WRONG_ADDRESS", null) } returns order(2, "REFUSED")
        coEvery { repository.cancel(3, "OTHER", "Gas cut") } returns order(3, "CANCELLED")

        viewModel.markDelivered(1)
        viewModel.markRefused(2, OrderReasons.REFUSED.first { it.code == "WRONG_ADDRESS" }, "")
        viewModel.cancel(3, OrderReasons.CANCEL.last(), " Gas cut ")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.orders.isEmpty())
        assertTrue(viewModel.uiState.value.busyOrderIds.isEmpty())
    }

    @Test
    fun `adding time updates the card's promised time`() = runTest {
        val viewModel = loaded(order(7, "PREPARING").copy(promisedAt = "2026-12-18T10:30:00Z"))
        advanceUntilIdle()
        coEvery { repository.extendEta(7, 15) } returns order(7, "PREPARING").copy(promisedAt = "2026-12-18T10:45:00Z")

        viewModel.extendEta(7, 15)
        advanceUntilIdle()

        assertEquals("2026-12-18T10:45:00Z", viewModel.uiState.value.orders.single().promisedAt)
        assertEquals("Added 15 min to order #7", viewModel.uiState.value.message)
    }

    @Test
    fun `a step someone else already took reloads the queue`() = runTest {
        val viewModel = loaded(order(7, "READY"))
        advanceUntilIdle()
        coEvery { repository.markOutForDelivery(7) } throws VendorOrderActionException("ORDER_STATUS_CHANGED", "This order is already CANCELLED")
        coEvery { repository.getActiveOrders() } returns emptyList()

        viewModel.markOutForDelivery(7)
        advanceUntilIdle()

        assertEquals("This order was already updated", viewModel.uiState.value.message)
        assertTrue(viewModel.uiState.value.orders.isEmpty())
    }

    @Test
    fun `only Other needs a note`() {
        listOf(OrderReasons.REJECT, OrderReasons.CANCEL, OrderReasons.REFUSED).forEach { reasons ->
            assertEquals(listOf("OTHER"), reasons.filter { it.needsNote }.map { it.code })
        }
    }
}
