package com.tab5a.mobile.feature.discovery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.core.network.PopularKitchensPageResponse
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerHomeUiState(
    val selectedCategory: String = ALL_CATEGORIES,
    val searchQuery: String = "",
    val kitchens: List<PopularKitchenDto> = emptyList(),
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null
) {
    companion object {
        const val ALL_CATEGORIES = "ALL"
    }
}

class CustomerHomeViewModel(
    private val repository: KitchenDiscoveryRepository =
        KitchenDiscoveryRepository(ApiClient.kitchenDiscoveryApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerHomeUiState())
    val uiState: StateFlow<CustomerHomeUiState> = _uiState.asStateFlow()

    private var searchDebounceJob: Job? = null

    init {
        loadPopularKitchens(isRefresh = false)
    }

    fun loadPopularKitchens(isRefresh: Boolean = false) {
        val currentState = _uiState.value
        val categoryParam = currentState.selectedCategory.takeUnless {
            it.equals(CustomerHomeUiState.ALL_CATEGORIES, ignoreCase = true)
        }
        val queryParam = currentState.searchQuery.trim().takeIf { it.isNotEmpty() }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = if (!isRefresh) true else it.isLoading,
                    isRefreshing = if (isRefresh) true else it.isRefreshing,
                    errorMessage = null,
                    // Reset pagination on refresh or new search/category
                    currentPage = if (isRefresh) 0 else it.currentPage,
                    kitchens = if (isRefresh) emptyList() else it.kitchens
                )
            }
            try {
                val response = repository.getPopularKitchens(
                    category = categoryParam,
                    query = queryParam,
                    page = 0,
                    size = DEFAULT_PAGE_SIZE
                )
                _uiState.update {
                    it.copy(
                        kitchens = response.content,
                        currentPage = response.page,
                        totalPages = response.totalPages,
                        hasNext = response.hasNext,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = e.message ?: "Failed to load popular kitchens"
                    )
                }
            }
        }
    }

    fun loadMore() {
        val currentState = _uiState.value
        if (!currentState.hasNext || currentState.isLoadingMore || currentState.isLoading) return

        val categoryParam = currentState.selectedCategory.takeUnless {
            it.equals(CustomerHomeUiState.ALL_CATEGORIES, ignoreCase = true)
        }
        val queryParam = currentState.searchQuery.trim().takeIf { it.isNotEmpty() }
        val nextPage = currentState.currentPage + 1

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                val response = repository.getPopularKitchens(
                    category = categoryParam,
                    query = queryParam,
                    page = nextPage,
                    size = DEFAULT_PAGE_SIZE
                )
                _uiState.update {
                    it.copy(
                        kitchens = it.kitchens + response.content,
                        currentPage = response.page,
                        totalPages = response.totalPages,
                        hasNext = response.hasNext,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Failed to load more kitchens"
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        if (category == _uiState.value.selectedCategory) return
        _uiState.update { it.copy(selectedCategory = category) }
        loadPopularKitchens(isRefresh = false)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadPopularKitchens(isRefresh = false)
        }
    }

    fun clearFilters() {
        searchDebounceJob?.cancel()
        _uiState.update {
            it.copy(
                selectedCategory = CustomerHomeUiState.ALL_CATEGORIES,
                searchQuery = ""
            )
        }
        loadPopularKitchens(isRefresh = false)
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}