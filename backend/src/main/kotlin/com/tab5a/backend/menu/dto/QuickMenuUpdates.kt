package com.tab5a.backend.menu.dto

import jakarta.validation.constraints.DecimalMin
import java.math.BigDecimal
import java.time.Instant

data class UpdateMenuItemPriceRequest(
    @field:DecimalMin(value = "0.01", message = "Price must be greater than zero")
    val price: BigDecimal,

    val version: Long? = null
)

data class UpdateMenuItemOfferRequest(
    @field:DecimalMin(value = "0.01", message = "Offer price must be greater than zero")
    val offerPrice: BigDecimal? = null,

    val offerEndsAt: Instant? = null,

    val version: Long? = null
)
