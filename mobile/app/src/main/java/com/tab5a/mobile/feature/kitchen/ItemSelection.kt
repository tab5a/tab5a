package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.MenuOptionGroupDto
import kotlin.math.roundToLong

/** What "Add to cart" hands over (KIT-03); the cart work stores it. Prices are in EGP. */
data class CartSelection(
    val menuItemId: Long,
    val optionIds: List<Long>,
    val quantity: Int,
    val unitPrice: Double,
    val total: Double
)

/**
 * A customer's choices for one dish on the item page or sheet (KIT-03.4). Immutable: every change
 * returns a new selection. Pure Kotlin so it can be unit tested.
 */
data class ItemSelection(
    val item: CustomerMenuItemDto,
    /** Chosen option ids per group id, in the order they were picked. */
    val chosen: Map<Long, List<Long>> = emptyMap(),
    val quantity: Int = 1
) {
    val isSoldOut: Boolean = item.isSoldOut || (item.remainingDailyPortions != null && item.remainingDailyPortions <= 0)
    val maxQuantity: Int = run {
        val perOrderMax = (item.maxQuantityPerOrder ?: DEFAULT_MAX_QUANTITY).coerceAtLeast(1)
        val remaining = item.remainingDailyPortions
        if (remaining != null && remaining > 0) minOf(perOrderMax, remaining) else perOrderMax
    }

    /** Taps an option: replaces the choice in a single-choice group, toggles in a multi-choice one. */
    fun toggle(groupId: Long, optionId: Long): ItemSelection {
        val group = item.optionGroups.firstOrNull { it.id == groupId } ?: return this
        if (group.options.none { it.id == optionId }) return this
        val current = chosen[groupId].orEmpty()
        val updated = when {
            optionId in current -> if (group.maxSelect == 1 && group.isRequired) current else current - optionId
            group.maxSelect == 1 -> listOf(optionId)
            current.size >= group.maxSelect -> return this
            else -> current + optionId
        }
        return copy(chosen = chosen + (groupId to updated))
    }

    fun isChosen(groupId: Long, optionId: Long): Boolean = optionId in chosen[groupId].orEmpty()

    /** True when a multi-choice group is full, so its unpicked options can be shown as disabled. */
    fun isGroupFull(group: MenuOptionGroupDto): Boolean =
        group.maxSelect > 1 && chosen[group.id].orEmpty().size >= group.maxSelect

    fun increment(): ItemSelection = withQuantity(quantity + 1)
    fun decrement(): ItemSelection = withQuantity(quantity - 1)
    fun withQuantity(value: Int): ItemSelection = copy(quantity = value.coerceIn(1, maxQuantity))

    /** Groups that still need choices (fewer than minSelect picked). */
    val missingGroups: List<MenuOptionGroupDto>
        get() = item.optionGroups.filter { chosen[it.id].orEmpty().size < it.minSelect }

    val isValid: Boolean get() = missingGroups.isEmpty()

    /** Offer price when it is lower than the price (the server only sends active offers). */
    val basePrice: Double
        get() = item.offerPrice?.takeIf { it < item.price } ?: item.price

    val extrasPrice: Double
        get() = item.optionGroups.sumOf { group ->
            val picked = chosen[group.id].orEmpty()
            group.options.filter { it.id in picked }.sumOf { it.extraPrice }
        }

    val unitPrice: Double get() = roundMoney(basePrice + extrasPrice)
    val total: Double get() = roundMoney(unitPrice * quantity)

    /** The Add to cart payload, or null while required groups are missing. */
    fun toCartSelection(): CartSelection? {
        if (!isValid) return null
        // option ids in menu order: group by group, option by option
        val optionIds = item.optionGroups.flatMap { group ->
            val picked = chosen[group.id].orEmpty()
            group.options.map { it.id }.filter { it in picked }
        }
        return CartSelection(
            menuItemId = item.id,
            optionIds = optionIds,
            quantity = quantity,
            unitPrice = unitPrice,
            total = total
        )
    }

    /**
     * The choices as plain numbers, so they survive a screen rotation: quantity, then
     * group id / option id pairs in the order they were picked.
     */
    fun toSaved(): LongArray {
        val pairs = chosen.flatMap { (groupId, optionIds) -> optionIds.flatMap { listOf(groupId, it) } }
        return (listOf(quantity.toLong()) + pairs).toLongArray()
    }

    companion object {
        const val DEFAULT_MAX_QUANTITY = 10

        /**
         * Rebuilds a selection from [toSaved] by replaying the picks, so the usual rules still apply
         * and ids the dish no longer has are dropped.
         */
        fun fromSaved(item: CustomerMenuItemDto, saved: LongArray): ItemSelection {
            var selection = ItemSelection(item)
            if (saved.isEmpty()) return selection
            for (i in 1 until saved.size - 1 step 2) {
                selection = selection.toggle(saved[i], saved[i + 1])
            }
            return selection.withQuantity(saved[0].toInt())
        }

        private fun roundMoney(value: Double): Double = (value * 100).roundToLong() / 100.0
    }
}
