package com.tab5a.mobile.feature.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.push.OrderPush
import com.tab5a.mobile.core.push.OrderPushEvents
import kotlinx.coroutines.flow.Flow
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.data.repository.OrderActionException
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import kotlinx.coroutines.CancellationException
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
    val message: String? = null
) {
    fun ordersIn(section: OrderSection): List<VendorOrderDto> = orders.filter { it.status == section.status }
    fun count(section: OrderSection): Int = orders.count { it.status == section.status }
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

    /** First load when the Orders tab opens; later calls refresh quietly. */
    fun load() = fetch(refreshing = _uiState.value.hasLoaded)

    fun refresh() = fetch(refreshing = true)

    fun selectSection(section: OrderSection) {
        _uiState.update { it.copy(selectedSection = section) }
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
    }

    private fun replace(updated: VendorOrderDto) {
        _uiState.update { state ->
            state.copy(orders = state.orders.map { if (it.id == updated.id) updated else it })
        }
    }

    fun reset() {
        generation++
        _uiState.value = VendorOrdersUiState()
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
        }
    }

    private companion object {
        const val GENERIC_ERROR = "Couldn't update the order. Check your connection and try again."
    }
}
