package com.tab5a.mobile.feature.admin.content

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.AdminMenuItemDto
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.data.repository.AdminMenuModerationRepository
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminContentModerationUiState(
    val menuItems: List<AdminMenuItemDto> = emptyList(),
    val menuSearchQuery: String = "",
    val menuPage: Int = 0,
    val menuHasNext: Boolean = false,
    val totalMenuItems: Long = 0,
    val isLoadingMenu: Boolean = false,
    val isLoadingMoreMenu: Boolean = false,
    val menuErrorMessage: String? = null,
    val menuActionMessage: String? = null,
    val removingMenuItemId: Long? = null,
    val kitchens: List<PopularKitchenDto> = emptyList(),
    val kitchenSearchQuery: String = "",
    val kitchenPage: Int = 0,
    val kitchenHasNext: Boolean = false,
    val isLoadingKitchens: Boolean = false,
    val isLoadingMoreKitchens: Boolean = false,
    val kitchenErrorMessage: String? = null,
    val selectedKitchenId: Long? = null,
    val selectedKitchen: KitchenDetailsDto? = null,
    val selectedKitchenMenu: KitchenMenuDto? = null,
    val selectedKitchenAdminItems: List<AdminMenuItemDto> = emptyList(),
    val isLoadingKitchenDetail: Boolean = false,
    val kitchenDetailErrorMessage: String? = null
)

class AdminContentModerationViewModel(
    private val menuRepository: AdminMenuModerationRepository =
        AdminMenuModerationRepository(ApiClient.adminMenuModerationApi),
    private val kitchenRepository: KitchenDiscoveryRepository =
        KitchenDiscoveryRepository(ApiClient.kitchenDiscoveryApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminContentModerationUiState())
    val uiState: StateFlow<AdminContentModerationUiState> = _uiState.asStateFlow()

    companion object {
        private const val PAGE_SIZE = 20
    }

    fun onMenuSearchChange(value: String) {
        _uiState.update { it.copy(menuSearchQuery = value) }
    }

    fun loadMenuItems(loadNextPage: Boolean = false, preserveActionMessage: Boolean = false) {
        val current = _uiState.value
        if (loadNextPage && (!current.menuHasNext || current.isLoadingMenu || current.isLoadingMoreMenu)) return
        val targetPage = if (loadNextPage) current.menuPage + 1 else 0

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingMenu = !loadNextPage,
                    isLoadingMoreMenu = loadNextPage,
                    menuErrorMessage = null,
                    menuActionMessage = if (loadNextPage || preserveActionMessage) it.menuActionMessage else null
                )
            }
            try {
                val response = menuRepository.listMenuItems(
                    search = current.menuSearchQuery.trim().ifEmpty { null },
                    page = targetPage,
                    size = PAGE_SIZE
                )
                _uiState.update { state ->
                    state.copy(
                        menuItems = if (loadNextPage) {
                            (state.menuItems + response.content).distinctBy { item -> item.id }
                        } else response.content,
                        menuPage = response.page,
                        menuHasNext = response.hasNext,
                        totalMenuItems = response.totalElements,
                        isLoadingMenu = false,
                        isLoadingMoreMenu = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingMenu = false,
                        isLoadingMoreMenu = false,
                        menuErrorMessage = e.message ?: "Could not load menu items."
                    )
                }
            }
        }
    }

    fun removeMenuItem(menuItemId: Long, reason: String) {
        val trimmedReason = reason.trim()
        if (trimmedReason.isEmpty() || _uiState.value.removingMenuItemId != null) return

        viewModelScope.launch {
            val itemName = _uiState.value.menuItems.firstOrNull { it.id == menuItemId }?.name
            _uiState.update {
                it.copy(removingMenuItemId = menuItemId, menuErrorMessage = null, menuActionMessage = null)
            }
            try {
                menuRepository.removeMenuItem(menuItemId, trimmedReason)
                _uiState.update { state ->
                    state.copy(
                        menuItems = state.menuItems.filterNot { it.id == menuItemId },
                        selectedKitchenAdminItems = state.selectedKitchenAdminItems.filterNot { it.id == menuItemId },
                        totalMenuItems = (state.totalMenuItems - 1).coerceAtLeast(0),
                        removingMenuItemId = null,
                        menuActionMessage = itemName?.let { "\"$it\" was removed." } ?: "Menu item removed."
                    )
                }
                val kitchenId = _uiState.value.selectedKitchenId
                if (kitchenId != null) refreshSelectedKitchenMenu(kitchenId)
                loadMenuItems(preserveActionMessage = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        removingMenuItemId = null,
                        menuErrorMessage = e.message ?: "Could not remove this menu item."
                    )
                }
            }
        }
    }

    fun onKitchenSearchChange(value: String) {
        _uiState.update { it.copy(kitchenSearchQuery = value) }
    }

    fun loadKitchens(loadNextPage: Boolean = false) {
        val current = _uiState.value
        if (loadNextPage && (!current.kitchenHasNext || current.isLoadingKitchens || current.isLoadingMoreKitchens)) return
        val targetPage = if (loadNextPage) current.kitchenPage + 1 else 0

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingKitchens = !loadNextPage,
                    isLoadingMoreKitchens = loadNextPage,
                    kitchenErrorMessage = null
                )
            }
            try {
                val response = kitchenRepository.getPopularKitchens(
                    query = current.kitchenSearchQuery.trim().ifEmpty { null },
                    page = targetPage,
                    size = PAGE_SIZE
                )
                _uiState.update { state ->
                    state.copy(
                        kitchens = if (loadNextPage) {
                            (state.kitchens + response.content).distinctBy { kitchen -> kitchen.id }
                        } else response.content,
                        kitchenPage = response.page,
                        kitchenHasNext = response.hasNext,
                        isLoadingKitchens = false,
                        isLoadingMoreKitchens = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingKitchens = false,
                        isLoadingMoreKitchens = false,
                        kitchenErrorMessage = e.message ?: "Could not load kitchens."
                    )
                }
            }
        }
    }

    fun openKitchen(kitchenId: Long) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedKitchenId = kitchenId,
                    selectedKitchen = null,
                    selectedKitchenMenu = null,
                    selectedKitchenAdminItems = emptyList(),
                    isLoadingKitchenDetail = true,
                    kitchenDetailErrorMessage = null
                )
            }
            try {
                val details = kitchenRepository.getKitchenDetails(kitchenId)
                val menu = kitchenRepository.getKitchenMenu(kitchenId)
                val adminItems = mutableListOf<AdminMenuItemDto>()
                var page = 0
                var hasNext: Boolean
                do {
                    val adminPage = menuRepository.listMenuItems(
                        search = details.name,
                        page = page,
                        size = 100
                    )
                    adminItems += adminPage.content.filter { item -> item.kitchenId == kitchenId }
                    hasNext = adminPage.hasNext
                    page++
                } while (hasNext)
                _uiState.update {
                    it.copy(
                        selectedKitchen = details,
                        selectedKitchenMenu = menu,
                        selectedKitchenAdminItems = adminItems,
                        isLoadingKitchenDetail = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingKitchenDetail = false,
                        kitchenDetailErrorMessage = e.message ?: "Could not load kitchen details."
                    )
                }
            }
        }
    }

    fun closeKitchen() {
        _uiState.update {
            it.copy(
                selectedKitchenId = null,
                selectedKitchen = null,
                selectedKitchenMenu = null,
                selectedKitchenAdminItems = emptyList(),
                isLoadingKitchenDetail = false,
                kitchenDetailErrorMessage = null
            )
        }
    }

    private suspend fun refreshSelectedKitchenMenu(kitchenId: Long) {
        runCatching { kitchenRepository.getKitchenMenu(kitchenId) }
            .onSuccess { menu ->
                _uiState.update {
                    it.copy(
                        selectedKitchenMenu = menu,
                        selectedKitchenAdminItems = it.selectedKitchenAdminItems.filterNot { item ->
                            menu.sections.none { section -> section.items.any { dish -> dish.id == item.id } }
                        }
                    )
                }
            }
    }

    fun clear() {
        _uiState.value = AdminContentModerationUiState()
    }
}
