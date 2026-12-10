package com.tab5a.backend.discovery.service

import com.tab5a.backend.menu.model.MenuItem
import java.math.BigDecimal
import java.time.Instant

/** An offer the customer can use right now (KIT-04 / TAB-183). */
data class ActiveOffer(val price: BigDecimal, val endsAt: Instant?)

object MenuOffers {

    /**
     * The item's offer if it is active at [now]: an offer price lower than the price, and no end
     * time or one after [now]. Anything else (expired, not cheaper, missing) counts as no offer.
     */
    fun activeOffer(item: MenuItem, now: Instant): ActiveOffer? {
        val offerPrice = item.offerPrice ?: return null
        if (offerPrice.signum() <= 0 || offerPrice >= item.price) return null
        val endsAt = item.offerEndsAt
        if (endsAt != null && !endsAt.isAfter(now)) return null
        return ActiveOffer(offerPrice, endsAt)
    }
}
