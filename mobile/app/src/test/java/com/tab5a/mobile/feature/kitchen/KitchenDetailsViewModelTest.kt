package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.DeliveryQuoteDto
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.MenuSectionDto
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
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.Instant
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
        coEvery { repository.getKitchenMenu(any()) } answers { menu(firstArg()) }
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

    private fun menu(kitchenId: Long) = KitchenMenuDto(
        kitchenId = kitchenId,
        sections = listOf(
            MenuSectionDto(
                key = "Single Portions",
                title = "Single Portions",
                items = listOf(CustomerMenuItemDto(id = 1L, name = "Molokhia", price = 145.0))
            )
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

    @Test
    fun `open loads the menu alongside the details`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        assertTrue(viewModel.uiState.value.isMenuLoading)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isMenuLoading)
        assertEquals("Single Portions", state.menu?.sections?.single()?.title)
        coVerify { repository.getKitchenMenu(7L) }
    }

    @Test
    fun `a menu failure keeps the profile and retryMenu reloads only the menu`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        coEvery { repository.getKitchenMenu(7L) } throws IOException("offline")
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.details)
        assertNotNull(viewModel.uiState.value.menuErrorMessage)
        assertNull(viewModel.uiState.value.errorMessage)

        coEvery { repository.getKitchenMenu(7L) } returns menu(7L)
        viewModel.retryMenu()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.menuErrorMessage)
        assertNotNull(state.menu)
        coVerify(exactly = 1) { repository.getKitchenDetails(7L, null, null) }
    }

    @Test
    fun `a failed kitchen does not leak into the next one and retry reloads the new kitchen`() = runTest(testDispatcher) {
        // review: A fails, user opens B -> B must not show A's error, and Retry must load B
        coEvery { repository.getKitchenDetails(7L, null, null) } throws httpError(404)
        coEvery { repository.getKitchenDetails(8L, null, null) } throws IOException("offline")
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isNotFound)

        viewModel.open(8L)
        val opening = viewModel.uiState.value
        assertEquals(8L, opening.kitchenId)
        assertFalse(opening.isNotFound)
        assertNull(opening.errorMessage)
        advanceUntilIdle()

        coEvery { repository.getKitchenDetails(8L, null, null) } returns details(8L)
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(8L, viewModel.uiState.value.details?.id)
        // A was loaded once (the original open) and never again
        coVerify(exactly = 1) { repository.getKitchenDetails(7L, null, null) }
    }

    @Test
    fun `opening another kitchen clears the previous menu`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(any(), null, null) } answers { details(firstArg()) }
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, null)
        advanceUntilIdle()
        viewModel.open(8L, null)

        assertNull(viewModel.uiState.value.menu)
        advanceUntilIdle()
        assertEquals(8L, viewModel.uiState.value.menu?.kitchenId)
    }

    @Test
    fun `location arriving later refreshes the quote and keeps the profile meanwhile`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        coEvery { repository.getKitchenDetails(7L, 31.2, 29.9) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L)
        advanceUntilIdle()

        viewModel.updateLocation(7L, CustomerLocation(31.2, 29.9))
        assertNotNull(viewModel.uiState.value.details)
        advanceUntilIdle()

        coVerify { repository.getKitchenDetails(7L, 31.2, 29.9) }
        assertNotNull(viewModel.uiState.value.details)
    }

    @Test
    fun `the same or no location does not reload`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, 31.2, 29.9) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L, CustomerLocation(31.2, 29.9))
        advanceUntilIdle()
        viewModel.updateLocation(7L, CustomerLocation(31.2, 29.9))
        viewModel.updateLocation(7L, null)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.getKitchenDetails(7L, 31.2, 29.9) }
    }

    @Test
    fun `a location for a kitchen that is no longer open is remembered but does not reload it`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(8L, null, null) } returns details(8L)
        coEvery { repository.getKitchenDetails(8L, 31.2, 29.9) } returns details(8L)
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(8L)
        advanceUntilIdle()
        viewModel.updateLocation(7L, CustomerLocation(31.2, 29.9))
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.getKitchenDetails(7L, any(), any()) }

        // the next open uses the remembered location straight away
        viewModel.open(8L)
        advanceUntilIdle()
        coVerify { repository.getKitchenDetails(8L, 31.2, 29.9) }
    }

    @Test
    fun `a location update refreshes the quote but not the menu`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        coEvery { repository.getKitchenDetails(7L, 31.2, 29.9) } returns details()
        val viewModel = KitchenDetailsViewModel(repository)

        viewModel.open(7L)
        advanceUntilIdle()
        viewModel.updateLocation(7L, CustomerLocation(31.2, 29.9))
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.getKitchenMenu(7L) }
        assertNotNull(viewModel.uiState.value.menu)
    }

    private fun menuWithOfferEnding(endsAt: String?) = KitchenMenuDto(
        kitchenId = 7L,
        sections = listOf(
            MenuSectionDto(
                key = "offers",
                title = "Offers",
                items = listOf(
                    CustomerMenuItemDto(id = 1L, name = "Om Ali", price = 90.0, offerPrice = 70.0, offerEndsAt = endsAt)
                )
            )
        )
    )

    @Test
    fun `the menu reloads once the soonest offer ends`() = runTest(testDispatcher) {
        val now = Instant.parse("2026-12-10T12:00:00Z")
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        coEvery { repository.getKitchenMenu(7L) } returnsMany listOf(
            menuWithOfferEnding("2026-12-10T12:10:00Z"),
            menu(7L)
        )
        val viewModel = KitchenDetailsViewModel(repository, clock = { now })

        viewModel.open(7L)
        runCurrent()
        coVerify(exactly = 1) { repository.getKitchenMenu(7L) }

        advanceTimeBy(10 * 60_000L)          // the offer's end, before the 1 s margin
        runCurrent()
        coVerify(exactly = 1) { repository.getKitchenMenu(7L) }

        advanceTimeBy(1_001L)
        runCurrent()
        coVerify(exactly = 2) { repository.getKitchenMenu(7L) }
        assertEquals("Single Portions", viewModel.uiState.value.menu?.sections?.single()?.key)
    }

    @Test
    fun `offers without an end time never trigger a reload`() = runTest(testDispatcher) {
        coEvery { repository.getKitchenDetails(7L, null, null) } returns details()
        coEvery { repository.getKitchenMenu(7L) } returns menuWithOfferEnding(null)
        val viewModel = KitchenDetailsViewModel(repository, clock = { Instant.parse("2026-12-10T12:00:00Z") })

        viewModel.open(7L)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.getKitchenMenu(7L) }
    }
}
