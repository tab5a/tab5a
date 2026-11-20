package com.tab5a.backend.identity.dto

import java.time.Instant

data class DeleteAccountResponse(
    val message: String,
    val deletedAt: Instant,
    val restoreUntil: Instant
)