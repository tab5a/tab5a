package com.tab5a.backend.cart.service

import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.dto.CartItemResponse
import com.tab5a.backend.cart.dto.CartResponse
import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.repository.CartItemRepository
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant

class DifferentKitchenCartException(
    val currentVendorId: Long,
    val currentKitchenName: String
) : RuntimeException(
    "Your cart already has items from $currentKitchenName. Clear it to add items from another kitchen?"
)

@Service
class CartService(
    private val cartRepository: CartRepository,
    private val cartItemRepository: CartItemRepository,
    private val menuItemRepository: MenuItemRepository,
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val userRepository: UserRepository
) {

    @Transactional(readOnly = true)
    fun getCart(userId: Long): CartResponse {
        val cart = cartRepository.findByUserId(userId) ?: return CartResponse.empty()
        if (cart.items.isEmpty()) return CartResponse.empty()
        return toResponse(cart)
    }

    @Transactional
    fun addItem(userId: Long, request: AddCartItemRequest): CartResponse {
        if (request.quantity < 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be at least 1")
        }

        val menuItem = menuItemRepository.findByIdAndDeletedAtIsNull(request.menuItemId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found")
            }

        validateMenuItemOrderable(menuItem)

        var cart = cartRepository.findByUserId(userId)
        if (cart != null && cart.items.isNotEmpty() && cart.vendorId != menuItem.vendorId) {
            if (!request.replaceExistingCart) {
                throw DifferentKitchenCartException(
                    currentVendorId = cart.vendorId,
                    currentKitchenName = resolveKitchenMeta(cart.vendorId).first
                )
            }
            cart.items.clear()
            cart.vendorId = menuItem.vendorId
            cart.updatedAt = Instant.now()
            cart = cartRepository.saveAndFlush(cart)
        } else if (cart == null) {
            cart = Cart(userId = userId, vendorId = menuItem.vendorId)
        } else if (cart.items.isEmpty()) {
            cart.vendorId = menuItem.vendorId
        }

        val existingItem = cart.items.firstOrNull { it.menuItemId == menuItem.id }
        val newQuantity = (existingItem?.quantity ?: 0) + request.quantity
        validateBatchCapacity(menuItem, newQuantity)

        val now = Instant.now()
        if (existingItem != null) {
            existingItem.quantity = newQuantity
            existingItem.unitPrice = menuItem.price
            existingItem.updatedAt = now
        } else {
            cart.items.add(
                CartItem(
                    cart = cart,
                    menuItemId = menuItem.id,
                    quantity = newQuantity,
                    unitPrice = menuItem.price,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        cart.updatedAt = now
        val saved = cartRepository.save(cart)
        return toResponse(saved)
    }

    @Transactional
    fun updateItemQuantity(userId: Long, itemId: Long, quantity: Int): CartResponse {
        val cartItem = cartItemRepository.findByIdAndCartUserId(itemId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found")

        val cart = cartItem.cart
        if (quantity <= 0) {
            cart.items.removeIf { it.id == cartItem.id }
            return persistOrDeleteEmptyCart(cart)
        }

        val menuItem = menuItemRepository.findByIdAndDeletedAtIsNull(cartItem.menuItemId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item is no longer available")
            }

        validateMenuItemOrderable(menuItem)
        validateBatchCapacity(menuItem, quantity)

        val now = Instant.now()
        cartItem.quantity = quantity
        cartItem.unitPrice = menuItem.price
        cartItem.updatedAt = now
        cart.updatedAt = now

        val saved = cartRepository.save(cart)
        return toResponse(saved)
    }

    @Transactional
    fun removeItem(userId: Long, itemId: Long): CartResponse {
        val cartItem = cartItemRepository.findByIdAndCartUserId(itemId, userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found")

        val cart = cartItem.cart
        cart.items.removeIf { it.id == cartItem.id }
        return persistOrDeleteEmptyCart(cart)
    }

    @Transactional
    fun clearCart(userId: Long) {
        cartRepository.deleteByUserId(userId)
    }

    private fun persistOrDeleteEmptyCart(cart: Cart): CartResponse {
        if (cart.items.isEmpty()) {
            cartRepository.delete(cart)
            return CartResponse.empty()
        }
        cart.updatedAt = Instant.now()
        return toResponse(cartRepository.save(cart))
    }

    private fun validateMenuItemOrderable(menuItem: MenuItem) {
        if (!menuItem.isAvailable || menuItem.isSoldOut) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "${menuItem.name} is currently sold out or unavailable"
            )
        }
    }

    private fun validateBatchCapacity(menuItem: MenuItem, requestedQuantity: Int) {
        val max = menuItem.maxQuantityPerOrder ?: return
        if (requestedQuantity > max) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only $max portions per order allowed for ${menuItem.name}"
            )
        }
    }

    private fun toResponse(cart: Cart): CartResponse {
        val menuItemsById = menuItemRepository.findAllById(cart.items.map { it.menuItemId })
            .associateBy { it.id }

        val itemResponses = cart.items.map { item ->
            val menuItem = menuItemsById[item.menuItemId]
            val unitPrice = menuItem?.price ?: item.unitPrice
            val lineTotal = unitPrice.multiply(BigDecimal(item.quantity))
            val isDeleted = menuItem?.deletedAt != null
            val isAvailable = menuItem?.isAvailable == true && !isDeleted
            val isSoldOut = menuItem?.isSoldOut == true || isDeleted
            CartItemResponse(
                id = item.id,
                menuItemId = item.menuItemId,
                name = menuItem?.name ?: "Menu Item #${item.menuItemId}",
                description = menuItem?.description ?: "",
                unitPrice = unitPrice,
                quantity = item.quantity,
                lineTotal = if (isAvailable) lineTotal else BigDecimal.ZERO,
                maxQuantityPerOrder = menuItem?.maxQuantityPerOrder,
                isSoldOut = isSoldOut,
                isAvailable = isAvailable,
                imageKey = menuItem?.imageKey
            )
        }

        // Filter out unavailable items from subtotal and item count
        val availableItems = itemResponses.filter { it.isAvailable }
        val (kitchenName, neighborhoodArea) = resolveKitchenMeta(cart.vendorId)
        val subtotal = availableItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.lineTotal) }
        val itemCount = availableItems.sumOf { it.quantity }

        return CartResponse(
            id = cart.id,
            vendorId = cart.vendorId,
            kitchenName = kitchenName,
            neighborhoodArea = neighborhoodArea,
            etaMinMinutes = DEFAULT_ETA_MIN,
            etaMaxMinutes = DEFAULT_ETA_MAX,
            items = itemResponses, // Return all items so UI can grey out unavailable ones
            itemCount = itemCount,
            subtotal = subtotal
        )
    }

    private fun resolveKitchenMeta(vendorId: Long): Pair<String, String> {
        // TODO(TAB-174): Read from kitchens table when available
        // val kitchen = kitchenRepository.findByOwnerUserId(vendorId)
        // if (kitchen != null) return kitchen.name to kitchen.neighborhoodArea

        // Fallback to vendor application
        val approvedApp = vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(vendorId)
            ?.takeIf { it.status == VendorApplicationStatus.APPROVED }
        if (approvedApp != null) {
            return approvedApp.kitchenName to approvedApp.neighborhoodArea
        }
        val userName = userRepository.findById(vendorId).map { it.name }.orElse(null)
        return (userName?.takeIf { it.isNotBlank() } ?: "Home Kitchen") to "Alexandria"
    }

    companion object {
        const val DEFAULT_ETA_MIN = 35
        const val DEFAULT_ETA_MAX = 45
    }
}
