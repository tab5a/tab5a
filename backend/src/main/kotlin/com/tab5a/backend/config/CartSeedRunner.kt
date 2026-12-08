package com.tab5a.backend.config

import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

/**
 * Idempotently seeds sample customer accounts, vendor menu items, and active carts
 * so CART-01 (TAB-185) can be previewed immediately on startup.
 */
@Component
@Profile("!test")
@ConditionalOnProperty(
    name = ["app.cart.seed-data"],
    havingValue = "true",
    matchIfMissing = true
)
class CartSeedRunner(
    private val userRepository: UserRepository,
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val menuItemRepository: MenuItemRepository,
    private val cartRepository: CartRepository
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(CartSeedRunner::class.java)

    @Transactional
    override fun run(args: ApplicationArguments) {
        if (cartRepository.count() > 0L) {
            log.info("CartSeedRunner: carts table already populated — skipping")
            return
        }

        val mamaVendor = ensureVendorWithApplication(
            firebaseUid = "seed-cart-vendor-mamas",
            email = "mamas.kitchen.cart@seed.tab5a.local",
            ownerName = "Mama Nadia",
            kitchenName = "Mama's Kitchen",
            neighborhoodArea = "Sidi Gaber",
            category = CulinaryCategory.SAVORY_HOME_FEASTS
        )

        val mamaDishes = ensureMenuItems(
            vendorId = mamaVendor.id,
            specs = listOf(
                Triple("Family Mahshi & Tagine Feast", "Serves 4-5 • Extra tahini dip & pickles", BigDecimal("380.00")) to 3,
                Triple("Authentic Egyptian Meat Tagine", "Mild spice • 100% Baladi tender beef", BigDecimal("190.00")) to 4,
                Triple("Alexandrian Seafood Sayadiya", "Single Feast • Extra charred lemon", BigDecimal("210.00")) to 5
            )
        )

        val seedCustomers = listOf(
            ensureCustomer("seed-customer-1", "nour.customer@seed.tab5a.local", "Nour El-Din"),
            ensureCustomer("seed-customer-2", "omar.customer@seed.tab5a.local", "Omar Khaled")
        )

        // Seed carts for both sample customers and any existing real CUSTOMER accounts without a cart
        val existingCustomers = userRepository.findAll()
            .filter { it.role == Role.CUSTOMER && !it.isDeleted && !it.isBanned }
        val targetCustomers = (seedCustomers + existingCustomers).distinctBy { it.id }

        var createdCarts = 0
        targetCustomers.forEach { customer ->
            if (cartRepository.findByUserId(customer.id) != null) return@forEach

            val cart = Cart(userId = customer.id, vendorId = mamaVendor.id)
            mamaDishes.forEachIndexed { index, dish ->
                val qty = if (index == 0) 1 else 1
                cart.items.add(
                    CartItem(
                        cart = cart,
                        menuItemId = dish.id,
                        quantity = qty,
                        unitPrice = dish.price
                    )
                )
            }
            cartRepository.save(cart)
            createdCarts++
        }

        log.info(
            "CartSeedRunner: seeded {} carts with {} dishes for {} customers",
            createdCarts,
            mamaDishes.size,
            targetCustomers.size
        )
    }

    private fun ensureCustomer(firebaseUid: String, email: String, name: String): User {
        return userRepository.findByFirebaseUid(firebaseUid).orElseGet {
            userRepository.findByEmail(email).orElseGet {
                userRepository.save(
                    User(
                        firebaseUid = firebaseUid,
                        email = email,
                        role = Role.CUSTOMER,
                        name = name
                    )
                )
            }
        }
    }

    private fun ensureVendorWithApplication(
        firebaseUid: String,
        email: String,
        ownerName: String,
        kitchenName: String,
        neighborhoodArea: String,
        category: CulinaryCategory
    ): User {
        val vendor = userRepository.findByFirebaseUid(firebaseUid).orElseGet {
            userRepository.findByEmail(email).orElseGet {
                userRepository.save(
                    User(
                        firebaseUid = firebaseUid,
                        email = email,
                        role = Role.VENDOR,
                        name = ownerName
                    )
                )
            }
        }

        val existingApp = vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(vendor.id)
        if (existingApp == null) {
            vendorApplicationRepository.save(
                VendorApplication(
                    userId = vendor.id,
                    kitchenName = kitchenName,
                    phoneNumber = "+201001112233",
                    neighborhoodArea = neighborhoodArea,
                    exactAddress = "Seeded Private Address",
                    primaryCategory = category,
                    kitchenBio = "Mama prepares with baladi ghee",
                    status = VendorApplicationStatus.APPROVED
                )
            )
        }
        return vendor
    }

    private fun ensureMenuItems(
        vendorId: Long,
        specs: List<Pair<Triple<String, String, BigDecimal>, Int>>
    ): List<MenuItem> {
        val existing = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId)
        if (existing.isNotEmpty()) return existing

        val created = specs.map { (info, maxQty) ->
            MenuItem(
                vendorId = vendorId,
                name = info.first,
                description = info.second,
                price = info.third,
                maxQuantityPerOrder = maxQty,
                isAvailable = true,
                isSoldOut = false
            )
        }
        return menuItemRepository.saveAll(created)
    }
}
