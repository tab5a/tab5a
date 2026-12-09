package com.tab5a.mobile.feature.discovery

import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.core.network.PopularKitchensPageResponse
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
import org.junit.Assert.assertTrue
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
        neighborhoodArea = "Smouha",
        primaryCategory = category,
        bio = "Authentic Alexandrian home cooking",
        rating = 4.9,
        ratingCount = 128,
        followerCount = followerCount
    )

    @Test
    fun `initial load fetches first page of popular kitchens`() = runTest {
        val kitchens = listOf(sampleKitchen())
        val pageResponse = PopularKitchensPageResponse(
            content = kitchens,
            page = 0,
            size = 10,
            totalElements = 1,
            totalPages = 1,
            hasNext = false
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } returns pageResponse

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(CustomerHomeUiState.ALL_CATEGORIES, state.selectedCategory)
        assertEquals(kitchens, state.kitchens)
        assertEquals(0, state.currentPage)
        assertEquals(1, state.totalPages)
        assertFalse(state.hasNext)
    }

    @Test
    fun `selectCategory filters popular kitchens by culinary category`() = runTest {
        val allKitchens = listOf(sampleKitchen(id = 1L))
        val dessertKitchens = listOf(
            sampleKitchen(id = 2L, name = "Sweet Bites Home", category = "SWEET_DESSERTS")
        )
        val allPageResponse = PopularKitchensPageResponse(
            content = allKitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        val dessertPageResponse = PopularKitchensPageResponse(
            content = dessertKitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } returns allPageResponse
        coEvery {
            repository.getPopularKitchens(category = "SWEET_DESSERTS", query = null, page = 0, size = 10)
        } returns dessertPageResponse

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        viewModel.selectCategory("SWEET_DESSERTS")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("SWEET_DESSERTS", state.selectedCategory)
        assertEquals(dessertKitchens, state.kitchens)
        coVerify(exactly = 1) {
            repository.getPopularKitchens(category = "SWEET_DESSERTS", query = null, page = 0, size = 10)
        }
    }

    @Test
    fun `onSearchQueryChange debounces and searches kitchens`() = runTest {
        val allKitchens = listOf(sampleKitchen())
        val mahshiKitchens = listOf(sampleKitchen(id = 3L, name = "Mama's Kitchen"))
        val allPageResponse = PopularKitchensPageResponse(
            content = allKitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        val mahshiPageResponse = PopularKitchensPageResponse(
            content = mahshiKitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } returns allPageResponse
        coEvery { repository.getPopularKitchens(category = null, query = "mahshi", page = 0, size = 10) } returns mahshiPageResponse

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        viewModel.onSearchQueryChange("mahshi")
        advanceTimeBy(CustomerHomeViewModel.SEARCH_DEBOUNCE_MS + 50L)
        advanceUntilIdle()

        assertEquals("mahshi", viewModel.uiState.value.searchQuery)
        assertEquals(mahshiKitchens, viewModel.uiState.value.kitchens)
    }

    @Test
    fun `loadMore appends next page when hasNext is true`() = runTest {
        val firstPageKitchens = (1..10).map { sampleKitchen(id = it.toLong()) }
        val secondPageKitchens = (11..15).map { sampleKitchen(id = it.toLong()) }
        
        val firstPageResponse = PopularKitchensPageResponse(
            content = firstPageKitchens,
            page = 0,
            size = 10,
            totalElements = 15,
            totalPages = 2,
            hasNext = true
        )
        val secondPageResponse = PopularKitchensPageResponse(
            content = secondPageKitchens,
            page = 1,
            size = 10,
            totalElements = 15,
            totalPages = 2,
            hasNext = false
        )
        
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } returns firstPageResponse
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 1, size = 10) } returns secondPageResponse

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        // Initial load
        var state = viewModel.uiState.value
        assertEquals(10, state.kitchens.size)
        assertTrue(state.hasNext)
        assertEquals(0, state.currentPage)

        // Load more
        viewModel.loadMore()
        advanceUntilIdle()

        state = viewModel.uiState.value
        assertEquals(15, state.kitchens.size)
        assertEquals(1, state.currentPage)
        assertFalse(state.hasNext)
    }

    @Test
    fun `loadMore does nothing when hasNext is false`() = runTest {
        val kitchens = listOf(sampleKitchen())
        val pageResponse = PopularKitchensPageResponse(
            content = kitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } returns pageResponse

        val viewModel = CustomerHomeViewModel(repository)
        advanceUntilIdle()

        val initialSize = viewModel.uiState.value.kitchens.size
        viewModel.loadMore()
        advanceUntilIdle()

        // Should not have changed
        assertEquals(initialSize, viewModel.uiState.value.kitchens.size)
    }

    @Test
    fun `error during load surfaces errorMessage and retry recovers`() = runTest {
        val kitchens = listOf(sampleKitchen())
        val pageResponse = PopularKitchensPageResponse(
            content = kitchens, page = 0, size = 10, totalElements = 1, totalPages = 1, hasNext = false
        )
        coEvery { repository.getPopularKitchens(category = null, query = null, page = 0, size = 10) } throws
            RuntimeException("Network timeout") andThen pageResponse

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