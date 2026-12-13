package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItemOptionGroup
import org.springframework.data.jpa.repository.JpaRepository

interface MenuItemOptionGroupRepository : JpaRepository<MenuItemOptionGroup, Long> {
    fun findAllByMenuItemIdInOrderBySortOrderAscIdAsc(menuItemIds: Collection<Long>): List<MenuItemOptionGroup>
    fun existsByMenuItemId(menuItemId: Long): Boolean
    fun deleteAllByMenuItemId(menuItemId: Long)
}
