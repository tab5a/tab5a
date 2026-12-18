package com.tab5a.backend.menu.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AdminRemoveMenuItemRequest(
    @field:NotBlank(message = "A non-blank removal reason is required")
    @field:Size(max = 500, message = "Removal reason must be 500 characters or fewer")
    val reason: String
)
