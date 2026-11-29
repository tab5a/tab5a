package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItem
import org.springframework.data.jpa.repository.JpaRepository

interface MenuItemRepository : JpaRepository<MenuItem, Long> {
    fun findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId: Long): List<MenuItem>
}
