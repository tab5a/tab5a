package com.tab5a.mobile.feature.discovery

import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CustomerHomeViewModelTest {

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

    private fun sampleKitchen(
        id: Long = 1L,
        name: String = "Teta Nadia's Kitchen",
        category: String = "SAVORY_HOME_FEASTS",
        followerCount: Int = 340
    ) = PopularKitchenDto(
        id = id,
        name = name,
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        primaryCategory = category,
        bio = "Authentic Alexandrian home cooking",
        rating = 4.9,
        ratingCount = 128,
        followerCount = followerCount
    )

    @Test
    fun `initial load fetches all popular kitchens`() = runTest {
        val kitchens = listOf(sampleKitchen())
        coEvery { repository.getPopularKitchens(category = null, query = null, limit = 50) } returns kitchens

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(CustomerHomeUiState.ALL_CATEGORIES, state.selectedCategory)
        assertEquals(kitchens, state.kitchens)
    }

    @Test
    fun `selectCategory filters popular kitchens by culinary category`() = runTest {
        val allKitchens = listOf(sampleKitchen(id = 1L))
        val dessertKitchens = listOf(
            sampleKitchen(id = 2L, name = "Sweet Bites Home", category = "SWEET_DESSERTS")
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, limit = 50) } returns allKitchens
        coEvery {
            repository.getPopularKitchens(category = "SWEET_DESSERTS", query = null, limit = 50)
        } returns dessertKitchens

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        viewModel.selectCategory("SWEET_DESSERTS")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("SWEET_DESSERTS", state.selectedCategory)
        assertEquals(dessertKitchens, state.kitchens)
        coVerify(exactly = 1) {
            repository.getPopularKitchens(category = "SWEET_DESSERTS", query = null, limit = 50)
        }
    }

    @Test
    fun `onSearchQueryChange debounces and searches kitchens and dishes`() = runTest {
        val allKitchens = listOf(sampleKitchen())
        val mahshiKitchens = listOf(sampleKitchen(id = 3L, name = "Mama's Kitchen"))
        coEvery { repository.getPopularKitchens(category = null, query = null, limit = 50) } returns allKitchens
        coEvery { repository.getPopularKitchens(category = null, query = "mahshi", limit = 50) } returns mahshiKitchens

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        viewModel.onSearchQueryChange("mahshi")
        advanceTimeBy(CustomerHomeViewModel.SEARCH_DEBOUNCE_MS + 50L)
        advanceUntilIdle()

        assertEquals("mahshi", viewModel.uiState.value.searchQuery)
        assertEquals(mahshiKitchens, viewModel.uiState.value.kitchens)
    }

    @Test
    fun `error during load surfaces errorMessage and retry recovers`() = runTest {
        val kitchens = listOf(sampleKitchen())
        coEvery { repository.getPopularKitchens(category = null, query = null, limit = 50) } throws
            RuntimeException("Network timeout") andThen kitchens

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        assertEquals("Network timeout", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.loadPopularKitchens(isRefresh = false)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(kitchens, viewModel.uiState.value.kitchens)
    }
}
