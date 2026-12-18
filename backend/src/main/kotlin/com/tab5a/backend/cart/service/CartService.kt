package com.tab5a.backend.cart.service

import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.dto.CartItemOptionResponse
import com.tab5a.backend.cart.dto.CartItemResponse
import com.tab5a.backend.cart.dto.CartResponse
import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.model.optionsKeyOf
import com.tab5a.backend.cart.repository.CartItemRepository
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.KitchenAvailability
import com.tab5a.backend.discovery.service.MenuOffers
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.DailyBatchSnapshot
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.DailyBatchService
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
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
    private val userRepository: UserRepository,
    private val optionGroupRepository: MenuItemOptionGroupRepository,
    private val optionRepository: MenuItemOptionRepository,
    private val dailyBatchService: DailyBatchService,
    // ORD-01 (TAB-311): the cart says when its kitchen isn't taking orders
    private val kitchenRepository: KitchenRepository,
    // offer prices are checked against UTC "now"; tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    @Transactional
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

        if (menuItem.vendorId == userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You can't order from your own kitchen")
        }

        val dailyBatch = dailyBatchService.getCurrentStates(listOf(menuItem))[menuItem.id]
        validateMenuItemOrderable(menuItem, dailyBatch)
        val chosenOptions = resolveOptions(menuItem, request.optionIds)
        val optionsKey = optionsKeyOf(chosenOptions.map { it.id })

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

        // same dish + same options adds to that line; other options make a new line
        val existingItem = cart.items.firstOrNull { it.menuItemId == menuItem.id && it.optionsKey == optionsKey }
        val newQuantity = (existingItem?.quantity ?: 0) + request.quantity
        validateBatchCapacity(
            menuItem,
            dailyBatch,
            quantityOfDishInOtherLines(cart, menuItem.id, existingItem) + newQuantity
        )

        val now = Instant.now()
        val unitPrice = unitPriceOf(menuItem, chosenOptions, clock.instant())
        if (existingItem != null) {
            existingItem.quantity = newQuantity
            existingItem.unitPrice = unitPrice
            existingItem.updatedAt = now
        } else {
            cart.items.add(
                CartItem(
                    cart = cart,
                    menuItemId = menuItem.id,
                    optionIds = chosenOptions.map { it.id }.toMutableSet(),
                    optionsKey = optionsKey,
                    quantity = newQuantity,
                    unitPrice = unitPrice,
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

        val dailyBatch = dailyBatchService.getCurrentStates(listOf(menuItem))[menuItem.id]
        validateMenuItemOrderable(menuItem, dailyBatch)
        validateBatchCapacity(
            menuItem,
            dailyBatch,
            quantityOfDishInOtherLines(cart, menuItem.id, cartItem) + quantity
        )

        val now = Instant.now()
        val options = optionRepository.findAllById(cartItem.optionIds)
        cartItem.quantity = quantity
        cartItem.unitPrice = unitPriceOf(menuItem, options, clock.instant())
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

    private fun validateMenuItemOrderable(menuItem: MenuItem, dailyBatch: DailyBatchSnapshot?) {
        if (!menuItem.isAvailable || menuItem.isSoldOut || dailyBatch?.isDailyLimitReached == true) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "${menuItem.name} is currently sold out or unavailable"
            )
        }
    }

    /**
     * The options picked for [menuItem], checked against its option groups: every id must belong to
     * the dish, each group gets at least its minimum (one for a required group) and at most its maximum.
     */
    private fun resolveOptions(menuItem: MenuItem, optionIds: List<Long>): List<MenuItemOption> {
        if (optionIds.size != optionIds.toSet().size) {
            throw badRequest("Each option can only be picked once")
        }
        val groups = optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(menuItem.id))
        val optionsById = if (groups.isEmpty()) {
            emptyMap()
        } else {
            optionRepository.findAllByGroupIdInOrderBySortOrderAscIdAsc(groups.map { it.id }).associateBy { it.id }
        }
        if (optionIds.any { it !in optionsById }) {
            throw badRequest("Some options aren't available for ${menuItem.name}")
        }
        val chosen = optionIds.map { optionsById.getValue(it) }
        groups.forEach { group -> checkGroupCount(group, chosen.count { it.groupId == group.id }) }
        return chosen
    }

    private fun checkGroupCount(group: MenuItemOptionGroup, picked: Int) {
        val min = if (group.isRequired) maxOf(group.minSelect, 1) else group.minSelect
        if (picked < min) {
            throw badRequest(if (min == 1) "Choose an option for ${group.name}" else "Choose at least $min for ${group.name}")
        }
        if (picked > group.maxSelect) {
            throw badRequest(
                if (group.maxSelect == 1) "Choose only one option for ${group.name}"
                else "Choose up to ${group.maxSelect} for ${group.name}"
            )
        }
    }

    private fun badRequest(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)

    /** The dish's portions on the cart's other lines (the per-order limit counts every line of the dish). */
    private fun quantityOfDishInOtherLines(cart: Cart, menuItemId: Long, line: CartItem?): Int =
        cart.items.filter { it.menuItemId == menuItemId && it !== line }.sumOf { it.quantity }

    /** One portion: the active offer price (or the normal price) plus the extras of the chosen options. */
    private fun unitPriceOf(menuItem: MenuItem, options: Collection<MenuItemOption>, now: Instant): BigDecimal {
        val base = MenuOffers.activeOffer(menuItem, now)?.price ?: menuItem.price
        return options.fold(base) { total, option -> total.add(option.extraPrice) }
    }

    private fun validateBatchCapacity(
        menuItem: MenuItem,
        dailyBatch: DailyBatchSnapshot?,
        requestedQuantity: Int
    ) {
        val maxPerOrder = menuItem.maxQuantityPerOrder
        if (maxPerOrder != null && requestedQuantity > maxPerOrder) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only $maxPerOrder portions per order allowed for ${menuItem.name}"
            )
        }
        val dailyRemaining = dailyBatch?.remainingDailyPortions
        if (dailyRemaining != null && requestedQuantity > dailyRemaining) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only $dailyRemaining portions left today for ${menuItem.name}"
            )
        }
    }

    private fun toResponse(cart: Cart): CartResponse {
        val menuItemsById = menuItemRepository.findAllById(cart.items.map { it.menuItemId })
            .associateBy { it.id }
        val now = clock.instant()
        val dailyBatches = dailyBatchService.getCurrentStates(menuItemsById.values, now)
        // options and their groups for every line, in menu order; deleted options simply drop off
        val pickedIds = cart.items.flatMap { it.optionIds }.toSet()
        val options = if (pickedIds.isEmpty()) emptyList() else optionRepository.findAllById(pickedIds)
        val groupsById = if (options.isEmpty()) emptyMap() else optionGroupRepository
            .findAllById(options.map { it.groupId }.toSet()).associateBy { it.id }
        val optionsById = options.sortedWith(
            compareBy<MenuItemOption>({ groupsById[it.groupId]?.sortOrder ?: 0 }, { it.groupId }, { it.sortOrder }, { it.id })
        ).associateBy { it.id }
        val itemResponses = cart.items.map { item ->
            val menuItem = menuItemsById[item.menuItemId]
            val dailyBatch = dailyBatches[item.menuItemId]
            val lineOptions = optionsById.values.filter { it.id in item.optionIds }
            // re-priced on every read, so an offer that has ended goes back to the normal price
            val unitPrice = menuItem?.let { unitPriceOf(it, lineOptions, now) } ?: item.unitPrice
            val lineTotal = unitPrice.multiply(BigDecimal(item.quantity))
            val isDeleted = menuItem?.deletedAt != null
            val isSoldOut = menuItem?.isSoldOut == true || isDeleted || dailyBatch?.isDailyLimitReached == true
            val isAvailable = menuItem?.isAvailable == true && !isDeleted && !isSoldOut
            CartItemResponse(
                id = item.id,
                menuItemId = item.menuItemId,
                name = menuItem?.name ?: "Menu Item #${item.menuItemId}",
                description = menuItem?.description ?: "",
                unitPrice = unitPrice,
                quantity = item.quantity,
                lineTotal = if (isAvailable) lineTotal else BigDecimal.ZERO,
                maxQuantityPerOrder = menuItem?.maxQuantityPerOrder,
                dailyBatchLimit = dailyBatch?.dailyBatchLimit ?: menuItem?.dailyBatchLimit,
                remainingDailyPortions = dailyBatch?.remainingDailyPortions,
                isSoldOut = isSoldOut,
                isAvailable = isAvailable,
                imageKey = menuItem?.imageKey,
                options = lineOptions.map { option ->
                    CartItemOptionResponse(
                        id = option.id,
                        name = option.name,
                        groupName = groupsById[option.groupId]?.name.orEmpty(),
                        extraPrice = option.extraPrice
                    )
                }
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
            subtotal = subtotal,
            availability = kitchenRepository.findByOwnerUserId(cart.vendorId)?.let {
                KitchenAvailabilityResponse.from(KitchenAvailability.evaluate(it, clock.instant()))
            }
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
        return (userName?.takeIf { it.isNotBlank() } ?: "Home Kitchen") to ""
    }

    companion object {
        const val DEFAULT_ETA_MIN = 35
        const val DEFAULT_ETA_MAX = 45
    }
}
