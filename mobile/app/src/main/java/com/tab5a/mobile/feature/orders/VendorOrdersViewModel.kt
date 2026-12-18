package com.tab5a.mobile.feature.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.push.OrderPush
import com.tab5a.mobile.core.push.OrderPushEvents
import kotlinx.coroutines.flow.Flow
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.core.network.VendorOrderSummaryDto
import com.tab5a.mobile.data.repository.OrderActionException
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The choices in the vendor's availability menu (ORD-01, TAB-312). */
enum class AvailabilityChoice(val label: String, val status: String, val busyMinutes: Int?) {
    OPEN("Open", "OPEN", null),
    BUSY_30("Busy for 30 min", "BUSY", 30),
    BUSY_60("Busy for 60 min", "BUSY", 60),
    CLOSED("Closed", "CLOSED", null)
}

/** One choice in a reason dialog; the code is what the backend expects. OTHER needs a note. */
data class ReasonOption(val code: String, val label: String) {
    val needsNote: Boolean get() = code == "OTHER"
}

/** The reason lists for reject (ORD-03), cancel and refused (ORD-04). */
object OrderReasons {
    private val OTHER = ReasonOption("OTHER", "Other")

    val REJECT = listOf(
        ReasonOption("OUT_OF_INGREDIENT", "Out of an ingredient"),
        ReasonOption("TOO_BUSY", "Too busy"),
        ReasonOption("CLOSING_EARLY", "Closing early"),
        ReasonOption("OUTSIDE_DELIVERY_AREA", "Outside delivery area"),
        OTHER
    )

    val CANCEL = listOf(
        ReasonOption("OUT_OF_INGREDIENT", "Out of an ingredient"),
        ReasonOption("KITCHEN_PROBLEM", "Kitchen problem"),
        OTHER
    )

    val REFUSED = listOf(
        ReasonOption("CUSTOMER_REFUSED", "Customer refused"),
        ReasonOption("CUSTOMER_UNREACHABLE", "Customer unreachable"),
        ReasonOption("WRONG_ADDRESS", "Wrong address"),
        OTHER
    )
}

/** How much time a vendor can add to an order in the kitchen (ORD-04). */
val EXTRA_MINUTE_CHOICES = listOf(10, 15, 30)

/** Level-2 filter pills for the Active Orders sub-tab. */
enum class ActiveOrderFilter(val label: String) {
    ALL("All"),
    NEW("New"),
    PREPARING("Preparing"),
    READY("Ready"),
    ON_THE_WAY("On the way")
}

/** Date/status filter pills for the Past Orders sub-tab. */
enum class PastOrderFilter(val label: String, val apiValue: String) {
    ALL("All", "ALL"),
    TODAY("Today", "TODAY"),
    THIS_WEEK("This Week", "THIS_WEEK"),
    CANCELLED("Cancelled", "CANCELLED")
}

data class VendorOrdersUiState(
    val orders: List<VendorOrderDto> = emptyList(),
    val selectedSection: OrderSection = OrderSection.NEW,
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val availability: VendorKitchenAvailabilityDto? = null,
    val isUpdatingAvailability: Boolean = false,
    val availabilityError: String? = null,
    /** Orders with an accept / reject on its way, so their buttons are disabled. */
    val busyOrderIds: Set<Long> = emptySet(),
    /** One-off message after an action ("Order #7 accepted"); the screen shows it once and clears it. */
    val message: String? = null,
    // Summary & live metrics for unified My Kitchen / My Orders shell
    val summary: VendorOrderSummaryDto? = null,
    // Active sub-tab search & filters
    val activeSearchQuery: String = "",
    val activeStatusFilter: ActiveOrderFilter = ActiveOrderFilter.ALL,
    val activeFulfillmentFilter: String? = null, // DELIVERY | PICKUP | MEETING_POINT | null
    val activePaymentFilter: String? = null,     // COD | ONLINE | null
    // Past sub-tab state
    val pastOrders: List<VendorOrderDto> = emptyList(),
    val pastHasLoaded: Boolean = false,
    val isLoadingPast: Boolean = false,
    val isLoadingMorePast: Boolean = false,
    val pastError: String? = null,
    val pastPage: Int = 0,
    val pastHasNext: Boolean = false,
    val pastTotalElements: Long = 0,
    val pastCompletedCount: Long = 0,
    val pastAverageRating: Double? = null,
    val pastRatingCount: Int = 0,
    val pastFilter: PastOrderFilter = PastOrderFilter.ALL,
    val pastSearchQuery: String = ""
) {
    fun ordersIn(section: OrderSection): List<VendorOrderDto> = orders.filter { it.status == section.status }
    fun count(section: OrderSection): Int = orders.count { it.status == section.status }

    val activeCount: Int get() = orders.size
    val needsConfirmationCount: Int get() = count(OrderSection.NEW)
    val inProgressCount: Int get() = orders.count { it.status in setOf("PREPARING", "READY", "OUT_FOR_DELIVERY") }

    val filteredActiveOrders: List<VendorOrderDto>
        get() {
            val q = activeSearchQuery.trim().lowercase()
            return orders.filter { order ->
                val statusOk = when (activeStatusFilter) {
                    ActiveOrderFilter.ALL -> true
                    ActiveOrderFilter.NEW -> order.status == "PLACED"
                    ActiveOrderFilter.PREPARING -> order.status == "PREPARING"
                    ActiveOrderFilter.READY -> order.status == "READY"
                    ActiveOrderFilter.ON_THE_WAY -> order.status == "OUT_FOR_DELIVERY"
                }
                val fulfillmentOk = activeFulfillmentFilter == null || order.fulfillmentType == activeFulfillmentFilter
                val paymentOk = when (activePaymentFilter) {
                    null -> true
                    "COD" -> order.paymentMethodId.equals("cod", ignoreCase = true) ||
                        order.paymentMethodId.equals("cash_on_delivery", ignoreCase = true)
                    "ONLINE" -> !order.paymentMethodId.equals("cod", ignoreCase = true) &&
                        !order.paymentMethodId.equals("cash_on_delivery", ignoreCase = true)
                    else -> true
                }
                val queryOk = q.isEmpty() ||
                    order.id.toString().contains(q) ||
                    (order.orderNumber ?: "TB-${order.id}").lowercase().contains(q) ||
                    order.customerName.lowercase().contains(q) ||
                    order.address.lowercase().contains(q)
                statusOk && fulfillmentOk && paymentOk && queryOk
            }
        }
}

/**
 * The vendor's live order queue (ORD-02, TAB-315) and their Open / Busy / Closed switch (TAB-312).
 * Loads when the screen opens and on pull-to-refresh; there's no polling (pushes come with ORD-06).
 */
class VendorOrdersViewModel(
    private val repository: VendorOrdersRepository =
        VendorOrdersRepository(ApiClient.vendorOrdersApi, ApiClient.vendorAvailabilityApi),
    pushes: Flow<OrderPush> = OrderPushEvents.events
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorOrdersUiState())
    val uiState: StateFlow<VendorOrdersUiState> = _uiState.asStateFlow()

    init {
        // ORD-06: a push about any order re-fetches the queue once it's on screen
        viewModelScope.launch {
            pushes.collect { if (_uiState.value.hasLoaded) refresh() }
        }
    }

    // bumped on reset (logout) so a late answer for the previous vendor is dropped
    private var generation = 0L
    private var pastSearchJob: Job? = null

    /** First load when the Orders tab opens; later calls refresh quietly. */
    fun load() = fetch(refreshing = _uiState.value.hasLoaded)

    fun refresh() = fetch(refreshing = true)

    fun selectSection(section: OrderSection) {
        _uiState.update { it.copy(selectedSection = section) }
    }

    fun onActiveSearchChange(query: String) {
        _uiState.update { it.copy(activeSearchQuery = query) }
    }

    fun setActiveStatusFilter(filter: ActiveOrderFilter) {
        _uiState.update { it.copy(activeStatusFilter = filter) }
    }

    fun setActiveExtraFilters(fulfillment: String?, payment: String?) {
        _uiState.update {
            it.copy(activeFulfillmentFilter = fulfillment, activePaymentFilter = payment)
        }
    }

    fun setPastFilter(filter: PastOrderFilter) {
        if (_uiState.value.pastFilter == filter && _uiState.value.pastHasLoaded) return
        _uiState.update { it.copy(pastFilter = filter) }
        loadPastOrders(reset = true)
    }

    fun onPastSearchChange(query: String) {
        _uiState.update { it.copy(pastSearchQuery = query) }
        pastSearchJob?.cancel()
        pastSearchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadPastOrders(reset = true)
        }
    }

    fun loadPastOrders(reset: Boolean = true) {
        val current = _uiState.value
        val nextPage = if (reset) 0 else current.pastPage + 1
        if (!reset && (!current.pastHasNext || current.isLoadingMorePast)) return
        val token = generation
        val filter = current.pastFilter
        val query = current.pastSearchQuery
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPast = if (reset) true else it.isLoadingPast,
                    isLoadingMorePast = if (!reset) true else it.isLoadingMorePast,
                    pastError = null
                )
            }
            try {
                val response = repository.getPastOrders(
                    page = nextPage,
                    size = PAST_PAGE_SIZE,
                    search = query,
                    filter = filter.apiValue
                )
                if (token != generation) return@launch
                if (_uiState.value.pastFilter != filter || _uiState.value.pastSearchQuery != query) return@launch
                _uiState.update { state ->
                    state.copy(
                        pastOrders = if (reset) response.orders else state.pastOrders + response.orders,
                        pastHasLoaded = true,
                        isLoadingPast = false,
                        isLoadingMorePast = false,
                        pastError = null,
                        pastPage = response.page,
                        pastHasNext = response.hasNext,
                        pastTotalElements = response.totalElements,
                        pastCompletedCount = response.completedCount,
                        pastAverageRating = response.averageRating,
                        pastRatingCount = response.ratingCount
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoadingPast = false,
                        isLoadingMorePast = false,
                        pastError = "Couldn't load past orders. Tap retry to try again."
                    )
                }
            }
        }
    }

    fun toggleTakingOrders(isOpen: Boolean) {
        setAvailability(if (isOpen) AvailabilityChoice.OPEN else AvailabilityChoice.CLOSED)
    }

    fun setAvailability(choice: AvailabilityChoice) {
        val token = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingAvailability = true, availabilityError = null) }
            try {
                val updated = repository.setAvailability(choice.status, choice.busyMinutes)
                if (token != generation) return@launch
                _uiState.update { it.copy(availability = updated, isUpdatingAvailability = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(isUpdatingAvailability = false, availabilityError = "Couldn't change your status. Please try again.")
                }
            }
        }
    }

    /** ORD-03: PLACED → PREPARING; the card moves to Preparing. */
    fun accept(orderId: Long, prepTimeMinutes: Int) = act(orderId) {
        val updated = repository.accept(orderId, prepTimeMinutes)
        replace(updated)
        "Order #$orderId accepted"
    }

    /** ORD-03: PLACED → REJECTED; the card leaves the queue. */
    fun reject(orderId: Long, reason: ReasonOption, note: String?) = act(orderId) {
        repository.reject(orderId, reason.code, clean(note))
        remove(orderId)
        "Order #$orderId rejected"
    }

    /** ORD-04: PREPARING → READY. */
    fun markReady(orderId: Long) = act(orderId) {
        replace(repository.markReady(orderId))
        "Order #$orderId is ready"
    }

    /** ORD-04: READY → OUT_FOR_DELIVERY. */
    fun markOutForDelivery(orderId: Long) = act(orderId) {
        replace(repository.markOutForDelivery(orderId))
        "Order #$orderId is on its way"
    }

    /** ORD-04: OUT_FOR_DELIVERY → DELIVERED; the card leaves the queue. */
    fun markDelivered(orderId: Long) = act(orderId) {
        repository.markDelivered(orderId)
        remove(orderId)
        "Order #$orderId delivered"
    }

    /** ORD-04: OUT_FOR_DELIVERY → REFUSED; the card leaves the queue. */
    fun markRefused(orderId: Long, reason: ReasonOption, note: String?) = act(orderId) {
        repository.markRefused(orderId, reason.code, clean(note))
        remove(orderId)
        "Order #$orderId marked as refused"
    }

    /** ORD-04: PREPARING / READY → CANCELLED; the card leaves the queue. */
    fun cancel(orderId: Long, reason: ReasonOption, note: String?) = act(orderId) {
        repository.cancel(orderId, reason.code, clean(note))
        remove(orderId)
        "Order #$orderId cancelled"
    }

    /** ORD-04: pushes the promised time back by 10, 15 or 30 minutes. */
    fun extendEta(orderId: Long, extraMinutes: Int) = act(orderId) {
        replace(repository.extendEta(orderId, extraMinutes))
        "Added $extraMinutes min to order #$orderId"
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private fun act(orderId: Long, action: suspend () -> String) {
        if (orderId in _uiState.value.busyOrderIds) return
        // marked before launching so a quick second tap is already ignored
        _uiState.update { it.copy(busyOrderIds = it.busyOrderIds + orderId) }
        val token = generation
        viewModelScope.launch {
            val message = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: OrderActionException) {
                if (e.code == "ORDER_STATUS_CHANGED") {
                    // someone (or the timer) got there first: show the order as it is now
                    if (token == generation) fetch(refreshing = true)
                    "This order was already updated"
                } else {
                    e.message ?: GENERIC_ERROR
                }
            } catch (_: Exception) {
                GENERIC_ERROR
            }
            if (token != generation) return@launch
            _uiState.update { it.copy(busyOrderIds = it.busyOrderIds - orderId, message = message) }
        }
    }

    private fun clean(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }

    private fun remove(orderId: Long) {
        _uiState.update { state -> state.copy(orders = state.orders.filterNot { it.id == orderId }) }
        refreshSummaryQuietly()
        if (_uiState.value.pastHasLoaded) {
            loadPastOrders(reset = true)
        }
    }

    private fun replace(updated: VendorOrderDto) {
        _uiState.update { state ->
            state.copy(orders = state.orders.map { if (it.id == updated.id) updated else it })
        }
    }

    fun reset() {
        generation++
        pastSearchJob?.cancel()
        pastSearchJob = null
        _uiState.value = VendorOrdersUiState()
    }

    private fun refreshSummaryQuietly() {
        val token = generation
        viewModelScope.launch {
            try {
                val summary = repository.getOrderSummary()
                if (token == generation) {
                    _uiState.update { it.copy(summary = summary) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // summary metrics are optional enrichment; never hide the live queue
            }
        }
    }

    private fun fetch(refreshing: Boolean) {
        val token = generation
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = !refreshing, isRefreshing = refreshing, error = null)
            }
            try {
                val orders = repository.getActiveOrders()
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(orders = orders, hasLoaded = true, isLoading = false, isRefreshing = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = "Couldn't load your orders. Pull down to try again.")
                }
            }
            // the status is separate so a hiccup there never hides the orders
            try {
                val availability = repository.getAvailability()
                if (token != generation) return@launch
                _uiState.update { it.copy(availability = availability, availabilityError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update { it.copy(availabilityError = "Couldn't load your status.") }
            }
            refreshSummaryQuietly()
        }
    }

    private companion object {
        const val GENERIC_ERROR = "Couldn't update the order. Check your connection and try again."
        const val SEARCH_DEBOUNCE_MS = 300L
        const val PAST_PAGE_SIZE = 20
    }
}
