package com.tab5a.mobile.feature.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CreateMenuItemRequestDto
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.UpdateMenuItemRequestDto
import com.tab5a.mobile.core.network.VendorOptionGroupDto
import com.tab5a.mobile.data.repository.VendorMenuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.time.Instant
import java.time.format.DateTimeParseException

data class VendorMenuUiState(
    val items: List<MenuItemDto> = emptyList(),
    val categories: List<String> = DEFAULT_CATEGORIES,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val formErrorMessage: String? = null,
    val hasEditConflict: Boolean = false,
    val isVendorApproved: Boolean = true,
    val vendorApprovalMessage: String? = null,
    val selectedCategory: String = ALL_CATEGORIES,
    val optionGroups: List<VendorOptionGroupDto> = emptyList(),
    val isLoadingOptions: Boolean = false,
    val actionMessage: String? = null
) {
    companion object {
        const val ALL_CATEGORIES = "All Dishes"
        val DEFAULT_CATEGORIES = listOf("Single Portions", "Trays & Feasts", "Desserts")
    }
}

class DishImage(val bytes: ByteArray, val mimeType: String)

// viewmodel for vendor menu table and server reload (menu-10)
class VendorMenuViewModel(
    private val repository: VendorMenuRepository = VendorMenuRepository(ApiClient.vendorMenuApi),
    private val clock: () -> Instant = Instant::now
) : ViewModel() {

    private val _uiState = MutableStateFlow(VendorMenuUiState())
    val uiState: StateFlow<VendorMenuUiState> = _uiState.asStateFlow()

    init {
        loadMenu(isRefresh = false)
    }

    fun loadMenu(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = if (!isRefresh) true else it.isLoading,
                    isRefreshing = if (isRefresh) true else it.isRefreshing,
                    errorMessage = null
                )
            }
            try {
                val items = repository.getMenuItems()
                val categories = runCatching { repository.getCategories() }
                    .getOrDefault(_uiState.value.categories)
                _uiState.update {
                    it.copy(
                        items = items,
                        categories = categories,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null,
                        isVendorApproved = true,
                        vendorApprovalMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val approvalMsg = extractApprovalErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isVendorApproved = approvalMsg == null,
                        vendorApprovalMessage = approvalMsg,
                        errorMessage = approvalMsg ?: formatMenuError(e, "Failed to load menu items")
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    // menu-11: validate optional dish offer price (< regular price, > 0) and future UTC end time
    private fun parseAndValidateOffer(
        price: Double,
        offerPriceText: String,
        offerEndsAtText: String
    ): Pair<Double?, String?>? {
        val trimmedOfferPrice = offerPriceText.trim()
        val trimmedEndsAt = offerEndsAtText.trim()

        if (trimmedOfferPrice.isEmpty()) {
            if (trimmedEndsAt.isNotEmpty()) {
                _uiState.update { it.copy(formErrorMessage = "Offer end time requires an offer price") }
                return null
            }
            return null to null
        }

        val offerPrice = trimmedOfferPrice.toDoubleOrNull()
        if (offerPrice == null || offerPrice <= 0.0) {
            _uiState.update { it.copy(formErrorMessage = "Offer price must be greater than 0") }
            return null
        }
        if (offerPrice >= price) {
            _uiState.update { it.copy(formErrorMessage = "Offer price must be lower than regular price") }
            return null
        }

        if (trimmedEndsAt.isEmpty()) {
            return offerPrice to null
        }

        val parsedEndsAt = try {
            Instant.parse(trimmedEndsAt)
        } catch (_: DateTimeParseException) {
            _uiState.update { it.copy(formErrorMessage = "Invalid offer end time") }
            return null
        }
        if (!parsedEndsAt.isAfter(clock())) {
            _uiState.update { it.copy(formErrorMessage = "Offer end time must be in the future") }
            return null
        }
        return offerPrice to parsedEndsAt.toString()
    }

    fun clearFormError() {
        createdItemId = null
        _uiState.update { it.copy(formErrorMessage = null, hasEditConflict = false) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun reset() {
        createdItemId = null
        _uiState.value = VendorMenuUiState()
    }

    private fun parseAndValidateCostPrice(costText: String): Pair<Boolean, Double?> {
        val trimmed = costText.trim()
        if (trimmed.isEmpty()) return true to null
        val parsed = trimmed.toDoubleOrNull()
        if (parsed == null || parsed < 0.0) {
            _uiState.update { it.copy(formErrorMessage = "Ingredient cost must be 0 or greater") }
            return false to null
        }
        return true to parsed
    }

    // menu-12: load or clear option groups when opening Add/Edit dish screen
    fun loadMenuItemOptions(itemId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingOptions = true, optionGroups = emptyList()) }
            try {
                val groups = repository.getMenuItemOptions(itemId)
                _uiState.update { it.copy(optionGroups = groups, isLoadingOptions = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingOptions = false,
                        formErrorMessage = formatMenuError(e, "Failed to load dish options")
                    )
                }
            }
        }
    }

    fun clearOptionGroups() {
        _uiState.update { it.copy(optionGroups = emptyList(), isLoadingOptions = false) }
    }

    // menu-01: validate form fields, create item on backend, and reload menu list
    // remembers a saved dish whose photo upload failed
    private var createdItemId: Long? = null

    // tab-364: validate optional positive integer daily batch limit (blank = unlimited)
    private fun parseAndValidateDailyBatchLimit(limitText: String): Pair<Boolean, Int?> {
        val trimmed = limitText.trim()
        if (trimmed.isEmpty()) return true to null
        val parsed = trimmed.toIntOrNull()
        if (parsed == null || parsed <= 0) {
            _uiState.update { it.copy(formErrorMessage = "Daily preparation limit must be a positive whole number") }
            return false to null
        }
        return true to parsed
    }

    fun createMenuItem(
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        allergens: List<String> = emptyList(),
        image: DishImage? = null,
        offerPriceText: String = "",
        offerEndsAtText: String = "",
        dailyBatchLimitText: String = "",
        optionGroups: List<VendorOptionGroupDto> = emptyList(),
        costPriceText: String = "",
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(formErrorMessage = "Dish name is required") }
            return
        }

        val price = priceText.trim().toDoubleOrNull()
        if (price == null || price <= 0.0) {
            _uiState.update { it.copy(formErrorMessage = "Enter a valid price greater than 0") }
            return
        }

        val offer = parseAndValidateOffer(price, offerPriceText, offerEndsAtText) ?: return
        val (limitValid, dailyBatchLimit) = parseAndValidateDailyBatchLimit(dailyBatchLimitText)
        if (!limitValid) return
        val (costValid, costPrice) = parseAndValidateCostPrice(costPriceText)
        if (!costValid) return
        val optionError = validateOptionGroups(optionGroups)
        if (optionError != null) {
            _uiState.update { it.copy(formErrorMessage = optionError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, formErrorMessage = null) }
            var dishSaved = false
            try {
                val cleanDescription = description.trim()
                val cleanCategory = category.trim().ifEmpty { "Single Portions" }
                val existingId = createdItemId

                // 1. save the dish (update it if this is a retry)
                val savedId = if (existingId == null) {
                    repository.createMenuItem(
                        CreateMenuItemRequestDto(
                            name = trimmedName,
                            description = cleanDescription,
                            price = price,
                            offerPrice = offer.first,
                            offerEndsAt = offer.second,
                            category = cleanCategory,
                            dailyBatchLimit = dailyBatchLimit,
                            isAvailable = isAvailable,
                            allergens = allergens,
                            costPrice = costPrice
                        )
                    ).id
                } else {
                    repository.updateMenuItem(
                        existingId,
                        UpdateMenuItemRequestDto(
                            name = trimmedName,
                            description = cleanDescription,
                            price = price,
                            offerPrice = offer.first,
                            offerEndsAt = offer.second,
                            category = cleanCategory,
                            dailyBatchLimit = dailyBatchLimit,
                            isAvailable = isAvailable,
                            allergens = allergens,
                            costPrice = costPrice
                        )
                    ).id
                }
                createdItemId = savedId
                dishSaved = true

                // 2. upload photo only if the user selected one
                if (image != null) {
                    repository.uploadMenuItemImage(savedId, image.bytes, image.mimeType)
                }

                // 3. save option groups when provided
                if (optionGroups.isNotEmpty()) {
                    repository.replaceMenuItemOptions(savedId, optionGroups)
                }

                val updatedItems = repository.getMenuItems()
                createdItemId = null
                _uiState.update {
                    it.copy(
                        items = updatedItems,
                        isSubmitting = false,
                        formErrorMessage = null
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val approvalMsg = extractApprovalErrorMessage(e)
                val errorMessage = if (dishSaved) {
                    val reason = formatMenuError(e, "")
                    if (reason.isNotBlank()) {
                        "Dish saved, but photo failed: $reason"
                    } else {
                        "Dish saved, but photo failed"
                    }
                } else {
                    formatMenuError(e, "Failed to save dish")
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isVendorApproved = if (approvalMsg != null) false else it.isVendorApproved,
                        vendorApprovalMessage = approvalMsg ?: it.vendorApprovalMessage,
                        formErrorMessage = approvalMsg ?: errorMessage
                    )
                }
            }
        }
    }

    // menu-02 & menu-09: validate form fields, update item with version, and reload menu list
    fun updateMenuItem(
        itemId: Long,
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        allergens: List<String> = emptyList(),
        version: Long? = null,
        image: DishImage? = null,
        offerPriceText: String = "",
        offerEndsAtText: String = "",
        dailyBatchLimitText: String = "",
        optionGroups: List<VendorOptionGroupDto> = emptyList(),
        costPriceText: String = "",
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(formErrorMessage = "Dish name is required") }
            return
        }

        val price = priceText.trim().toDoubleOrNull()
        if (price == null || price <= 0.0) {
            _uiState.update { it.copy(formErrorMessage = "Enter a valid price greater than 0") }
            return
        }

        val offer = parseAndValidateOffer(price, offerPriceText, offerEndsAtText) ?: return
        val (limitValid, dailyBatchLimit) = parseAndValidateDailyBatchLimit(dailyBatchLimitText)
        if (!limitValid) return
        val (costValid, costPrice) = parseAndValidateCostPrice(costPriceText)
        if (!costValid) return
        val optionError = validateOptionGroups(optionGroups)
        if (optionError != null) {
            _uiState.update { it.copy(formErrorMessage = optionError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, formErrorMessage = null, hasEditConflict = false) }
            try {
                repository.updateMenuItem(
                    itemId,
                    UpdateMenuItemRequestDto(
                        name = trimmedName,
                        description = description.trim(),
                        price = price,
                        offerPrice = offer.first,
                        offerEndsAt = offer.second,
                        category = category.trim().ifEmpty { "Single Portions" },
                        dailyBatchLimit = dailyBatchLimit,
                        isAvailable = isAvailable,
                        allergens = allergens,
                        version = version,
                        costPrice = costPrice
                    )
                )

                if (image != null) {
                    repository.uploadMenuItemImage(itemId, image.bytes, image.mimeType)
                }

                if (optionGroups.isNotEmpty() || _uiState.value.optionGroups.isNotEmpty()) {
                    repository.replaceMenuItemOptions(itemId, optionGroups)
                }

                val updatedItems = repository.getMenuItems()
                _uiState.update {
                    it.copy(
                        items = updatedItems,
                        isSubmitting = false,
                        formErrorMessage = null,
                        hasEditConflict = false
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val isConflict = e is HttpException && e.code() == 409
                val approvalMsg = extractApprovalErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        hasEditConflict = isConflict,
                        isVendorApproved = if (approvalMsg != null) false else it.isVendorApproved,
                        vendorApprovalMessage = approvalMsg ?: it.vendorApprovalMessage,
                        formErrorMessage = when {
                            isConflict -> "Item changed elsewhere, please reload"
                            approvalMsg != null -> approvalMsg
                            else -> formatMenuError(e, "Failed to update dish")
                        }
                    )
                }
            }
        }
    }

    // menu-03: soft-delete item on backend and reload menu list
    fun deleteMenuItem(
        itemId: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                repository.deleteMenuItem(itemId)
                val updatedItems = repository.getMenuItems()
                _uiState.update {
                    it.copy(
                        items = updatedItems,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = formatMenuError(e, "Failed to delete dish")
                    )
                }
            }
        }
    }

    // menu-04: optimistic availability toggle with rollback on failure, then server refresh
    fun toggleAvailability(itemId: Long, isAvailable: Boolean) {
        viewModelScope.launch {
            val previousItems = _uiState.value.items
            val optimisticItems = previousItems.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        isAvailable = isAvailable,
                        isManuallySoldOut = !isAvailable,
                        isSoldOut = !isAvailable
                    )
                } else {
                    item
                }
            }
            _uiState.update { it.copy(items = optimisticItems, errorMessage = null) }
            try {
                repository.updateAvailability(itemId, isAvailable)
                val updatedItems = repository.getMenuItems()
                _uiState.update {
                    it.copy(
                        items = updatedItems,
                        isRefreshing = false,
                        errorMessage = null,
                        actionMessage = if (isAvailable) "Marked in stock" else "Marked unavailable"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = formatMenuError(e, "Failed to update availability")
                _uiState.update {
                    it.copy(
                        items = previousItems,
                        isRefreshing = false,
                        errorMessage = msg,
                        actionMessage = msg
                    )
                }
            }
        }
    }

    fun updateQuickPrice(
        itemId: Long,
        priceText: String,
        version: Long?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val price = priceText.trim().toDoubleOrNull()
        if (price == null || price <= 0.0) {
            onError("Enter a valid price greater than 0")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val updated = repository.updatePrice(itemId, price, version)
                _uiState.update { state ->
                    state.copy(
                        items = state.items.map { if (it.id == itemId) updated else it },
                        isSubmitting = false,
                        actionMessage = "Price updated"
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = extractServerMessage(e) ?: formatMenuError(e, "Failed to update price")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun updateQuickOffer(
        itemId: Long,
        regularPrice: Double,
        offerPriceText: String,
        offerEndsAtText: String,
        version: Long?,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val trimmedPrice = offerPriceText.trim()
        val trimmedEnds = offerEndsAtText.trim()
        val parsedOfferPrice: Double?
        val parsedEndsAt: String?
        if (trimmedPrice.isEmpty()) {
            if (trimmedEnds.isNotEmpty()) {
                onError("Offer end time requires an offer price")
                return
            }
            parsedOfferPrice = null
            parsedEndsAt = null
        } else {
            val value = trimmedPrice.toDoubleOrNull()
            if (value == null || value <= 0.0) {
                onError("Offer price must be greater than 0")
                return
            }
            if (value >= regularPrice) {
                onError("Offer price must be lower than regular price")
                return
            }
            parsedOfferPrice = value
            if (trimmedEnds.isNotEmpty()) {
                val instant = runCatching { Instant.parse(trimmedEnds) }.getOrNull()
                if (instant == null || !instant.isAfter(clock())) {
                    onError("Offer end time must be in the future")
                    return
                }
                parsedEndsAt = instant.toString()
            } else {
                parsedEndsAt = null
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val updated = repository.updateOffer(itemId, parsedOfferPrice, parsedEndsAt, version)
                _uiState.update { state ->
                    state.copy(
                        items = state.items.map { if (it.id == itemId) updated else it },
                        isSubmitting = false,
                        actionMessage = if (parsedOfferPrice != null) "Flash offer published" else "Offer removed"
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = extractServerMessage(e) ?: formatMenuError(e, "Failed to update offer")
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    private fun extractServerMessage(e: Exception): String? {
        if (e !is HttpException) return null
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        return Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
    }

    // menu-05: create a custom category for the vendor, assign selected items, and refresh
    fun createCategory(
        name: String,
        itemIds: List<Long> = emptyList(),
        onSuccess: (String) -> Unit = {}
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(formErrorMessage = "Category name is required") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, formErrorMessage = null) }
            try {
                val created = repository.createCategory(trimmed, itemIds)
                val updatedCategories = runCatching { repository.getCategories() }
                    .getOrDefault((_uiState.value.categories + created.name).distinct())
                val updatedItems = if (itemIds.isNotEmpty()) {
                    runCatching { repository.getMenuItems() }.getOrDefault(_uiState.value.items)
                } else {
                    _uiState.value.items
                }
                _uiState.update {
                    it.copy(
                        items = updatedItems,
                        categories = updatedCategories,
                        isSubmitting = false,
                        formErrorMessage = null
                    )
                }
                onSuccess(created.name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formErrorMessage = formatMenuError(e, "Failed to add category")
                    )
                }
            }
        }
    }

    // map http 403 ownership and vendor-approval errors to clear vendor-facing messages (menu-07 / menu-08)
    private fun formatMenuError(e: Exception, fallback: String): String {
        if (e is HttpException && e.code() == 403) {
            return extractApprovalErrorMessage(e)
                ?: "You don't have permission to modify this menu item"
        }
        return e.message ?: fallback
    }

    // menu-12: validate option groups and options before saving
    private fun validateOptionGroups(groups: List<VendorOptionGroupDto>): String? {
        groups.forEach { group ->
            if (group.name.trim().isEmpty()) return "Option group name is required"
            if (group.options.isEmpty()) return "Each option group must have at least one option"
            if (group.minSelect < 0 || group.maxSelect < 1 || group.minSelect > group.maxSelect) {
                return "Min choices must be at least 0 and not exceed max choices"
            }
            if (group.isRequired && group.minSelect < 1) {
                return "Required option group must have min choices of at least 1"
            }
            if (group.maxSelect > group.options.size) {
                return "Max choices cannot exceed the number of options"
            }
            group.options.forEach { option ->
                if (option.name.trim().isEmpty()) return "Option name is required"
                if (option.extraPrice < 0.0) return "Option extra price cannot be negative"
            }
        }
        return null
    }

    private fun extractApprovalErrorMessage(e: Exception): String? {
        if (e !is HttpException || e.code() != 403) return null
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val parsed = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
            ?: return null
        val lower = parsed.lowercase()
        val isApprovalError = lower.contains("pending approval") ||
            lower.contains("rejected") ||
            lower.contains("withdrawn") ||
            lower.contains("approved vendors")
        return if (isApprovalError) parsed else null
    }
}
