package com.tab5a.backend.notification.service

import java.time.Instant

data class AdminMenuItemRemovedEvent(
    val vendorId: Long,
    val menuItemId: Long,
    val menuItemName: String,
    val reason: String,
    val removedAt: Instant
)
