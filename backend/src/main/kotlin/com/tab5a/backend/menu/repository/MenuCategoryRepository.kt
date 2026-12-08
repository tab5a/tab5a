package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuCategory
import org.springframework.data.jpa.repository.JpaRepository

interface MenuCategoryRepository : JpaRepository<MenuCategory, Long> {
    fun findAllByVendorIdOrderByNameAsc(vendorId: Long): List<MenuCategory>
    fun existsByVendorIdAndNameIgnoreCase(vendorId: Long, name: String): Boolean
}
