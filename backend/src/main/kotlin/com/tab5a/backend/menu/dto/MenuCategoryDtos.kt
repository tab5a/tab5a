package com.tab5a.backend.menu.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

// menu-05: request and response dtos for vendor categories
data class CreateCategoryRequest(
    @field:NotBlank(message = "Category name is required")
    @field:Size(max = 60, message = "Category name must be at most 60 characters")
    val name: String,
    val itemIds: List<Long> = emptyList()
)

data class MenuCategoryResponse(
    val id: Long,
    val name: String
)
