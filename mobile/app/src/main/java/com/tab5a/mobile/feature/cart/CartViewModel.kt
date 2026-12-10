package com.tab5a.mobile.feature.cart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.CartItemDto
import com.tab5a.mobile.data.repository.CartRepository
import com.tab5a.mobile.data.repository.DifferentKitchenException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingCartReplacement(
    val menuItemId: Long,
    val quantity: Int,
    val currentKitchenName: String
)

data class CartUiState(
    val cart: CartDto = CartDto(),
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val batchLimitError: String? = null,
    val pendingReplacement: PendingCartReplacement? = null
)

/**
 * Customer Cart State Store & ViewModel (CART-01 / TAB-185).
 */
class CartViewModel(
    private val repository: CartRepository = CartRepository(ApiClient.cartApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(CartUiState())
    val uiState: StateFlow<CartUiState> = _uiState.asStateFlow()

    fun loadCart() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val cart = repository.getCart()
                _uiState.update {
                    it.copy(
                        cart = cart,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to load cart"
                    )
                }
            }
        }
    }

    fun addItem(menuItemId: Long, quantity: Int = 1) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isMutating = true, errorMessage = null, batchLimitError = null)
            }
            try {
                val updated = repository.addItem(
                    menuItemId = menuItemId,
                    quantity = quantity,
                    replaceExistingCart = false
                )
                _uiState.update {
                    it.copy(
                        cart = updated,
                        isMutating = false,
                        pendingReplacement = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: DifferentKitchenException) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        pendingReplacement = PendingCartReplacement(
                            menuItemId = menuItemId,
                            quantity = quantity,
                            currentKitchenName = e.currentKitchenName
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        batchLimitError = e.message ?: "Could not add item to cart"
                    )
                }
            }
        }
    }

    fun confirmReplaceKitchenCart() {
        val pending = _uiState.value.pendingReplacement ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, batchLimitError = null) }
            try {
                val updated = repository.addItem(
                    menuItemId = pending.menuItemId,
                    quantity = pending.quantity,
                    replaceExistingCart = true
                )
                _uiState.update {
                    it.copy(
                        cart = updated,
                        isMutating = false,
                        pendingReplacement = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        pendingReplacement = null,
                        batchLimitError = e.message ?: "Could not start new cart"
                    )
                }
            }
        }
    }

    fun dismissReplaceKitchenModal() {
        _uiState.update { it.copy(pendingReplacement = null) }
    }

    fun incrementItem(item: CartItemDto) {
        val max = item.maxQuantityPerOrder
        if (max != null && item.quantity >= max) {
            _uiState.update {
                it.copy(batchLimitError = "Only $max portions per order allowed for ${item.name}")
            }
            return
        }
        updateQuantity(item.id, item.quantity + 1)
    }

    fun decrementItem(item: CartItemDto) {
        if (item.quantity <= 1) {
            removeItem(item.id)
        } else {
            updateQuantity(item.id, item.quantity - 1)
        }
    }

    private fun updateQuantity(itemId: Long, newQuantity: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, batchLimitError = null) }
            try {
                val updated = repository.updateItemQuantity(itemId, newQuantity)
                _uiState.update { it.copy(cart = updated, isMutating = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        batchLimitError = e.message ?: "Could not update quantity"
                    )
                }
            }
        }
    }

    fun removeItem(itemId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, batchLimitError = null) }
            try {
                val updated = repository.removeItem(itemId)
                _uiState.update { it.copy(cart = updated, isMutating = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        batchLimitError = e.message ?: "Could not remove item"
                    )
                }
            }
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, batchLimitError = null) }
            try {
                repository.clearCart()
                _uiState.update { it.copy(cart = CartDto(), isMutating = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        errorMessage = e.message ?: "Failed to clear cart"
                    )
                }
            }
        }
    }

    fun clearBatchLimitError() {
        _uiState.update { it.copy(batchLimitError = null) }
    }

    fun reset() {
        _uiState.value = CartUiState()
    }
}
