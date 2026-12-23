package com.tab5a.mobile.feature.kitchen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.data.repository.FollowRepository
import com.tab5a.mobile.data.repository.KitchenDiscoveryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.time.Duration
import java.time.Instant

/** Customer location sent with the kitchen details request; null when permission was not granted. */
data class CustomerLocation(val latitude: Double, val longitude: Double)

data class KitchenDetailsUiState(
    val kitchenId: Long? = null,
    val isLoading: Boolean = false,
    val details: KitchenDetailsDto? = null,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
    // menu (KIT-02) loads separately so a menu failure doesn't hide the profile
    val isMenuLoading: Boolean = false,
    val menu: KitchenMenuDto? = null,
    val menuErrorMessage: String? = null,
    val isUpdatingFollow: Boolean = false,
    val followMessage: String? = null
)

/** Kitchen page: profile and delivery quote (KIT-01 / TAB-180) and menu (KIT-02 / TAB-181). */
class KitchenDetailsViewModel(
    private val repository: KitchenDiscoveryRepository =
        KitchenDiscoveryRepository(ApiClient.kitchenDiscoveryApi),
    // offer expiry (KIT-04) is measured against this; tests pass a fixed time
    private val clock: () -> Instant = Instant::now,
    followRepository: FollowRepository? = null
) : ViewModel() {

    private val resolvedFollowRepository: FollowRepository by lazy {
        followRepository ?: FollowRepository(ApiClient.followApi)
    }

    private val _uiState = MutableStateFlow(KitchenDetailsUiState())
    val uiState: StateFlow<KitchenDetailsUiState> = _uiState.asStateFlow()

    private var lastLocation: CustomerLocation? = null
    private var detailsJob: Job? = null
    private var menuJob: Job? = null
    private var offerExpiryJob: Job? = null

    /**
     * Loads a kitchen and its menu straight away. The last known location (if any) is used for the
     * quote; a fresher one arrives later through [updateLocation].
     */
    fun open(kitchenId: Long, location: CustomerLocation? = null) {
        if (location != null) lastLocation = location
        val current = _uiState.value
        // keep what we have while refreshing the same kitchen, clear it for a new one
        _uiState.value = if (current.kitchenId == kitchenId) {
            current.copy(isNotFound = false, errorMessage = null, menuErrorMessage = null)
        } else {
            KitchenDetailsUiState(kitchenId = kitchenId)
        }
        loadDetails(kitchenId)
        loadMenu(kitchenId)
    }

    /**
     * Called when the customer's location is ready. Reloads the open kitchen so the delivery quote
     * uses it; the profile already on screen stays while this runs.
     */
    fun updateLocation(kitchenId: Long, location: CustomerLocation?) {
        if (location == null || location == lastLocation) return
        lastLocation = location
        val state = _uiState.value
        if (state.kitchenId == kitchenId && !state.isNotFound) loadDetails(kitchenId)
    }

    fun retry() {
        val state = _uiState.value
        val kitchenId = state.kitchenId ?: return
        _uiState.update { it.copy(isNotFound = false, errorMessage = null) }
        loadDetails(kitchenId)
        if (state.menu == null) loadMenu(kitchenId)
    }

    fun retryMenu() {
        _uiState.value.kitchenId?.let { loadMenu(it) }
    }

    fun clearFollowMessage() {
        _uiState.update { it.copy(followMessage = null) }
    }

    fun syncFollowStatus(ownerUserId: Long, status: String?) {
        _uiState.update { state ->
            val current = state.details ?: return@update state
            if (current.ownerUserId != ownerUserId || current.followStatusByMe == status) return@update state
            val wasAccepted = current.followStatusByMe == "ACCEPTED"
            val nowAccepted = status == "ACCEPTED"
            val delta = when {
                !wasAccepted && nowAccepted -> 1
                wasAccepted && !nowAccepted -> -1
                else -> 0
            }
            state.copy(
                details = current.copy(
                    followStatusByMe = status,
                    followerCount = (current.followerCount + delta).coerceAtLeast(0)
                )
            )
        }
    }

    fun toggleFollow(onStatusChanged: (ownerUserId: Long, status: String?) -> Unit = { _, _ -> }) {
        val state = _uiState.value
        val details = state.details ?: return
        val ownerId = details.ownerUserId ?: return
        if (state.isUpdatingFollow) return

        val previous = details
        val previousStatus = details.followStatusByMe
        val isFollowingOrPending = previousStatus == "ACCEPTED" || previousStatus == "PENDING"
        val optimisticStatus = if (isFollowingOrPending) null else "ACCEPTED"
        val optimisticDelta = when {
            isFollowingOrPending && previousStatus == "ACCEPTED" -> -1
            !isFollowingOrPending -> 1
            else -> 0
        }

        _uiState.update {
            it.copy(
                isUpdatingFollow = true,
                followMessage = null,
                details = details.copy(
                    followStatusByMe = optimisticStatus,
                    followerCount = (details.followerCount + optimisticDelta).coerceAtLeast(0)
                )
            )
        }

        viewModelScope.launch {
            try {
                if (isFollowingOrPending) {
                    resolvedFollowRepository.unfollowUser(ownerId)
                    _uiState.update { it.copy(isUpdatingFollow = false) }
                    onStatusChanged(ownerId, null)
                } else {
                    val response = resolvedFollowRepository.followUser(ownerId)
                    val resolved = response.status.ifBlank { "ACCEPTED" }
                    val finalDelta = if (resolved == "ACCEPTED") 1 else 0
                    _uiState.update { current ->
                        current.copy(
                            isUpdatingFollow = false,
                            details = current.details?.takeIf { it.id == previous.id }?.copy(
                                followStatusByMe = resolved,
                                followerCount = (previous.followerCount + finalDelta).coerceAtLeast(0)
                            ) ?: current.details,
                            followMessage = if (resolved == "PENDING") "Follow request sent" else null
                        )
                    }
                    onStatusChanged(ownerId, resolved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = (e as? HttpException)?.response()?.errorBody()?.string()?.let { raw ->
                    Regex("\"(?:message|error)\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
                } ?: "Couldn't update follow. Please try again."
                _uiState.update { current ->
                    current.copy(
                        isUpdatingFollow = false,
                        details = current.details?.takeIf { it.id == previous.id }?.let { previous } ?: current.details,
                        followMessage = msg
                    )
                }
            }
        }
    }

    private fun loadDetails(kitchenId: Long) {
        detailsJob?.cancel()
        _uiState.update { it.copy(isLoading = true) }

        detailsJob = viewModelScope.launch {
            try {
                val details = repository.getKitchenDetails(
                    kitchenId = kitchenId,
                    lat = lastLocation?.latitude,
                    lng = lastLocation?.longitude
                )
                _uiState.update { it.copy(isLoading = false, details = details, errorMessage = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                _uiState.update {
                    if (e.code() == 404) {
                        it.copy(isLoading = false, details = null, isNotFound = true)
                    } else {
                        it.copy(isLoading = false, errorMessage = "Couldn't load this kitchen. Please try again.")
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Couldn't load this kitchen. Check your connection and try again."
                    )
                }
            }
        }
    }

    /**
     * When the soonest offer ends, reload the menu: the server then leaves that dish out of Offers
     * and sends its normal price (KIT-04.4). The current menu stays on screen while it reloads.
     */
    private fun scheduleOfferExpiry(kitchenId: Long, menu: KitchenMenuDto) {
        offerExpiryJob?.cancel()
        val endsAt = MenuOffers.nextExpiry(menu, clock()) ?: return
        offerExpiryJob = viewModelScope.launch {
            // a second's margin so the server sees it as ended too
            delay(Duration.between(clock(), endsAt).toMillis() + EXPIRY_MARGIN_MS)
            if (_uiState.value.kitchenId == kitchenId) loadMenu(kitchenId)
        }
    }

    private fun loadMenu(kitchenId: Long) {
        offerExpiryJob?.cancel()
        menuJob?.cancel()
        _uiState.update { it.copy(isMenuLoading = true, menuErrorMessage = null) }

        menuJob = viewModelScope.launch {
            try {
                val menu = repository.getKitchenMenu(kitchenId)
                _uiState.update { it.copy(isMenuLoading = false, menu = menu) }
                scheduleOfferExpiry(kitchenId, menu)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // a 404 here means the kitchen is gone; the details call shows "Kitchen not found"
                _uiState.update {
                    it.copy(isMenuLoading = false, menuErrorMessage = "Couldn't load the menu.")
                }
            }
        }
    }

    private companion object {
        const val EXPIRY_MARGIN_MS = 1_000L
    }
}
