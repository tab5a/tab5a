package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.MenuSectionDto

/**
 * Where each menu section sits in the kitchen page's LazyColumn, so category tabs can scroll to a
 * section and follow the scroll position. Pure so it can be unit tested.
 *
 * List layout: [firstSectionIndex] leading items (profile, tabs), then per section one header
 * followed by its items. The Offers section (KIT-04) is one header and a single row of cards.
 */
class MenuListLayout(sections: List<MenuSectionDto>, val firstSectionIndex: Int) {

    /** List index of each section's header, in section order. */
    val headerIndices: List<Int>

    init {
        var index = firstSectionIndex
        headerIndices = sections.map { section ->
            val header = index
            index += 1 + rowCount(section)
            header
        }
    }

    /**
     * The section that owns the list item at [listIndex]: the last section whose header is at or above it.
     * Items above the menu belong to the first section.
     */
    fun sectionAt(listIndex: Int): Int {
        if (headerIndices.isEmpty()) return 0
        val section = headerIndices.indexOfLast { it <= listIndex }
        return if (section >= 0) section else 0
    }

    companion object {
        /** List rows a section takes after its header: one carousel for Offers, one row per dish otherwise. */
        fun rowCount(section: MenuSectionDto): Int =
            if (MenuOffers.isOffersSection(section)) 1 else section.items.size
    }
}
