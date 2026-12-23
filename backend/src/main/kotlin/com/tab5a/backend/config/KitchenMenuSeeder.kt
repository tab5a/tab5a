package com.tab5a.backend.config

import com.tab5a.backend.discovery.service.MenuOffers
import com.tab5a.backend.menu.model.MenuCategory
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.VendorMenuService
import com.tab5a.backend.onboarding.model.CulinaryCategory
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Seeds a fuller demo menu for the seed kitchens (KIT-02 / TAB-181): dishes in every default category,
 * one custom category, option groups on some dishes and one sold-out dish.
 * Only adds what is missing (matched by dish name), so it is safe to run on every start.
 * Seed dishes also get a stock photo (free Unsplash images) until vendor photo upload (TAB-16) exists.
 */
@Component
class KitchenMenuSeeder(
    private val menuItemRepository: MenuItemRepository,
    private val menuCategoryRepository: MenuCategoryRepository,
    private val optionGroupRepository: MenuItemOptionGroupRepository,
    private val optionRepository: MenuItemOptionRepository,
    private val clock: Clock = Clock.systemUTC()
) {

    /** Returns the number of dishes added. */
    fun seedMenu(vendorId: Long, primaryCategory: String): Int {
        val template = TEMPLATES[primaryCategory] ?: TEMPLATES.getValue(CulinaryCategory.SAVORY_HOME_FEASTS.name)
        val existingNames = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(vendorId)
            .map { it.name.lowercase() }
            .toSet()
        val missing = template.filter { it.name.lowercase() !in existingNames }
        if (missing.isEmpty()) return 0

        missing.map { it.category }
            .distinct()
            .filter { category -> VendorMenuService.DEFAULT_CATEGORIES.none { it.equals(category, ignoreCase = true) } }
            .filterNot { menuCategoryRepository.existsByVendorIdAndNameIgnoreCase(vendorId, it) }
            .forEach { menuCategoryRepository.save(MenuCategory(vendorId = vendorId, name = it)) }

        val savedItems = menuItemRepository.saveAll(
            missing.map { dish ->
                MenuItem(
                    vendorId = vendorId,
                    name = dish.name,
                    description = dish.description,
                    price = BigDecimal(dish.price),
                    category = dish.category,
                    imageKey = photoFor(dish.name),
                    maxQuantityPerOrder = 5,
                    isSoldOut = dish.soldOut,
                    isAvailable = !dish.soldOut
                )
            }
        )

        savedItems.zip(missing).forEach { (item, dish) ->
            dish.groups.forEachIndexed { groupIndex, groupSpec ->
                val group = optionGroupRepository.save(
                    MenuItemOptionGroup(
                        menuItemId = item.id,
                        name = groupSpec.name,
                        isRequired = groupSpec.required,
                        minSelect = if (groupSpec.required) 1 else 0,
                        maxSelect = groupSpec.maxSelect,
                        sortOrder = groupIndex
                    )
                )
                optionRepository.saveAll(
                    groupSpec.options.mapIndexed { optionIndex, (name, extra) ->
                        MenuItemOption(
                            groupId = group.id,
                            name = name,
                            extraPrice = BigDecimal(extra),
                            sortOrder = optionIndex
                        )
                    }
                )
            }
        }
        return savedItems.size
    }

    /**
     * Puts two dishes on offer (KIT-04) when the kitchen has no active offer: one ending in
     * [TIMED_OFFER_HOURS] hours and one with no end time. Re-running after the timed one ends
     * starts a fresh one, so the demo always has offers. Returns the number of offers set.
     */
    fun seedOffers(vendorId: Long): Int {
        val now = Instant.now(clock)
        val items = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(vendorId)
        if (items.any { MenuOffers.activeOffer(it, now) != null }) return 0

        val candidates = items.filter { it.isAvailable && !it.isSoldOut }.take(2)
        candidates.forEachIndexed { index, item ->
            val timed = index == 0
            item.offerPrice = discounted(item.price, if (timed) 0.20 else 0.15)
            item.offerEndsAt = if (timed) now.plus(Duration.ofHours(TIMED_OFFER_HOURS)) else null
        }
        if (candidates.isNotEmpty()) menuItemRepository.saveAll(candidates)
        return candidates.size
    }

    /** price minus [percent], rounded down to a multiple of 5 EGP and always below the price. */
    private fun discounted(price: BigDecimal, percent: Double): BigDecimal {
        val target = price.multiply(BigDecimal.valueOf(1 - percent))
        val rounded = target.divide(FIVE, 0, RoundingMode.FLOOR).multiply(FIVE)
        val offer = if (rounded.signum() > 0) rounded else target.setScale(0, RoundingMode.FLOOR)
        return offer.max(BigDecimal.ONE).min(price.subtract(BigDecimal.ONE)).setScale(2)
    }

    /** Gives a stock photo to the vendor's dishes that have none and match a known dish. Returns how many. */
    fun fillMissingPhotos(vendorId: Long): Int {
        val updated = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(vendorId)
            .filter { it.imageKey.isNullOrBlank() }
            .mapNotNull { item -> photoFor(item.name)?.let { item.imageKey = it; item } }
        if (updated.isNotEmpty()) menuItemRepository.saveAll(updated)
        return updated.size
    }

    private fun photoFor(dishName: String): String? {
        val name = dishName.lowercase()
        val photoId = DISH_PHOTOS.firstOrNull { (keyword, _) -> keyword in name }?.second ?: return null
        return "https://images.unsplash.com/photo-$photoId?auto=format&fit=crop&w=600&q=80"
    }

    private data class SeedDish(
        val name: String,
        val description: String,
        val price: String,
        val category: String,
        val soldOut: Boolean = false,
        val groups: List<SeedGroup> = emptyList()
    )

    private data class SeedGroup(
        val name: String,
        val required: Boolean,
        val maxSelect: Int,
        val options: List<Pair<String, String>>
    )

    private companion object {
        const val TIMED_OFFER_HOURS = 8L
        private val FIVE = BigDecimal(5)

        const val SINGLE = "Single Portions"
        const val TRAYS = "Trays & Feasts"
        const val DESSERTS = "Desserts"
        const val DRINKS = "Drinks"

        // dish-name keyword -> Unsplash photo id; first match wins, so specific keywords come first
        val DISH_PHOTOS: List<Pair<String, String>> = listOf(
            "molokhia" to "1594756202469-9ff9799b2e4e",
            "rice bowl" to "1679279726946-a158b8bcaa23",
            "lemonade" to "1523677011781-c91d1bbe2f9e",
            "burger" to "1568901346375-23c9450c58cd",
            "kofta" to "1763647818263-62a9256f097c",
            "vine leaves" to "1759679134771-835a874351fe",
            "mahshi" to "1673646960062-9aeb2188335f",
            "kunafa" to "1778447812923-88a9e3e6b567",
            "baklava" to "1786174045066-72297be6e9f4",
            "sweets box" to "1763995735447-37a527a973da",
            "basbousa" to "1772469625117-412cb49042e6",
            "om ali" to "1626256157372-17bd6f8e8d50",
            "roz bel laban" to "1768203635611-c8542d3d1c6f",
            "sahlab" to "1533651131910-36d95c33b6c5",
            "karkade" to "1563636680-28d36aeb83a4",
            "chocolate" to "1605807646983-377bc5a76493",
            "brioche" to "1775172258063-8f20e384503c",
            "wrap" to "1671572579845-52270341950f",
            "sandwich" to "1700937314577-898450cafe35",
            "fattah" to "1778634304493-23531df07739",
            "bamia" to "1583549322901-9edf5dad0cc4",
            "fish" to "1492470026006-0e12a33eb7fb",
            "shrimp" to "1762631882900-e3174bada2ed",
            "roz meammar" to "1751688164384-e718f6e3e2ae",
            "bechamel" to "1767065584295-e5879ad624c2",
            "pasta tray" to "1767065584295-e5879ad624c2",
            "penne" to "1676300184847-4ee4030409c0"
        )

        val TEMPLATES: Map<String, List<SeedDish>> = mapOf(
            CulinaryCategory.SAVORY_HOME_FEASTS.name to listOf(
                SeedDish(
                    name = "Molokhia with Chicken",
                    description = "Garlicky molokhia with a quarter roast chicken and vermicelli rice.",
                    price = "145.00",
                    category = SINGLE,
                    groups = listOf(
                        SeedGroup("Size", required = true, maxSelect = 1, options = listOf("Regular" to "0", "Large" to "45")),
                        SeedGroup(
                            "Extras", required = false, maxSelect = 3,
                            options = listOf("Extra rice" to "20", "Extra chicken piece" to "55", "Garlic toum" to "10")
                        )
                    )
                ),
                SeedDish(
                    name = "Vine Leaves Mahshi",
                    description = "Hand-rolled vine leaves stuffed with herbed rice, slow-cooked in lemon broth.",
                    price = "120.00",
                    category = SINGLE
                ),
                SeedDish(
                    name = "Roz Meammar Tray",
                    description = "Oven-baked creamy rice with butter and milk, the Sunday-lunch classic.",
                    price = "420.00",
                    category = TRAYS,
                    groups = listOf(
                        SeedGroup("Serves", required = true, maxSelect = 1, options = listOf("4 people" to "0", "6 people" to "180"))
                    )
                ),
                SeedDish(
                    name = "Family Mahshi Mix Tray",
                    description = "Peppers, zucchini, eggplant and cabbage mahshi for the whole family.",
                    price = "380.00",
                    category = TRAYS,
                    soldOut = true
                ),
                SeedDish(
                    name = "Om Ali",
                    description = "Baked puff pastry with milk, nuts and raisins, served warm.",
                    price = "75.00",
                    category = DESSERTS,
                    groups = listOf(
                        SeedGroup("Extras", required = false, maxSelect = 2, options = listOf("Extra nuts" to "15", "Cream on top" to "10"))
                    )
                ),
                SeedDish(
                    name = "Karkade",
                    description = "Chilled hibiscus drink, lightly sweetened.",
                    price = "35.00",
                    category = DRINKS
                )
            ),
            CulinaryCategory.SWEET_DESSERTS.name to listOf(
                SeedDish(
                    name = "Basbousa with Cream",
                    description = "Semolina cake soaked in syrup and filled with fresh cream.",
                    price = "90.00",
                    category = DESSERTS,
                    groups = listOf(
                        SeedGroup("Size", required = true, maxSelect = 1, options = listOf("Piece" to "0", "Half tray" to "140"))
                    )
                ),
                SeedDish(
                    name = "Nutella Kunafa",
                    description = "Crispy kunafa filled with Nutella and topped with pistachio.",
                    price = "110.00",
                    category = DESSERTS,
                    groups = listOf(
                        SeedGroup(
                            "Extras", required = false, maxSelect = 3,
                            options = listOf("Extra pistachio" to "25", "Ice cream scoop" to "20", "Lotus drizzle" to "15")
                        )
                    )
                ),
                SeedDish(
                    name = "Roz Bel Laban",
                    description = "Creamy rice pudding with a hint of rose water.",
                    price = "45.00",
                    category = SINGLE
                ),
                SeedDish(
                    name = "Assorted Sweets Box (1 kg)",
                    description = "A mixed box of basbousa, konafa and baklava for gatherings.",
                    price = "450.00",
                    category = TRAYS,
                    soldOut = true
                ),
                SeedDish(
                    name = "Hot Sahlab",
                    description = "Warm milk pudding drink with coconut, nuts and cinnamon.",
                    price = "50.00",
                    category = DRINKS
                )
            ),
            CulinaryCategory.CLOUD_KITCHEN.name to listOf(
                SeedDish(
                    name = "Smash Burger",
                    description = "Two crispy smashed beef patties, cheddar and house sauce in a brioche bun.",
                    price = "165.00",
                    category = SINGLE,
                    groups = listOf(
                        SeedGroup("Size", required = true, maxSelect = 1, options = listOf("Single" to "0", "Double" to "70")),
                        SeedGroup(
                            "Extras", required = false, maxSelect = 3,
                            options = listOf("Extra cheese" to "15", "Beef bacon" to "35", "Side fries" to "30")
                        )
                    )
                ),
                SeedDish(
                    name = "Chicken Shawarma Wrap",
                    description = "Marinated chicken, garlic sauce and pickles wrapped in saj bread.",
                    price = "95.00",
                    category = SINGLE
                ),
                SeedDish(
                    name = "Party Pasta Tray",
                    description = "A large tray of baked pasta for 6–8 people.",
                    price = "520.00",
                    category = TRAYS,
                    soldOut = true
                ),
                SeedDish(
                    name = "Molten Chocolate Cake",
                    description = "Warm chocolate cake with a gooey centre.",
                    price = "85.00",
                    category = DESSERTS
                ),
                SeedDish(
                    name = "Hibiscus Lemonade",
                    description = "Fresh lemonade shaken with hibiscus and mint.",
                    price = "40.00",
                    category = DRINKS
                )
            )
        )
    }
}
