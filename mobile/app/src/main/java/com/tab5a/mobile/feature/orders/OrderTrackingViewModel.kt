package com.tab5a.mobile.feature.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.push.OrderPush
import com.tab5a.mobile.core.push.OrderPushEvents
import kotlinx.coroutines.flow.Flow
import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.data.repository.CustomerOrdersRepository
import com.tab5a.mobile.data.repository.OrderActionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

data class OrderTrackingUiState(
    val orderId: Long? = null,
    val order: CustomerOrderDetailDto? = null,
    /** Server time minus phone time, so the cancel countdown follows the server's clock. */
    val serverOffset: Duration = Duration.ZERO,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isCancelling: Boolean = false,
    val error: String? = null,
    /** One-off message after cancelling; the screen shows it once and clears it. */
    val message: String? = null
)

/** The customer's tracking screen (ORD-05, TAB-325): load, pull-to-refresh and the 2-minute cancel. */
class OrderTrackingViewModel(
    private val repository: CustomerOrdersRepository = CustomerOrdersRepository(ApiClient.customerOrdersApi),
    // tests pass a fixed clock
    pushes: Flow<OrderPush> = OrderPushEvents.events,
    private val phoneClock: () -> Instant = Instant::now
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderTrackingUiState())
    val uiState: StateFlow<OrderTrackingUiState> = _uiState.asStateFlow()

    init {
        // ORD-06: a push about the order on screen re-fetches it
        viewModelScope.launch {
            pushes.collect { push ->
                val shown = _uiState.value.orderId
                if (shown != null && push.orderId == shown) refresh()
            }
        }
    }

    private var generation = 0L

    /** Opens [orderId]; opening the one already shown just refreshes it. */
    fun open(orderId: Long) {
        if (_uiState.value.orderId == orderId && _uiState.value.order != null) {
            refresh()
            return
        }
        generation++
        _uiState.value = OrderTrackingUiState(orderId = orderId)
        fetch(refreshing = false)
    }

    fun refresh() = fetch(refreshing = true)

    fun cancel() {
        val orderId = _uiState.value.orderId ?: return
        if (_uiState.value.isCancelling) return
        val token = generation
        _uiState.update { it.copy(isCancelling = true) }
        viewModelScope.launch {
            try {
                val updated = repository.cancel(orderId)
                if (token != generation) return@launch
                show(updated, isCancelling = false, message = "Your order was cancelled")
            } catch (e: CancellationException) {
                throw e
            } catch (e: OrderActionException) {
                if (token != generation) return@launch
                val message = if (e.code == "CANCEL_WINDOW_CLOSED") {
                    "Too late to cancel: the kitchen already has your order"
                } else {
                    e.message
                }
                _uiState.update { it.copy(isCancelling = false, message = message) }
                fetch(refreshing = true)
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update { it.copy(isCancelling = false, message = "Couldn't cancel. Check your connection and try again.") }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun close() {
        generation++
        _uiState.value = OrderTrackingUiState()
    }

    /** The server's time now, as best the phone can tell. */
    fun serverNow(): Instant = phoneClock().plus(_uiState.value.serverOffset)

    private fun fetch(refreshing: Boolean) {
        val orderId = _uiState.value.orderId ?: return
        val token = generation
        _uiState.update { it.copy(isLoading = !refreshing, isRefreshing = refreshing, error = null) }
        viewModelScope.launch {
            try {
                val order = repository.getOrder(orderId)
                if (token != generation) return@launch
                show(order)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = "Couldn't load your order. Pull down to try again.")
                }
            }
        }
    }

    private fun show(order: CustomerOrderDetailDto, isCancelling: Boolean = _uiState.value.isCancelling, message: String? = _uiState.value.message) {
        _uiState.update {
            it.copy(
                order = order,
                serverOffset = CustomerOrderFormatters.serverOffset(order, phoneClock()),
                isLoading = false,
                isRefreshing = false,
                isCancelling = isCancelling,
                error = null,
                message = message
            )
        }
    }
}
