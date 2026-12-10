package com.tab5a.mobile.feature.cart

import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.CartItemDto
import com.tab5a.mobile.data.repository.CartRepository
import com.tab5a.mobile.data.repository.DifferentKitchenException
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CartViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: CartRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleItem(id: Long = 100L, qty: Int = 2, maxQty: Int? = 3) = CartItemDto(
        id = id,
        menuItemId = 10L,
        name = "Mahshi Tray",
        description = "Serves 4-5",
        unitPrice = 190.0,
        quantity = qty,
        lineTotal = 190.0 * qty,
        maxQuantityPerOrder = maxQty
    )

    private fun sampleCart(items: List<CartItemDto> = listOf(sampleItem())) = CartDto(
        id = 1L,
        vendorId = 20L,
        kitchenName = "Mama's Kitchen",
        neighborhoodArea = "Sidi Gaber",
        etaMinMinutes = 35,
        etaMaxMinutes = 45,
        items = items,
        itemCount = items.sumOf { it.quantity },
        subtotal = items.sumOf { it.lineTotal }
    )

    @Test
    fun `loadCart populates cart state`() = runTest {
        val cart = sampleCart()
        coEvery { repository.getCart() } returns cart

        val viewModel = CartViewModel(repository)
        viewModel.loadCart()
        advanceUntilIdle()

        assertEquals(cart, viewModel.uiState.value.cart)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `addItem from different kitchen triggers pendingReplacement warning modal`() = runTest {
        coEvery { repository.addItem(11L, 1, false) } throws
            DifferentKitchenException(20L, "Mama's Kitchen", "Different kitchen")

        val viewModel = CartViewModel(repository)
        viewModel.addItem(11L, 1)
        advanceUntilIdle()

        val pending = viewModel.uiState.value.pendingReplacement
        assertNotNull(pending)
        assertEquals("Mama's Kitchen", pending?.currentKitchenName)
        assertEquals(11L, pending?.menuItemId)
    }

    @Test
    fun `confirmReplaceKitchenCart sends replaceExistingCart true`() = runTest {
        val newCart = sampleCart(listOf(sampleItem(id = 200L, qty = 1)))
        coEvery { repository.addItem(11L, 1, false) } throws
            DifferentKitchenException(20L, "Mama's Kitchen", "Different kitchen")
        coEvery { repository.addItem(11L, 1, true) } returns newCart

        val viewModel = CartViewModel(repository)
        viewModel.addItem(11L, 1)
        advanceUntilIdle()

        viewModel.confirmReplaceKitchenCart()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.pendingReplacement)
        assertEquals(newCart, viewModel.uiState.value.cart)
        coVerify(exactly = 1) { repository.addItem(11L, 1, true) }
    }

    @Test
    fun `incrementItem beyond maxQuantityPerOrder sets batchLimitError without calling API`() = runTest {
        val maxedItem = sampleItem(qty = 3, maxQty = 3)
        val viewModel = CartViewModel(repository)

        viewModel.incrementItem(maxedItem)

        assertNotNull(viewModel.uiState.value.batchLimitError)
        coVerify(exactly = 0) { repository.updateItemQuantity(any(), any()) }
    }

    @Test
    fun `addItem sends the chosen options and reports when the dish is in the cart`() = runTest {
        coEvery { repository.addItem(10L, 2, false, listOf(3L, 7L)) } returns sampleCart()
        val viewModel = CartViewModel(repository)
        var added = false

        viewModel.addItem(10L, 2, optionIds = listOf(3L, 7L), onAdded = { added = true })
        advanceUntilIdle()

        assertTrue(added)
        assertEquals(2, viewModel.uiState.value.cart.itemCount)
        coVerify(exactly = 1) { repository.addItem(10L, 2, false, listOf(3L, 7L)) }
    }

    @Test
    fun `a dish from another kitchen is added with its options only after Start a new cart`() = runTest {
        coEvery { repository.addItem(11L, 1, false, listOf(3L)) } throws
            DifferentKitchenException(20L, "Mama's Kitchen", "Your cart already has items from Mama's Kitchen.")
        coEvery { repository.addItem(11L, 1, true, listOf(3L)) } returns sampleCart()
        val viewModel = CartViewModel(repository)
        var added = 0

        viewModel.addItem(11L, 1, optionIds = listOf(3L), onAdded = { added++ })
        advanceUntilIdle()
        assertEquals(0, added)
        assertEquals(listOf(3L), viewModel.uiState.value.pendingReplacement?.optionIds)

        viewModel.confirmReplaceKitchenCart()
        advanceUntilIdle()

        assertEquals(1, added)
        assertNull(viewModel.uiState.value.pendingReplacement)
        coVerify(exactly = 1) { repository.addItem(11L, 1, true, listOf(3L)) }
    }

    @Test
    fun `keeping the current cart never reports the dish as added`() = runTest {
        coEvery { repository.addItem(11L, 1, false, emptyList()) } throws
            DifferentKitchenException(20L, "Mama's Kitchen", "Your cart already has items from Mama's Kitchen.")
        val viewModel = CartViewModel(repository)
        var added = false

        viewModel.addItem(11L, 1, onAdded = { added = true })
        advanceUntilIdle()
        viewModel.dismissReplaceKitchenModal()
        viewModel.confirmReplaceKitchenCart() // nothing pending any more
        advanceUntilIdle()

        assertFalse(added)
        coVerify(exactly = 0) { repository.addItem(11L, 1, true, any()) }
    }

    @Test
    fun `a failed add keeps the dish page open and shows the message`() = runTest {
        coEvery { repository.addItem(10L, 4, false, emptyList()) } throws RuntimeException("Only 3 portions per order allowed for Mahshi Tray")
        val viewModel = CartViewModel(repository)
        var added = false

        viewModel.addItem(10L, 4, onAdded = { added = true })
        advanceUntilIdle()

        assertFalse(added)
        assertEquals("Only 3 portions per order allowed for Mahshi Tray", viewModel.uiState.value.batchLimitError)
    }
}
