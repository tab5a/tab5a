package com.tab5a.backend.menu.dto

// menu-04: request payload for toggling item availability / sold out
data class UpdateAvailabilityRequest(
    val isAvailable: Boolean
)
