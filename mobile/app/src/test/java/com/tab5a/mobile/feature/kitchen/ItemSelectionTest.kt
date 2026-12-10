package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.MenuOptionDto
import com.tab5a.mobile.core.network.MenuOptionGroupDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemSelectionTest {

    // Size: required, choose 1 (Regular +0, Large +40). Extras: optional, up to 2 (+20, +10, +15).
    private val size = MenuOptionGroupDto(
        id = 1, name = "Size", isRequired = true, minSelect = 1, maxSelect = 1,
        options = listOf(MenuOptionDto(11, "Regular", 0.0), MenuOptionDto(12, "Large", 40.0))
    )
    private val extras = MenuOptionGroupDto(
        id = 2, name = "Extras", isRequired = false, minSelect = 0, maxSelect = 2,
        options = listOf(MenuOptionDto(21, "Rice", 20.0), MenuOptionDto(22, "Toum", 10.0), MenuOptionDto(23, "Bread", 15.0))
    )

    private fun item(
        price: Double = 145.0,
        offerPrice: Double? = null,
        maxQuantity: Int? = 5,
        groups: List<MenuOptionGroupDto> = listOf(size, extras)
    ) = CustomerMenuItemDto(
        id = 7,
        name = "Molokhia",
        price = price,
        offerPrice = offerPrice,
        maxQuantityPerOrder = maxQuantity,
        hasOptions = groups.isNotEmpty(),
        optionGroups = groups
    )

    @Test
    fun `required group blocks add to cart until chosen`() {
        val selection = ItemSelection(item())

        assertFalse(selection.isValid)
        assertEquals(listOf("Size"), selection.missingGroups.map { it.name })
        assertNull(selection.toCartSelection())

        val chosen = selection.toggle(1, 12)
        assertTrue(chosen.isValid)
    }

    @Test
    fun `single choice replaces and a required choice can't be cleared`() {
        val selection = ItemSelection(item()).toggle(1, 11).toggle(1, 12)
        assertFalse(selection.isChosen(1, 11))
        assertTrue(selection.isChosen(1, 12))

        // tapping the chosen radio again keeps it chosen
        assertTrue(selection.toggle(1, 12).isChosen(1, 12))
    }

    @Test
    fun `multi choice toggles and stops at maxSelect`() {
        var selection = ItemSelection(item()).toggle(2, 21).toggle(2, 22)
        assertTrue(selection.isGroupFull(extras))

        selection = selection.toggle(2, 23)
        assertFalse(selection.isChosen(2, 23))

        selection = selection.toggle(2, 21)
        assertFalse(selection.isChosen(2, 21))
        assertFalse(selection.isGroupFull(extras))
    }

    @Test
    fun `unknown group or option is ignored`() {
        val selection = ItemSelection(item())
        assertEquals(selection, selection.toggle(99, 11))
        assertEquals(selection, selection.toggle(1, 99))
    }

    @Test
    fun `price adds extras and multiplies by quantity`() {
        val selection = ItemSelection(item())
            .toggle(1, 12) // +40
            .toggle(2, 21) // +20
            .toggle(2, 22) // +10
            .increment()

        assertEquals(215.0, selection.unitPrice, 0.0)
        assertEquals(430.0, selection.total, 0.0)
    }

    @Test
    fun `offer price replaces the price only when lower`() {
        assertEquals(120.0, ItemSelection(item(offerPrice = 120.0)).basePrice, 0.0)
        assertEquals(145.0, ItemSelection(item(offerPrice = 150.0)).basePrice, 0.0)
        assertEquals(145.0, ItemSelection(item(offerPrice = null)).basePrice, 0.0)
    }

    @Test
    fun `quantity stays between 1 and the maximum`() {
        val selection = ItemSelection(item(maxQuantity = 3))
        assertEquals(1, selection.decrement().quantity)
        assertEquals(3, selection.withQuantity(9).quantity)
        assertEquals(ItemSelection.DEFAULT_MAX_QUANTITY, ItemSelection(item(maxQuantity = null)).maxQuantity)
    }

    @Test
    fun `cart selection lists option ids in menu order`() {
        val cart = ItemSelection(item())
            .toggle(2, 22)
            .toggle(2, 21)
            .toggle(1, 11)
            .withQuantity(2)
            .toCartSelection()!!

        assertEquals(7L, cart.menuItemId)
        assertEquals(listOf(11L, 21L, 22L), cart.optionIds)
        assertEquals(2, cart.quantity)
        assertEquals(175.0, cart.unitPrice, 0.0)
        assertEquals(350.0, cart.total, 0.0)
    }

    @Test
    fun `a dish without options is valid straight away`() {
        val cart = ItemSelection(item(groups = emptyList())).toCartSelection()!!
        assertEquals(emptyList<Long>(), cart.optionIds)
        assertEquals(145.0, cart.total, 0.0)
    }

    @Test
    fun `choices and quantity survive being saved and restored, as on rotation`() {
        val selection = ItemSelection(item())
            .toggle(1, 12)
            .toggle(2, 22)
            .toggle(2, 21)
            .withQuantity(3)

        val restored = ItemSelection.fromSaved(item(), selection.toSaved())

        assertEquals(selection, restored)
        assertEquals(selection.total, restored.total, 0.0)
    }

    @Test
    fun `restoring drops options the dish no longer has and re-checks the limits`() {
        // saved: quantity 9, Size=Large, an unknown option, three extras (max is 2)
        val saved = longArrayOf(9, 1, 12, 1, 99, 2, 21, 2, 22, 2, 23)

        val restored = ItemSelection.fromSaved(item(maxQuantity = 5), saved)

        assertTrue(restored.isChosen(1, 12))
        assertEquals(listOf(21L, 22L), restored.chosen[2])
        assertEquals(5, restored.quantity)
    }

    @Test
    fun `restoring nothing gives a fresh selection`() {
        assertEquals(ItemSelection(item()), ItemSelection.fromSaved(item(), longArrayOf()))
    }
}
