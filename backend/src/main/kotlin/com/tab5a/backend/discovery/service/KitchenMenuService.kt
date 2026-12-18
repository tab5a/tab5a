package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.CustomerMenuItemResponse
import com.tab5a.backend.discovery.dto.KitchenMenuResponse
import com.tab5a.backend.discovery.dto.MenuSectionResponse
import com.tab5a.backend.discovery.dto.OptionGroupResponse
import com.tab5a.backend.discovery.dto.OptionResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.DailyBatchService
import com.tab5a.backend.menu.service.VendorMenuService
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant

/**
 * Builds a kitchen's public menu (KIT-02 / TAB-181).
 * Section order: Offers (KIT-04), then the default categories in their fixed order,
 * then the kitchen's own categories A–Z. Deleted items and empty sections are left out.
 * Items on offer appear in Offers and also in their own category, both with the offer price.
 */
@Service
class KitchenMenuService(
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val optionGroupRepository: MenuItemOptionGroupRepository,
    private val optionRepository: MenuItemOptionRepository,
    private val dailyBatchService: DailyBatchService,
    // offers are checked against UTC "now"; tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC(),
    private val imageStorageService: ImageStorageService? = null
) {

    @Transactional
    fun getKitchenMenu(kitchenId: Long): KitchenMenuResponse {
        val kitchen = kitchenRepository.findByIdAndIsActiveTrue(kitchenId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found") }

        val items = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(kitchen.ownerUserId)
        if (items.isEmpty()) {
            return KitchenMenuResponse(kitchenId = kitchen.id, sections = emptyList())
        }

        val dailyBatches = dailyBatchService.getCurrentStates(items, Instant.now(clock))

        val groups = optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(items.map { it.id })
        val optionsByGroup = if (groups.isEmpty()) {
            emptyMap()
        } else {
            optionRepository.findAllByGroupIdInOrderBySortOrderAscIdAsc(groups.map { it.id }).groupBy { it.groupId }
        }
        val groupsByItem = groups
            .map { group ->
                group.menuItemId to OptionGroupResponse(
                    id = group.id,
                    name = group.name,
                    isRequired = group.isRequired,
                    minSelect = group.minSelect,
                    maxSelect = group.maxSelect,
                    options = optionsByGroup[group.id].orEmpty().map {
                        OptionResponse(id = it.id, name = it.name, extraPrice = it.extraPrice)
                    }
                )
            }
            // a group with no options can't be chosen from, so it isn't shown
            .filter { (_, group) -> group.options.isNotEmpty() }
            .groupBy({ it.first }, { it.second })

        val now = Instant.now(clock)
        val responses = items.associate {
            it.id to toResponse(it, groupsByItem[it.id].orEmpty(), now, dailyBatches[it.id])
        }

        val categorySections = items
            .groupBy { it.category.trim() }
            .toList()
            .sortedWith(compareBy<Pair<String, List<MenuItem>>>(
                { categoryRank(it.first) },
                { it.first.lowercase() }
            ))
            .map { (category, categoryItems) ->
                MenuSectionResponse(
                    key = category,
                    title = category,
                    items = categoryItems.map { responses.getValue(it.id) }
                )
            }

        // sold-out dishes can't be ordered, so they stay out of Offers (their category still shows the price)
        val offerItems = responses.values
            .filter { it.offerPrice != null && !it.isSoldOut }
            .sortedWith(compareBy<CustomerMenuItemResponse>(
                { it.offerEndsAt == null },   // ending soonest first, open-ended last
                { it.offerEndsAt },
                { it.name.lowercase() }
            ))
        val offersSection = offerItems.takeIf { it.isNotEmpty() }?.let {
            MenuSectionResponse(key = OFFERS_KEY, title = OFFERS_TITLE, items = it)
        }

        return KitchenMenuResponse(kitchenId = kitchen.id, sections = listOfNotNull(offersSection) + categorySections)
    }

    private fun categoryRank(category: String): Int {
        val index = VendorMenuService.DEFAULT_CATEGORIES.indexOfFirst { it.equals(category, ignoreCase = true) }
        return if (index >= 0) index else VendorMenuService.DEFAULT_CATEGORIES.size
    }

    private fun toResponse(
        item: MenuItem,
        groups: List<OptionGroupResponse>,
        now: Instant,
        dailyBatch: com.tab5a.backend.menu.model.DailyBatchSnapshot?
    ): CustomerMenuItemResponse {
        val offer = MenuOffers.activeOffer(item, now)
        return CustomerMenuItemResponse(
            id = item.id,
            name = item.name,
            description = item.description,
            imageUrl = item.imageKey?.takeIf { it.isNotBlank() }?.let { key ->
                imageStorageService?.resolveUrl(key) ?: key
            },
            price = item.price,
            offerPrice = offer?.price,
            offerEndsAt = offer?.endsAt,
            isSoldOut = item.isSoldOut || !item.isAvailable || dailyBatch?.isDailyLimitReached == true,
            maxQuantityPerOrder = item.maxQuantityPerOrder,
            dailyBatchLimit = dailyBatch?.dailyBatchLimit ?: item.dailyBatchLimit,
            portionsOrderedToday = dailyBatch?.portionsOrderedToday ?: 0,
            remainingDailyPortions = dailyBatch?.remainingDailyPortions,
            allergens = item.allergens.sortedBy { it.name },
            hasOptions = groups.isNotEmpty(),
            optionGroups = groups
        )
    }

    companion object {
        const val OFFERS_KEY = "offers"
        const val OFFERS_TITLE = "Offers"
    }
}
