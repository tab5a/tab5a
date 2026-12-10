package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItem
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

interface MenuItemRepository : JpaRepository<MenuItem, Long> {
    fun findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId: Long): List<MenuItem>
    fun findByIdAndDeletedAtIsNull(id: Long): Optional<MenuItem>
    fun countByVendorIdAndDeletedAtIsNull(vendorId: Long): Long
    fun findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(vendorId: Long): List<MenuItem>
}
