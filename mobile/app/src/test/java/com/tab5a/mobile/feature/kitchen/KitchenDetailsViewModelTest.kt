package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.DeliveryQuoteDto
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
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
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class KitchenDetailsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: KitchenDiscoveryRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun details(id: Long = 7L) = KitchenDetailsDto(
        id = id,
        name = "Mama's Kitchen",
        phoneNumber = "+201001112233",
        bio = "Authentic Egyptian & Casseroles",
        imageUrl = null,
        neighborhoodArea = "Smouha",
        primaryCategory = "SAVORY_HOME_FEASTS",
        rating = 4.9,
        ratingCount = 184,
        followerCount = 2400,
        dishCount = 48,
        delivery = DeliveryQuoteDto(
            locationProvided = true,
            outOfRange = false,
            distanceKm = 1.8,
            fee = 25.0,
            baseFee = 15.0,
            etaMinMinutes = 36,
            etaMaxMinutes = 46
        )
    )

    private fun httpError(code: Int) =
        HttpException(Response.error<Any>(code, "".toResponseBody(null)))

    @Test
    fun `open loads details and sends the customer location`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, 31.2, 29.9) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, CustomerLocation(31.2, 29.9))
        assertTrue(viewModel.uiState.value.isLoading)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(7L, state.details?.id)
        assertNull(state.errorMessage)
        coVerify { repository.getKitchenDetails(7L, 31.2, 29.9) }
    }

    @Test
    fun `open without a location sends no coordinates`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.details)
        coVerify { repository.getKitchenDetails(7L, null, null) }
    }

    @Test
    fun `a 404 shows not found`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(99L, null, null) } throws httpError(404)
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(99L, null)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isNotFound)
        assertNull(state.details)
        assertNull(state.errorMessage)
    }

    @Test
    fun `a network error shows an error and retry reloads the same kitchen`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } throws IOException("offline")
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.errorMessage)

        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertEquals(7L, state.details?.id)
    }

    @Test
    fun `opening another kitchen clears the previous kitchen's details`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details(7L)
        coEvery { repository.getKitchenDetails(8L, null, null) } returns details(8L)
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        advanceUntilIdle()
        viewModel.open(8L, null)

        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.details)
        advanceUntilIdle()
        assertEquals(8L, viewModel.uiState.value.details?.id)
    }
}
