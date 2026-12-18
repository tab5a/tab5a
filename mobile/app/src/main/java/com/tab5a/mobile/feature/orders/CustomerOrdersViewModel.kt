package com.tab5a.mobile.feature.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.push.OrderPush
import com.tab5a.mobile.core.push.OrderPushEvents
import kotlinx.coroutines.flow.Flow
import com.tab5a.mobile.core.network.CustomerOrderSummaryDto
import com.tab5a.mobile.data.repository.CustomerOrdersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerOrdersUiState(
    val orders: List<CustomerOrderSummaryDto> = emptyList(),
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null
) {
    val active: List<CustomerOrderSummaryDto> get() = orders.filter { it.active }
    val past: List<CustomerOrderSummaryDto> get() = orders.filterNot { it.active }
}

/** The customer's Orders tab (ORD-05, TAB-324): active orders on top, then past ones, 20 at a time. */
class CustomerOrdersViewModel(
    private val repository: CustomerOrdersRepository = CustomerOrdersRepository(ApiClient.customerOrdersApi),
    pushes: Flow<OrderPush> = OrderPushEvents.events
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerOrdersUiState())
    val uiState: StateFlow<CustomerOrdersUiState> = _uiState.asStateFlow()

    init {
        // ORD-06: an order update re-fetches the list once it's been shown
        viewModelScope.launch {
            pushes.collect { if (_uiState.value.hasLoaded) refresh() }
        }
    }

    private var generation = 0L
    private var nextPage = 0

    /** First load when the tab opens; later calls refresh quietly. */
    fun load() = loadFirstPage(refreshing = _uiState.value.hasLoaded)

    fun refresh() = loadFirstPage(refreshing = true)

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoadingMore || state.isLoading || state.isRefreshing) return
        val token = generation
        val page = nextPage
        _uiState.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val result = repository.listOrders(page, PAGE_SIZE)
                if (token != generation) return@launch
                nextPage = page + 1
                _uiState.update { current ->
                    val known = current.orders.map { it.id }.toSet()
                    current.copy(
                        orders = current.orders + result.items.filterNot { it.id in known },
                        hasMore = result.hasMore,
                        isLoadingMore = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update { it.copy(isLoadingMore = false, error = LOAD_ERROR) }
            }
        }
    }

    fun reset() {
        generation++
        nextPage = 0
        _uiState.value = CustomerOrdersUiState()
    }

    private fun loadFirstPage(refreshing: Boolean) {
        val token = ++generation
        _uiState.update { it.copy(isLoading = !refreshing, isRefreshing = refreshing, isLoadingMore = false, error = null) }
        viewModelScope.launch {
            try {
                val result = repository.listOrders(0, PAGE_SIZE)
                if (token != generation) return@launch
                nextPage = 1
                _uiState.update {
                    it.copy(
                        orders = result.items,
                        hasMore = result.hasMore,
                        hasLoaded = true,
                        isLoading = false,
                        isRefreshing = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = LOAD_ERROR) }
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 20
        private const val LOAD_ERROR = "Couldn't load your orders. Pull down to try again."
    }
}
