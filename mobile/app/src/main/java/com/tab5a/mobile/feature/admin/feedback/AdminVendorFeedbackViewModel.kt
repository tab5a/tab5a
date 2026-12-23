package com.tab5a.mobile.feature.admin.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.AdminKitchenReviewDto
import com.tab5a.mobile.core.network.AdminVendorSupportRequestDto
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.KitchenReviewsApi
import com.tab5a.mobile.core.network.UpdateSupportCaseRequestDto
import com.tab5a.mobile.core.network.VendorSupportApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminVendorFeedbackState(
    val vendorRequests: List<AdminVendorSupportRequestDto> = emptyList(),
    val reviews: List<AdminKitchenReviewDto> = emptyList(),
    val search: String = "",
    val status: String? = null,
    val rating: Int? = null,
    val fromDate: String = "",
    val toDate: String = "",
    val requestPage: Int = 0,
    val requestPages: Int = 0,
    val reviewPage: Int = 0,
    val reviewPages: Int = 0,
    val requestLoading: Boolean = false,
    val reviewLoading: Boolean = false,
    val isSaving: Boolean = false,
    val selectedRequestId: Long? = null,
    val selectedReviewId: Long? = null,
    val error: String? = null,
    val message: String? = null
)

class AdminVendorFeedbackViewModel(
    private val supportApi: VendorSupportApi = ApiClient.vendorSupportApi,
    private val reviewsApi: KitchenReviewsApi = ApiClient.kitchenReviewsApi
) : ViewModel() {
    private val mutableState = MutableStateFlow(AdminVendorFeedbackState())
    val state = mutableState.asStateFlow()

    fun updateSearch(value: String) { mutableState.update { it.copy(search = value) } }
    fun updateDates(from: String, to: String) { mutableState.update { it.copy(fromDate = from, toDate = to) } }
    fun updateStatus(value: String?) { mutableState.update { it.copy(status = value) } }
    fun updateRating(value: Int?) { mutableState.update { it.copy(rating = value) } }
    fun selectRequest(id: Long?) { mutableState.update { it.copy(selectedRequestId = id) } }
    fun selectReview(id: Long?) { mutableState.update { it.copy(selectedReviewId = id) } }

    fun loadRequests(page: Int = 0, append: Boolean = false) {
        val filters = mutableState.value
        viewModelScope.launch {
            mutableState.update { it.copy(requestLoading = true, error = null) }
            try {
                val result = supportApi.adminList(
                    page = page,
                    search = filters.search.trim().takeIf(String::isNotEmpty),
                    status = filters.status,
                    fromDate = filters.fromDate.takeIf(String::isNotBlank),
                    toDate = filters.toDate.takeIf(String::isNotBlank)
                )
                mutableState.update {
                    it.copy(
                        vendorRequests = if (append) it.vendorRequests + result.content else result.content,
                        requestPage = result.page,
                        requestPages = result.totalPages,
                        requestLoading = false
                    )
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableState.update { it.copy(requestLoading = false, error = "Could not load vendor requests. Retry.") } }
        }
    }

    fun loadReviews(page: Int = 0, append: Boolean = false) {
        val filters = mutableState.value
        viewModelScope.launch {
            mutableState.update { it.copy(reviewLoading = true, error = null) }
            try {
                val result = reviewsApi.adminList(
                    page = page,
                    search = filters.search.trim().takeIf(String::isNotEmpty),
                    rating = filters.rating,
                    fromDate = filters.fromDate.takeIf(String::isNotBlank),
                    toDate = filters.toDate.takeIf(String::isNotBlank)
                )
                mutableState.update {
                    it.copy(
                        reviews = if (append) it.reviews + result.content else result.content,
                        reviewPage = result.page,
                        reviewPages = result.totalPages,
                        reviewLoading = false
                    )
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableState.update { it.copy(reviewLoading = false, error = "Could not load kitchen reviews. Retry.") } }
        }
    }

    fun updateRequest(id: Long, status: String, response: String, internalNote: String) {
        viewModelScope.launch {
            mutableState.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                supportApi.adminUpdate(
                    id,
                    UpdateSupportCaseRequestDto(status, response.takeIf(String::isNotBlank), internalNote.takeIf(String::isNotBlank))
                )
                mutableState.update { it.copy(isSaving = false, message = "Vendor support request updated") }
                loadRequests(mutableState.value.requestPage)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableState.update { it.copy(isSaving = false, error = "Could not update the request. Retry.") } }
        }
    }
}
