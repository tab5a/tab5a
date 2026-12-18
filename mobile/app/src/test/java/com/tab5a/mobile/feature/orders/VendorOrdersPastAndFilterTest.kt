package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.network.VendorPastOrdersPageDto
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VendorOrdersPastAndFilterTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: VendorOrdersRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repo = mockk()
        coEvery { repo.getAvailability() } returns VendorKitchenAvailabilityDto("OPEN", "OPEN")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `active order filtering handles search, status, fulfillment, and payment`() = runTest {
        coEvery { repo.getActiveOrders() } returns listOf(
            VendorOrderDto(id = 10L, status = "PLACED", customerName = "Youssef", address = "Sidi Gaber", paymentMethodId = "cod", fulfillmentType = "DELIVERY"),
            VendorOrderDto(id = 11L, status = "PREPARING", customerName = "Dina", address = "Smouha", paymentMethodId = "instapay", fulfillmentType = "PICKUP")
        )
        val vm = VendorOrdersViewModel(repo)
        vm.load()
        advanceUntilIdle()

        vm.onActiveSearchChange("smouha")
        assertEquals(listOf(11L), vm.uiState.value.filteredActiveOrders.map { it.id })

        vm.onActiveSearchChange("")
        vm.setActiveStatusFilter(ActiveOrderFilter.NEW)
        assertEquals(listOf(10L), vm.uiState.value.filteredActiveOrders.map { it.id })

        vm.setActiveStatusFilter(ActiveOrderFilter.ALL)
        vm.setActiveExtraFilters(fulfillment = "PICKUP", payment = "ONLINE")
        assertEquals(listOf(11L), vm.uiState.value.filteredActiveOrders.map { it.id })
    }

    @Test
    fun `past order search is debounced and pagination appends results`() = runTest {
        coEvery { repo.getPastOrders(0, 20, "", "ALL") } returns VendorPastOrdersPageDto(
            orders = listOf(VendorOrderDto(id = 1L, status = "DELIVERED")),
            page = 0, hasNext = true, totalElements = 2, completedCount = 2, averageRating = 4.9
        )
        coEvery { repo.getPastOrders(1, 20, "", "ALL") } returns VendorPastOrdersPageDto(
            orders = listOf(VendorOrderDto(id = 2L, status = "CANCELLED")),
            page = 1, hasNext = false, totalElements = 2, completedCount = 2, averageRating = 4.9
        )
        coEvery { repo.getPastOrders(0, 20, "salma", "ALL") } returns VendorPastOrdersPageDto(
            orders = listOf(VendorOrderDto(id = 3L, status = "DELIVERED", customerName = "Salma")),
            page = 0, hasNext = false, totalElements = 1, completedCount = 2, averageRating = 4.9
        )

        val vm = VendorOrdersViewModel(repo)
        vm.loadPastOrders(reset = true)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.pastOrders.size)
        assertTrue(vm.uiState.value.pastHasNext)

        vm.loadPastOrders(reset = false)
        advanceUntilIdle()
        assertEquals(listOf(1L, 2L), vm.uiState.value.pastOrders.map { it.id })

        vm.onPastSearchChange("sal")
        advanceTimeBy(150)
        vm.onPastSearchChange("salma")
        advanceUntilIdle()
        coVerify(exactly = 0) { repo.getPastOrders(any(), any(), "sal", any()) }
        assertEquals(listOf(3L), vm.uiState.value.pastOrders.map { it.id })
    }
}
