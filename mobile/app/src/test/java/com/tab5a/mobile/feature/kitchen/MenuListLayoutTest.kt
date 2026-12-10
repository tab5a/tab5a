package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.MenuSectionDto
import org.junit.Assert.assertEquals
import org.junit.Test

class MenuListLayoutTest {

    private fun section(key: String, itemCount: Int) = MenuSectionDto(
        key = key,
        title = key,
        items = (1..itemCount).map { CustomerMenuItemDto(id = it.toLong(), name = "$key $it", price = 10.0) }
    )

    // list: 0 profile, 1 tabs, 2 header A, 3-4 A items, 5 header B, 6 B item, 7 header C, 8-10 C items
    private val layout = MenuListLayout(
        sections = listOf(section("A", 2), section("B", 1), section("C", 3)),
        firstSectionIndex = 2
    )

    @Test
    fun `header indices account for leading items and section sizes`() {
        assertEquals(listOf(2, 5, 7), layout.headerIndices)
    }

    @Test
    fun `sectionAt maps headers and items to their section`() {
        assertEquals(0, layout.sectionAt(2))
        assertEquals(0, layout.sectionAt(4))
        assertEquals(1, layout.sectionAt(5))
        assertEquals(1, layout.sectionAt(6))
        assertEquals(2, layout.sectionAt(7))
        assertEquals(2, layout.sectionAt(10))
    }

    @Test
    fun `items above the menu belong to the first section`() {
        assertEquals(0, layout.sectionAt(0))
        assertEquals(0, layout.sectionAt(1))
    }

    @Test
    fun `an empty menu has no headers`() {
        val empty = MenuListLayout(emptyList(), firstSectionIndex = 2)
        assertEquals(emptyList<Int>(), empty.headerIndices)
        assertEquals(0, empty.sectionAt(5))
    }

    @Test
    fun `the offers section takes one row for its card carousel`() {
        // list: 0 profile, 1 tabs, 2 header Offers, 3 cards row, 4 header A, 5-6 A items
        val withOffers = MenuListLayout(
            sections = listOf(section("offers", 3), section("A", 2)),
            firstSectionIndex = 2
        )
        assertEquals(listOf(2, 4), withOffers.headerIndices)
        assertEquals(0, withOffers.sectionAt(3))
        assertEquals(1, withOffers.sectionAt(5))
    }
}
