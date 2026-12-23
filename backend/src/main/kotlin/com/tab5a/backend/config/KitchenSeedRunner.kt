package com.tab5a.backend.config

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.CulinaryCategory
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
@Component
@Profile("!test")
@ConditionalOnProperty(
    name = ["app.discovery.seed-kitchens"],
    havingValue = "true",
    matchIfMissing = false
)
class KitchenSeedRunner(
    private val kitchenRepository: KitchenRepository,
    private val userRepository: UserRepository,
    private val menuItemRepository: MenuItemRepository,
    private val kitchenMenuSeeder: KitchenMenuSeeder
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(KitchenSeedRunner::class.java)

    @Transactional
    override fun run(args: ApplicationArguments) {
        val seedEntries = listOf(
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-mamas-kitchen",
                email = "mamas.kitchen@seed.tab5a.local",
                ownerName = "Mama Nadia",
                kitchenName = "Mama's Kitchen",
                phoneNumber = "+201001112233",
                neighborhoodArea = "Maadi, Cairo",
                primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS.name,
                bio = "Authentic Egyptian & Casseroles",
                imageUrl = "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.90"),
                ratingCount = 184,
                followerCount = 520,
                sampleDishes = listOf(
                    "Stuffed Vine Leaves (Warak Enab)" to BigDecimal("130.00"),
                    "Roz Meammar Casserole" to BigDecimal("165.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-elchef-cloud",
                email = "elchef.cloud@seed.tab5a.local",
                ownerName = "Chef Karim",
                kitchenName = "El-Chef Cloud",
                phoneNumber = "+201002223344",
                neighborhoodArea = "Zamalek, Cairo",
                primaryCategory = CulinaryCategory.CLOUD_KITCHEN.name,
                bio = "Gourmet Comfort & Grills",
                imageUrl = "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.90"),
                ratingCount = 312,
                followerCount = 490,
                sampleDishes = listOf(
                    "Smoked Smash Burger" to BigDecimal("185.00"),
                    "Charcoal Kofta Platter" to BigDecimal("210.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-sweet-bites",
                email = "sweet.bites@seed.tab5a.local",
                ownerName = "Heba Mansour",
                kitchenName = "Sweet Bites Home",
                phoneNumber = "+201003334455",
                neighborhoodArea = "Dokki, Giza",
                primaryCategory = CulinaryCategory.SWEET_DESSERTS.name,
                bio = "Homemade Pastries & Kunafa",
                imageUrl = "https://images.unsplash.com/photo-1551024601-bec78aea704b?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.80"),
                ratingCount = 96,
                followerCount = 340,
                sampleDishes = listOf(
                    "Pistachio Cream Kunafa" to BigDecimal("140.00"),
                    "Baked Om Ali" to BigDecimal("95.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-bayt-pot",
                email = "alex.pot@seed.tab5a.local",
                ownerName = "Teta Fatma",
                kitchenName = "Bayt Home Pot",
                phoneNumber = "+201004445566",
                neighborhoodArea = "Sheikh Zayed, Giza",
                primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS.name,
                bio = "Daily Egyptian Home Specials",
                imageUrl = "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.70"),
                ratingCount = 78,
                followerCount = 275,
                sampleDishes = listOf(
                    "Molokhia with Roasted Chicken" to BigDecimal("175.00"),
                    "Spiced Liver Sandwich Box" to BigDecimal("110.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-tant-salwa",
                email = "tant.salwa@seed.tab5a.local",
                ownerName = "Tant Salwa",
                kitchenName = "Tant Salwa's Table",
                phoneNumber = "+201005556677",
                neighborhoodArea = "Mansoura, Dakahlia",
                primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS.name,
                bio = "Slow-cooked Fattah, Bamia & Stuffed Pigeon",
                imageUrl = "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.85"),
                ratingCount = 142,
                followerCount = 415,
                sampleDishes = listOf(
                    "Lamb Fattah with Garlic Vinegar" to BigDecimal("240.00"),
                    "Bamia Tagine with Beef" to BigDecimal("195.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-nile-bakery",
                email = "nile.bakery@seed.tab5a.local",
                ownerName = "Mariam Adel",
                kitchenName = "Mariam's Sugar & Crumb",
                phoneNumber = "+201006667788",
                neighborhoodArea = "Tanta, Gharbia",
                primaryCategory = CulinaryCategory.SWEET_DESSERTS.name,
                bio = "Artisan Basbousa, Tarts & Cinnamon Rolls",
                imageUrl = "https://images.unsplash.com/photo-1578985545062-69928b1d9587?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.95"),
                ratingCount = 203,
                followerCount = 460,
                sampleDishes = listOf(
                    "Ghee Hazelnut Basbousa Tray" to BigDecimal("155.00"),
                    "Salted Caramel Brioche Box" to BigDecimal("125.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-med-cloud",
                email = "med.cloud@seed.tab5a.local",
                ownerName = "Youssef Tarek",
                kitchenName = "Mediterranean Bowl Hub",
                phoneNumber = "+201007778899",
                neighborhoodArea = "New Cairo, Cairo",
                primaryCategory = CulinaryCategory.CLOUD_KITCHEN.name,
                bio = "Fresh Shawarma Bowls, Falafel & Wraps",
                imageUrl = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.75"),
                ratingCount = 119,
                followerCount = 310,
                sampleDishes = listOf(
                    "Chicken Shawarma Rice Bowl" to BigDecimal("145.00"),
                    "Crispy Halloumi Wrap" to BigDecimal("115.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-bahary-seafood",
                email = "bahary.kitchen@seed.tab5a.local",
                ownerName = "Om Hassan",
                kitchenName = "Coastal Home Seafood",
                phoneNumber = "+201008889900",
                neighborhoodArea = "Port Fouad, Port Said",
                primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS.name,
                bio = "Coastal Sayadiya Rice & Baked Seabass",
                imageUrl = "https://images.unsplash.com/photo-1534422298391-e4f8c172dddb?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.80"),
                ratingCount = 165,
                followerCount = 385,
                sampleDishes = listOf(
                    "Sayadiya Fish Tagine" to BigDecimal("220.00"),
                    "Garlic Butter Shrimp Casserole" to BigDecimal("260.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-knafa-house",
                email = "knafa.house@seed.tab5a.local",
                ownerName = "Nourhan Samir",
                kitchenName = "Nourhan's Sweet Oven",
                phoneNumber = "+201009990011",
                neighborhoodArea = "Ismailia, Ismailia",
                primaryCategory = CulinaryCategory.SWEET_DESSERTS.name,
                bio = "Mango Kunafa, Baklava & Molten Cakes",
                imageUrl = "https://images.unsplash.com/photo-1565958011703-44f9829ba187?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.65"),
                ratingCount = 64,
                followerCount = 210,
                sampleDishes = listOf(
                    "Mango Cream Kunafa Cup" to BigDecimal("85.00"),
                    "Walnut Honey Baklava" to BigDecimal("150.00")
                )
            ),
            SeedKitchenSpec(
                firebaseUid = "seed-vendor-pasta-lab",
                email = "pasta.lab@seed.tab5a.local",
                ownerName = "Omar Sherif",
                kitchenName = "Cairo Pasta Cloud",
                phoneNumber = "+201001234567",
                neighborhoodArea = "Nasr City, Cairo",
                primaryCategory = CulinaryCategory.CLOUD_KITCHEN.name,
                bio = "Handmade Bechamel, Alfredo & Truffle Pasta",
                imageUrl = "https://images.unsplash.com/photo-1621996346565-e3dbc646d9a9?auto=format&fit=crop&w=900&q=80",
                rating = BigDecimal("4.82"),
                ratingCount = 138,
                followerCount = 365,
                sampleDishes = listOf(
                    "Macarona Bechamel Bake" to BigDecimal("150.00"),
                    "Creamy Chicken Pesto Penne" to BigDecimal("170.00")
                )
            )
        )

        val existingKitchensByOwner = kitchenRepository.findAll().associateBy { it.ownerUserId }
        val newKitchens = mutableListOf<Kitchen>()
        val updatedKitchens = mutableListOf<Kitchen>()
        val newMenuItems = mutableListOf<MenuItem>()
        val seededVendors = mutableListOf<Pair<Long, String>>()

        seedEntries.forEach { spec ->
            val owner = userRepository.findByFirebaseUid(spec.firebaseUid)
                .orElseGet {
                    userRepository.findByEmail(spec.email).orElseGet {
                        userRepository.save(
                            User(
                                firebaseUid = spec.firebaseUid,
                                email = spec.email,
                                role = Role.VENDOR,
                                name = spec.ownerName
                            )
                        )
                    }
                }

            seededVendors.add(owner.id to spec.primaryCategory)
            val coordinates = AREA_COORDINATES[spec.neighborhoodArea]
            val existing = existingKitchensByOwner[owner.id]
            if (existing != null) {
                var changed = false
                if (existing.imageUrl.isNullOrBlank()) {
                    existing.imageUrl = spec.imageUrl
                    changed = true
                }
                if (existing.latitude == null && coordinates != null) {
                    existing.latitude = coordinates.first
                    existing.longitude = coordinates.second
                    changed = true
                }
                // Ensure all standard payment methods are accepted (kit-06 / TAB-283)
                val expectedMethods = setOf(
                    PaymentMethod.CASH_ON_DELIVERY,
                    PaymentMethod.VODAFONE_CASH,
                    PaymentMethod.INSTAPAY
                )
                if (existing.acceptedPaymentMethods != expectedMethods) {
                    existing.acceptedPaymentMethods = expectedMethods.toMutableSet()
                    changed = true
                }
                if (changed) {
                    updatedKitchens.add(existing)
                }
                return@forEach
            }

            newKitchens.add(
                Kitchen(
                    ownerUserId = owner.id,
                    name = spec.kitchenName,
                    phoneNumber = spec.phoneNumber,
                    neighborhoodArea = spec.neighborhoodArea,
                    latitude = coordinates?.first,
                    longitude = coordinates?.second,
                    primaryCategory = spec.primaryCategory,
                    bio = spec.bio,
                    imageUrl = spec.imageUrl,
                    rating = spec.rating,
                    ratingCount = spec.ratingCount,
                    followerCount = spec.followerCount,
                    isActive = true,
                    acceptedPaymentMethods = mutableSetOf(
                        PaymentMethod.CASH_ON_DELIVERY,
                        PaymentMethod.VODAFONE_CASH,
                        PaymentMethod.INSTAPAY
                    )
                )
            )

            spec.sampleDishes.forEach { (dishName, dishPrice) ->
                newMenuItems.add(
                    MenuItem(
                        vendorId = owner.id,
                        name = dishName,
                        description = "Freshly prepared by ${spec.kitchenName}",
                        price = dishPrice,
                        isAvailable = true
                    )
                )
            }
        }

        if (updatedKitchens.isNotEmpty()) {
            kitchenRepository.saveAll(updatedKitchens)
        }
        if (newKitchens.isNotEmpty()) {
            kitchenRepository.saveAll(newKitchens)
            menuItemRepository.saveAll(newMenuItems)
        }
        // fuller demo menus with options (KIT-02); also fills kitchens seeded before this existed
        val menuDishesAdded = seededVendors.sumOf { (vendorId, category) -> kitchenMenuSeeder.seedMenu(vendorId, category) }
        val photosAdded = seededVendors.sumOf { (vendorId, _) -> kitchenMenuSeeder.fillMissingPhotos(vendorId) }
        // demo offers (KIT-04): refreshed when a kitchen has none active
        val offersSet = seededVendors.sumOf { (vendorId, _) -> kitchenMenuSeeder.seedOffers(vendorId) }
        log.info(
            "KitchenSeedRunner: added {} kitchens ({} menu items), backfilled {} kitchens, added {} menu dishes, {} dish photos, {} offers",
            newKitchens.size,
            newMenuItems.size,
            updatedKitchens.size,
            menuDishesAdded,
            photosAdded,
            offersSet
        )
    }

    private companion object {
        // Approximate centre of each Egyptian area used by the seed kitchens.
        val AREA_COORDINATES: Map<String, Pair<BigDecimal, BigDecimal>> = mapOf(
            "Maadi, Cairo" to (BigDecimal("29.960200") to BigDecimal("31.256900")),
            "Zamalek, Cairo" to (BigDecimal("30.060900") to BigDecimal("31.219700")),
            "Dokki, Giza" to (BigDecimal("30.038500") to BigDecimal("31.212100")),
            "Sheikh Zayed, Giza" to (BigDecimal("30.045900") to BigDecimal("30.976000")),
            "Mansoura, Dakahlia" to (BigDecimal("31.040900") to BigDecimal("31.378500")),
            "Tanta, Gharbia" to (BigDecimal("30.786500") to BigDecimal("31.000400")),
            "New Cairo, Cairo" to (BigDecimal("30.007400") to BigDecimal("31.491300")),
            "Port Fouad, Port Said" to (BigDecimal("31.242300") to BigDecimal("32.317700")),
            "Ismailia, Ismailia" to (BigDecimal("30.596500") to BigDecimal("32.271500")),
            "Nasr City, Cairo" to (BigDecimal("30.051100") to BigDecimal("31.365600"))
        )
    }

    private data class SeedKitchenSpec(
        val firebaseUid: String,
        val email: String,
        val ownerName: String,
        val kitchenName: String,
        val phoneNumber: String,
        val neighborhoodArea: String,
        val primaryCategory: String,
        val bio: String,
        val imageUrl: String,
        val rating: BigDecimal,
        val ratingCount: Int,
        val followerCount: Int,
        val sampleDishes: List<Pair<String, BigDecimal>>
    )
}
