package com.tab5a.backend.checkout.dto

import com.tab5a.backend.checkout.model.CancellationReason

data class CancelOrderRequest(
    val reason: CancellationReason = CancellationReason.CUSTOMER_REQUEST
)
