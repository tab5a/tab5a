package com.tab5a.backend.discovery.dto

import com.tab5a.backend.menu.model.AllergenTag
import java.math.BigDecimal
import java.time.Instant

/** Customer-facing kitchen menu (KIT-02 / TAB-181), grouped into ordered sections. */
data class KitchenMenuResponse(
    val kitchenId: Long,
    val sections: List<MenuSectionResponse>
)

data class MenuSectionResponse(
    val key: String,
    val title: String,
    val items: List<CustomerMenuItemResponse>
)

data class CustomerMenuItemResponse(
    val id: Long,
    val name: String,
    val description: String,
    val imageUrl: String?,
    val price: BigDecimal,
    // filled by offers (KIT-04); null until then
    val offerPrice: BigDecimal?,
    val offerEndsAt: Instant?,
    val isSoldOut: Boolean,
    val maxQuantityPerOrder: Int?,
    val allergens: List<AllergenTag>,
    val hasOptions: Boolean,
    val optionGroups: List<OptionGroupResponse>
)

data class OptionGroupResponse(
    val id: Long,
    val name: String,
    val isRequired: Boolean,
    val minSelect: Int,
    val maxSelect: Int,
    val options: List<OptionResponse>
)

data class OptionResponse(
    val id: Long,
    val name: String,
    val extraPrice: BigDecimal
)
