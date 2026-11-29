package com.tab5a.mobile.feature.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.data.repository.VendorMenuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VendorMenuUiState(
    val items: List<MenuItemDto> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val selectedCategory: String = ALL_CATEGORIES
) {
    companion object {
        const val ALL_CATEGORIES = "All Dishes"
    }
}

// viewmodel for vendor menu table and server reload (menu-10)
class VendorMenuViewModel(
    private val repository: VendorMenuRepository = VendorMenuRepository(ApiClient.vendorMenuApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorMenuUiState())
    val uiState: StateFlow<VendorMenuUiState> = _uiState.asStateFlow()

    init {
        loadMenu(isRefresh = false)
    }

    fun loadMenu(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = if (!isRefresh) true else it.isLoading,
                    isRefreshing = if (isRefresh) true else it.isRefreshing,
                    errorMessage = null
                )
            }
            try {
                val items = repository.getMenuItems()
                _uiState.update {
                    it.copy(
                        items = items,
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
                        errorMessage = e.message ?: "Failed to load menu items"
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }
}
