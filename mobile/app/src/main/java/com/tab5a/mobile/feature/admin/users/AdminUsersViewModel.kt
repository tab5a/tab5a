package com.tab5a.mobile.feature.admin.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.AdminUserDirectoryItemDto
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.data.repository.AdminUsersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminUsersUiState(
    val users: List<AdminUserDirectoryItemDto> = emptyList(),
    val searchQuery: String = "",
    val banFilter: Boolean? = null,
    val page: Int = 0,
    val totalPages: Int = 0,
    val totalElements: Long = 0,
    val hasNext: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val updatingUserIds: Set<Long> = emptySet(),
    val errorMessage: String? = null,
    val actionMessage: String? = null
)

class AdminUsersViewModel(
    private val repository: AdminUsersRepository = AdminUsersRepository(ApiClient.adminUsersApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUsersUiState())
    val uiState: StateFlow<AdminUsersUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    companion object {
        private const val PAGE_SIZE = 20
    }

    fun loadUsers() = requestPage(page = 0, append = false)

    fun refresh() = requestPage(page = 0, append = false)

    fun loadNextPage() {
        val state = _uiState.value
        if (state.hasNext && !state.isLoading && !state.isLoadingMore) {
            requestPage(page = state.page + 1, append = true)
        }
    }

    fun onSearchChange(value: String) {
        _uiState.update { it.copy(searchQuery = value, actionMessage = null) }
    }

    fun submitSearch() = requestPage(page = 0, append = false)

    fun setBanFilter(value: Boolean?) {
        if (_uiState.value.banFilter == value) return
        _uiState.update { it.copy(banFilter = value, actionMessage = null) }
        requestPage(page = 0, append = false)
    }

    fun updateBanStatus(userId: Long, isBanned: Boolean) {
        if (userId in _uiState.value.updatingUserIds) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updatingUserIds = it.updatingUserIds + userId,
                    errorMessage = null,
                    actionMessage = null
                )
            }
            try {
                val response = repository.updateBanStatus(userId, isBanned)
                if (!response.isSuccessful) {
                    throw IllegalStateException(errorMessage(response, "Could not update this user's status."))
                }
                _uiState.update {
                    it.copy(
                        updatingUserIds = it.updatingUserIds - userId,
                        actionMessage = if (isBanned) "User banned." else "User unbanned."
                    )
                }
                requestPage(page = 0, append = false, clearActionMessage = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        updatingUserIds = it.updatingUserIds - userId,
                        errorMessage = e.message ?: "Could not update this user's status."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, actionMessage = null) }
    }

    fun clear() {
        loadJob?.cancel()
        loadJob = null
        _uiState.value = AdminUsersUiState()
    }

    private fun requestPage(page: Int, append: Boolean, clearActionMessage: Boolean = true) {
        val state = _uiState.value
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !append,
                    isLoadingMore = append,
                    errorMessage = null,
                    actionMessage = if (clearActionMessage) null else it.actionMessage
                )
            }
            try {
                val response = repository.listUsers(
                    search = state.searchQuery.trim().ifEmpty { null },
                    isBanned = state.banFilter,
                    page = page,
                    size = PAGE_SIZE
                )
                if (!response.isSuccessful) {
                    throw IllegalStateException(errorMessage(response, "Could not load users."))
                }
                val body = response.body()
                    ?: throw IllegalStateException("The server returned an empty user list.")
                val pageNumber = body.page?.number ?: body.number ?: page
                val totalPages = body.page?.totalPages ?: body.totalPages ?: 0
                val totalElements = body.page?.totalElements ?: body.totalElements ?: 0L
                val pageUsers = body.content.orEmpty()

                _uiState.update { current ->
                    current.copy(
                        users = if (append) (current.users + pageUsers).distinctBy { it.id } else pageUsers,
                        page = pageNumber,
                        totalPages = totalPages,
                        totalElements = totalElements,
                        hasNext = pageNumber + 1 < totalPages,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Could not load users."
                    )
                }
            }
        }
    }

    private fun errorMessage(response: retrofit2.Response<*>, fallback: String): String {
        val body = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val fieldMessage = listOf("message", "reason", "error").firstNotNullOfOrNull { field ->
            Regex("\"$field\"\\s*:\\s*\"([^\"]+)\"")
                .find(body)
                ?.groupValues
                ?.getOrNull(1)
        }
        return fieldMessage ?: "$fallback (HTTP ${response.code()})."
    }
}
