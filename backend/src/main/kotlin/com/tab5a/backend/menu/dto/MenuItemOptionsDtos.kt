package com.tab5a.backend.menu.dto

import java.math.BigDecimal

// menu-12: vendor option groups and options DTOs
data class VendorOptionGroupDto(
    val id: Long = 0,
    val name: String,
    val isRequired: Boolean = false,
    val minSelect: Int = 0,
    val maxSelect: Int = 1,
    val options: List<VendorOptionDto> = emptyList()
)

data class VendorOptionDto(
    val id: Long = 0,
    val name: String,
    val extraPrice: BigDecimal = BigDecimal.ZERO
)

data class ReplaceMenuItemOptionsRequest(
    val groups: List<VendorOptionGroupDto> = emptyList()
)
