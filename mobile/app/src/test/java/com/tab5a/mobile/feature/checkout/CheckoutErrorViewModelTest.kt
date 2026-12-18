package com.tab5a.mobile.feature.checkout

import com.tab5a.mobile.data.repository.CheckoutException
import com.tab5a.mobile.data.repository.CheckoutRepository
import io.mockk.coEvery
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
import org.junit.Before
import org.junit.Test

// CART-05 (TAB-307): both checkout steps show the refused-order errors
@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutErrorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: CheckoutRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `delivery details shows a dish that's gone with back to cart`() = runTest {
        coEvery { repository.submitDeliveryDetails(any()) } throws
            CheckoutException("ITEM_UNAVAILABLE", "No longer available: Mahshi", items = listOf("Mahshi"))
        val viewModel = DeliveryDetailsViewModel(repository)
        viewModel.onPhoneChange("01065894432")
        viewModel.onAddressChange("Smouha, Alexandria")

        viewModel.submitDeliveryDetails()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Some dishes are no longer available", state.errorTitle)
        assertEquals("Mahshi is no longer available. Remove it from your cart to continue.", state.errorMessage)
        assertEquals(CheckoutErrorAction.BACK_TO_CART, state.errorAction)
    }

    @Test
    fun `payment shows too far with change address`() = runTest {
        coEvery { repository.selectPaymentMethod(any()) } throws
            CheckoutException("OUT_OF_RANGE", "Too far", maxDeliveryKm = 7.5)
        val viewModel = PaymentMethodViewModel(repository)
        var shown: String? = null
        viewModel.setOnError { shown = it }
        viewModel.onMethodSelected("cod")

        viewModel.confirmPaymentSelection()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Too far for delivery", state.errorTitle)
        assertEquals("This kitchen delivers up to 7.5 km. Choose a closer address or pick up your order.", state.errorMessage)
        assertEquals(CheckoutErrorAction.CHANGE_ADDRESS, state.errorAction)
        assertEquals(state.errorMessage, shown)
    }

    @Test
    fun `payment shows a closed kitchen and a later success clears it`() = runTest {
        coEvery { repository.selectPaymentMethod(any()) } throws
            CheckoutException("KITCHEN_UNAVAILABLE", "Om Ali is closed right now", opensAt = "09:00")
        val viewModel = PaymentMethodViewModel(repository)
        viewModel.onMethodSelected("cod")

        viewModel.confirmPaymentSelection()
        advanceUntilIdle()
        assertEquals("The kitchen is closed right now. It opens at 9:00 AM.", viewModel.uiState.value.errorMessage)

        coEvery { repository.selectPaymentMethod(any()) } returns mockk(relaxed = true)
        viewModel.confirmPaymentSelection()
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.errorMessage)
        assertEquals(CheckoutErrorAction.NONE, viewModel.uiState.value.errorAction)
    }
}
