package com.tab5a.mobile.feature.admin.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.AdminVendorApplicationDetailDto
import com.tab5a.mobile.core.network.AdminVendorApplicationSummaryDto
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.data.repository.AdminVendorApplicationsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminVendorApplicationsUiState(
    val selectedStatus: String? = VendorApplicationStatuses.PENDING,
    val selectedNeighborhood: String? = null,
    val selectedCategory: String? = null,
    val searchQuery: String = "",
    val items: List<AdminVendorApplicationSummaryDto> = emptyList(),
    val page: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val pendingCount: Long = 0,
    val approvedCount: Long = 0,
    val rejectedCount: Long = 0,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val selectedDetail: AdminVendorApplicationDetailDto? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: String? = null,
    val isDeciding: Boolean = false,
    val decisionErrorMessage: String? = null,
    val actionFeedbackMessage: String? = null
)

// viewmodel for VEND-04 (admin queue, filters, detail view) + ADM-04/ADM-05 decision integration
class AdminVendorApplicationsViewModel(
    private val repository: AdminVendorApplicationsRepository =
        AdminVendorApplicationsRepository(ApiClient.adminVendorApplicationsApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminVendorApplicationsUiState())
    val uiState: StateFlow<AdminVendorApplicationsUiState> = _uiState.asStateFlow()

    companion object {
        private const val PAGE_SIZE = 20
        private const val MAX_REASON_LENGTH = 500
    }

    fun loadApplications(isRefresh: Boolean = false, loadNextPage: Boolean = false) {
        val current = _uiState.value
        if (loadNextPage && (!current.hasNext || current.isLoadingMore || current.isLoading)) {
            return
        }

        val targetPage = if (loadNextPage) current.page + 1 else 0

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && !loadNextPage,
                    isRefreshing = isRefresh,
                    isLoadingMore = loadNextPage,
                    errorMessage = null
                )
            }
            try {
                val response = repository.listApplications(
                    status = current.selectedStatus,
                    neighborhood = current.selectedNeighborhood,
                    category = current.selectedCategory,
                    search = current.searchQuery.trim().ifEmpty { null },
                    page = targetPage,
                    size = PAGE_SIZE
                )
                _uiState.update { state ->
                    val mergedItems = if (loadNextPage) {
                        (state.items + response.content).distinctBy { it.applicationId }
                    } else {
                        response.content
                    }
                    state.copy(
                        items = mergedItems,
                        page = response.page,
                        totalElements = response.totalElements,
                        totalPages = response.totalPages,
                        hasNext = response.hasNext,
                        pendingCount = response.pendingCount,
                        approvedCount = response.approvedCount,
                        rejectedCount = response.rejectedCount,
                        isLoading = false,
                        isRefreshing = false,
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
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = e.message ?: "Failed to load vendor applications"
                    )
                }
            }
        }
    }

    fun selectStatus(status: String?) {
        if (_uiState.value.selectedStatus == status) return
        _uiState.update { it.copy(selectedStatus = status) }
        loadApplications(isRefresh = false)
    }

    fun selectNeighborhood(neighborhood: String?) {
        if (_uiState.value.selectedNeighborhood == neighborhood) return
        _uiState.update { it.copy(selectedNeighborhood = neighborhood) }
        loadApplications(isRefresh = false)
    }

    fun selectCategory(category: String?) {
        if (_uiState.value.selectedCategory == category) return
        _uiState.update { it.copy(selectedCategory = category) }
        loadApplications(isRefresh = false)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        loadApplications(isRefresh = false)
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                selectedNeighborhood = null,
                selectedCategory = null,
                searchQuery = ""
            )
        }
        loadApplications(isRefresh = false)
    }

    // vend-04: inspect full application detail including private exactAddress
    fun openApplicationDetail(applicationId: Long) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingDetail = true,
                    detailErrorMessage = null,
                    decisionErrorMessage = null
                )
            }
            try {
                val detail = repository.getApplicationDetail(applicationId)
                _uiState.update {
                    it.copy(
                        selectedDetail = detail,
                        isLoadingDetail = false,
                        detailErrorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingDetail = false,
                        detailErrorMessage = e.message ?: "Failed to load application details"
                    )
                }
            }
        }
    }

    fun dismissDetail() {
        _uiState.update {
            it.copy(
                selectedDetail = null,
                isLoadingDetail = false,
                detailErrorMessage = null,
                decisionErrorMessage = null
            )
        }
    }

    // adm-05: approve pending application and refresh queue + tab counts
    fun approveApplication(applicationId: Long) {
        if (_uiState.value.isDeciding) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isDeciding = true, decisionErrorMessage = null, actionFeedbackMessage = null)
            }
            try {
                val updated = repository.decideApplication(
                    applicationId = applicationId,
                    decision = VendorApplicationStatuses.APPROVED
                )
                _uiState.update { state ->
                    state.copy(
                        isDeciding = false,
                        selectedDetail = if (state.selectedDetail?.applicationId == applicationId) updated else state.selectedDetail,
                        actionFeedbackMessage = "${updated.kitchenName} approved and upgraded to Vendor."
                    )
                }
                loadApplications(isRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeciding = false,
                        decisionErrorMessage = e.message ?: "Failed to approve application"
                    )
                }
            }
        }
    }

    // adm-04: reject pending application with mandatory reason (1..500 chars)
    fun rejectApplication(
        applicationId: Long,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_uiState.value.isDeciding) return

        val trimmed = reason.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(decisionErrorMessage = "A rejection reason is required.") }
            return
        }
        if (trimmed.length > MAX_REASON_LENGTH) {
            _uiState.update {
                it.copy(decisionErrorMessage = "Rejection reason must be at most $MAX_REASON_LENGTH characters.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isDeciding = true, decisionErrorMessage = null, actionFeedbackMessage = null)
            }
            try {
                val updated = repository.decideApplication(
                    applicationId = applicationId,
                    decision = VendorApplicationStatuses.REJECTED,
                    reason = trimmed
                )
                _uiState.update { state ->
                    state.copy(
                        isDeciding = false,
                        selectedDetail = if (state.selectedDetail?.applicationId == applicationId) updated else state.selectedDetail,
                        actionFeedbackMessage = "${updated.kitchenName} declined with note."
                    )
                }
                onSuccess()
                loadApplications(isRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeciding = false,
                        decisionErrorMessage = e.message ?: "Failed to reject application"
                    )
                }
            }
        }
    }

    fun clearDecisionError() {
        _uiState.update { it.copy(decisionErrorMessage = null) }
    }

    fun clearActionFeedback() {
        _uiState.update { it.copy(actionFeedbackMessage = null) }
    }
}