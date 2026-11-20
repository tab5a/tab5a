package com.tab5a.backend.identity.dto

import jakarta.validation.constraints.Size

// body of POST /api/auth/sync; name is optional (google sign-ins have no sign-up form)
data class AuthSyncRequest(
    @field:Size(max = 100, message = "Name must be at most 100 characters")
    val name: String? = null
)
