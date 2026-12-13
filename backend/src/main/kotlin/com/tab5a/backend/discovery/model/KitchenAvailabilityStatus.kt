package com.tab5a.backend.discovery.model

/** Whether a kitchen takes new orders. Orders already in progress are never affected. */
enum class KitchenAvailabilityStatus {
    OPEN,
    BUSY,
    CLOSED
}
