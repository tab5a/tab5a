package com.tab5a.mobile.feature.cart.ui

import com.tab5a.mobile.core.network.CartItemDto
import com.tab5a.mobile.core.network.CartItemOptionDto
import org.junit.Assert.assertEquals
import org.junit.Test

class CartItemOptionsLabelTest {

    private fun line(options: List<CartItemOptionDto>?) = CartItemDto(
        id = 1L, menuItemId = 10L, name = "Molokhia", unitPrice = 140.0, quantity = 1, lineTotal = 140.0, options = options
    )

    @Test
    fun `lists the chosen options in order`() {
        val options = listOf(
            CartItemOptionDto(id = 3L, name = "Large", groupName = "Size", extraPrice = 25.0),
            CartItemOptionDto(id = 7L, name = "Rice", groupName = "Extras", extraPrice = 15.0)
        )

        assertEquals("Large, Rice", line(options).optionsLabel())
    }

    @Test
    fun `is empty without options, also when an older server leaves the field out`() {
        assertEquals("", line(emptyList()).optionsLabel())
        assertEquals("", line(null).optionsLabel())
    }
}
