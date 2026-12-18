package com.tab5a.mobile.feature.checkout

import com.tab5a.mobile.core.network.OrderStatuses
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.PaymentMethodDto
import com.tab5a.mobile.core.network.PaymentMethodsResponseDto
import com.tab5a.mobile.core.network.SavedPaymentMethodDto
import com.tab5a.mobile.core.network.SelectPaymentMethodRequestDto
import com.tab5a.mobile.core.network.SelectPaymentMethodResponseDto
import com.tab5a.mobile.data.repository.CheckoutRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for Payment Method Selection screen (CART-03 / TAB-187).
 */
data class PaymentMethodUiState(
    val methods: List<PaymentMethodDto> = emptyList(),
    val savedMethods: List<SavedPaymentMethodDto> = emptyList(),
    val selectedMethodId: String = "",
    val isLoading: Boolean = false,
    val isSelecting: Boolean = false,
    val errorMessage: String? = null,
    // TAB-307: the dialog's title and its extra button for a refused checkout
    val errorTitle: String? = null,
    val errorAction: CheckoutErrorAction = CheckoutErrorAction.NONE,
    val redirectUrl: String? = null,
    val orderId: Long = 0L
)

/**
 * Payment Method Selection ViewModel (CART-03 / TAB-187).
 * Handles loading payment methods, selection, and digital payment redirects.
 */
class PaymentMethodViewModel(
    private val repository: CheckoutRepository = CheckoutRepository(ApiClient.checkoutApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(PaymentMethodUiState())
    val uiState: StateFlow<PaymentMethodUiState> = _uiState.asStateFlow()

    // Callbacks for navigation
    private var onPaymentSelected: ((SelectPaymentMethodResponseDto) -> Unit)? = null
    private var onError: ((String) -> Unit)? = null

    fun setOnPaymentSelected(callback: (SelectPaymentMethodResponseDto) -> Unit) {
        onPaymentSelected = callback
    }

    fun setOnError(callback: (String) -> Unit) {
        onError = callback
    }

    fun loadPaymentMethods() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = repository.getPaymentMethods()
                val defaultId = response.defaultMethodId
                _uiState.update {
                    it.copy(
                        methods = response.methods,
                        savedMethods = response.savedMethods,
                        selectedMethodId = if (defaultId.isNotBlank()) defaultId else response.methods.firstOrNull()?.id ?: "",
                        isLoading = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load payment methods"
                    )
                }
            }
        }
    }

    fun onMethodSelected(methodId: String) {
        val currentState = _uiState.value
        if (currentState.selectedMethodId == methodId) return

        _uiState.update { it.copy(selectedMethodId = methodId, errorMessage = null) }
    }

    fun confirmPaymentSelection() {
        val currentState = _uiState.value
        if (currentState.selectedMethodId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please select a payment method") }
            return
        }

        val request = SelectPaymentMethodRequestDto(paymentMethodId = currentState.selectedMethodId)

        viewModelScope.launch {
            _uiState.update { it.copy(isSelecting = true, errorMessage = null, errorTitle = null, errorAction = CheckoutErrorAction.NONE) }
            try {
                val response = repository.selectPaymentMethod(request)
                _uiState.update {
                    it.copy(
                        isSelecting = false,
                        redirectUrl = response.redirectUrl,
                        orderId = response.orderId
                    )
                }
                onPaymentSelected?.invoke(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val problem = CheckoutProblems.from(e, "Failed to select payment method")
                _uiState.update {
                    it.copy(
                        isSelecting = false,
                        errorMessage = problem.message,
                        errorTitle = problem.title,
                        errorAction = problem.action
                    )
                }
                onError?.invoke(problem.message)
            }
        }
    }

    fun processSimulatedPayment(
        orderId: Long,
        outcome: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSelecting = true, errorMessage = null) }
            try {
                val response = repository.processSimulatedPayment(orderId, outcome)
                val succeeded = OrderStatuses.isPlaced(response.status)
                _uiState.update {
                    it.copy(
                        isSelecting = false,
                        redirectUrl = if (succeeded) null else it.redirectUrl,
                        errorMessage = if (succeeded) null else response.message
                    )
                }
                onResult(succeeded, response.message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val problem = CheckoutProblems.from(e, "Payment processing failed")
                _uiState.update {
                    it.copy(isSelecting = false, errorMessage = problem.message, errorTitle = problem.title, errorAction = problem.action)
                }
                onResult(false, problem.message)
            }
        }
    }

    fun checkOrderStatusOnce(
        orderId: Long,
        onResult: (status: String, message: String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSelecting = true, errorMessage = null) }
            try {
                val order = repository.getOrder(orderId)
                _uiState.update { it.copy(isSelecting = false) }
                onResult(order.status, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to check order status"
                _uiState.update { it.copy(isSelecting = false, errorMessage = msg) }
                onResult("ERROR", msg)
            }
        }
    }
}