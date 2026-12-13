package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItemOption
import org.springframework.data.jpa.repository.JpaRepository

interface MenuItemOptionRepository : JpaRepository<MenuItemOption, Long> {
    fun findAllByGroupIdInOrderBySortOrderAscIdAsc(groupIds: Collection<Long>): List<MenuItemOption>
    fun deleteAllByGroupIdIn(groupIds: Collection<Long>)
}
