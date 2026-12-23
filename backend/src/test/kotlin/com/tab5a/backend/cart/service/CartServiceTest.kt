package com.tab5a.backend.cart.service

import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.model.Cart
import com.tab5a.backend.cart.model.CartItem
import com.tab5a.backend.cart.repository.CartItemRepository
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.menu.service.DailyBatchService
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.repository.KitchenRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Optional

class CartServiceTest {

    private lateinit var cartRepository: CartRepository
    private lateinit var cartItemRepository: CartItemRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var vendorApplicationRepository: VendorApplicationRepository
    private lateinit var userRepository: UserRepository
    private lateinit var optionGroupRepository: MenuItemOptionGroupRepository
    private lateinit var optionRepository: MenuItemOptionRepository
    private lateinit var dailyBatchService: DailyBatchService
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var cartService: CartService

    private val now = Instant.parse("2026-12-10T12:00:00Z")

    @BeforeEach
    fun setUp() {
        cartRepository = mockk()
        cartItemRepository = mockk()
        menuItemRepository = mockk()
        vendorApplicationRepository = mockk()
        userRepository = mockk()
        optionGroupRepository = mockk()
        optionRepository = mockk()
        dailyBatchService = mockk(relaxed = true)
        kitchenRepository = mockk()
        cartService = CartService(
            cartRepository,
            cartItemRepository,
            menuItemRepository,
            vendorApplicationRepository,
            userRepository,
            optionGroupRepository,
            optionRepository,
            dailyBatchService,
            kitchenRepository,
            Clock.fixed(now, ZoneOffset.UTC)
        )
        every { kitchenRepository.findByOwnerUserId(any()) } returns null
        // dishes have no option groups unless a test says otherwise
        every { optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(any()) } returns emptyList()
    }

    private fun sampleMenuItem(
        id: Long = 10L,
        vendorId: Long = 20L,
        name: String = "Mahshi Tray",
        price: BigDecimal = BigDecimal("190.00"),
        maxQty: Int? = 3,
        isSoldOut: Boolean = false,
        offerPrice: BigDecimal? = null,
        offerEndsAt: Instant? = null
    ) = MenuItem(
        id = id,
        vendorId = vendorId,
        name = name,
        description = "Freshly cooked",
        price = price,
        maxQuantityPerOrder = maxQty,
        isSoldOut = isSoldOut,
        isAvailable = true,
        offerPrice = offerPrice,
        offerEndsAt = offerEndsAt
    )

    // Molokhia (id 10): Size (required, pick 1): Regular 1 (+0), Large 3 (+25);
    // Extras (optional, up to 2): Rice 7 (+15), Bread 8 (+5), Salad 9 (+20)
    private val size = MenuItemOptionGroup(id = 1L, menuItemId = 10L, name = "Size", isRequired = true, minSelect = 1, maxSelect = 1, sortOrder = 0)
    private val extras = MenuItemOptionGroup(id = 2L, menuItemId = 10L, name = "Extras", isRequired = false, minSelect = 0, maxSelect = 2, sortOrder = 1)
    private val regular = MenuItemOption(id = 1L, groupId = 1L, name = "Regular", extraPrice = BigDecimal("0.00"), sortOrder = 0)
    private val large = MenuItemOption(id = 3L, groupId = 1L, name = "Large", extraPrice = BigDecimal("25.00"), sortOrder = 1)
    private val rice = MenuItemOption(id = 7L, groupId = 2L, name = "Rice", extraPrice = BigDecimal("15.00"), sortOrder = 0)
    private val bread = MenuItemOption(id = 8L, groupId = 2L, name = "Bread", extraPrice = BigDecimal("5.00"), sortOrder = 1)
    private val salad = MenuItemOption(id = 9L, groupId = 2L, name = "Salad", extraPrice = BigDecimal("20.00"), sortOrder = 2)
    private val allOptions = listOf(regular, large, rice, bread, salad)

    /** Dish 10 with the option groups above, an empty cart for user 1, and saves that return the cart. */
    private fun stubDishWithOptions(dish: MenuItem = sampleMenuItem(price = BigDecimal("100.00"), maxQty = 5)): MenuItem {
        every { menuItemRepository.findByIdAndDeletedAtIsNull(dish.id) } returns Optional.of(dish)
        every { menuItemRepository.findAllById(any()) } returns listOf(dish)
        every { optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(dish.id)) } returns listOf(size, extras)
        every { optionGroupRepository.findAllById(any()) } answers { listOf(size, extras).filter { it.id in firstArg<Iterable<Long>>() } }
        every { optionRepository.findAllByGroupIdInOrderBySortOrderAscIdAsc(any()) } returns allOptions
        every { optionRepository.findAllById(any()) } answers { allOptions.filter { it.id in firstArg<Iterable<Long>>() } }
        every { cartRepository.save(any()) } answers { firstArg() }
        stubVendorMeta()
        return dish
    }

    private fun stubVendorMeta(vendorId: Long = 20L, kitchenName: String = "Mama's Kitchen") {
        every { vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(vendorId) } returns
            VendorApplication(
                id = 1L,
                userId = vendorId,
                kitchenName = kitchenName,
                phoneNumber = "+201001112233",
                neighborhoodArea = "Sidi Gaber",
                exactAddress = "Private St",
                primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
                status = VendorApplicationStatus.APPROVED
            )
        every { userRepository.findById(vendorId) } returns Optional.of(
            User(id = vendorId, firebaseUid = "uid-$vendorId", email = "v@test.com", role = Role.VENDOR, name = "Mama")
        )
    }

    @Test
    fun `getCart returns empty CartResponse when user has no cart`() {
        every { cartRepository.findByUserId(1L) } returns null

        val result = cartService.getCart(1L)

        assertEquals(0, result.itemCount)
        assertEquals(BigDecimal.ZERO, result.subtotal)
        assertEquals(emptyList<Any>(), result.items)
    }

    @Test
    fun `addItem throws DifferentKitchenCartException when cart belongs to another vendor`() {
        val existingCart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        existingCart.items.add(CartItem(id = 100L, cart = existingCart, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("190.00")))
        val otherDish = sampleMenuItem(id = 11L, vendorId = 99L, name = "Kunafa")

        every { menuItemRepository.findByIdAndDeletedAtIsNull(11L) } returns Optional.of(otherDish)
        every { cartRepository.findByUserId(1L) } returns existingCart
        stubVendorMeta(20L, "Mama's Kitchen")

        val ex = assertThrows(DifferentKitchenCartException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 11L, quantity = 1, replaceExistingCart = false))
        }

        assertEquals(20L, ex.currentVendorId)
        assertEquals("Mama's Kitchen", ex.currentKitchenName)
    }

    @Test
    fun `addItem replaces existing cart when replaceExistingCart is true`() {
        val existingCart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        existingCart.items.add(CartItem(id = 100L, cart = existingCart, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("190.00")))
        val otherDish = sampleMenuItem(id = 11L, vendorId = 99L, name = "Kunafa", price = BigDecimal("140.00"))

        every { menuItemRepository.findByIdAndDeletedAtIsNull(11L) } returns Optional.of(otherDish)
        every { cartRepository.findByUserId(1L) } returns existingCart
        every { cartRepository.saveAndFlush(any()) } answers { firstArg() }
        every { cartRepository.save(any()) } answers { firstArg() }
        every { menuItemRepository.findAllById(listOf(11L)) } returns listOf(otherDish)
        stubVendorMeta(99L, "Sweet Bites Home")

        val result = cartService.addItem(1L, AddCartItemRequest(menuItemId = 11L, quantity = 2, replaceExistingCart = true))

        assertEquals(99L, result.vendorId)
        assertEquals("Sweet Bites Home", result.kitchenName)
        assertEquals(2, result.itemCount)
        assertEquals(BigDecimal("280.00"), result.subtotal)
    }

    @Test
    fun `addItem rejects quantity exceeding maxQuantityPerOrder`() {
        val dish = sampleMenuItem(id = 10L, vendorId = 20L, maxQty = 2)
        every { menuItemRepository.findByIdAndDeletedAtIsNull(10L) } returns Optional.of(dish)
        every { cartRepository.findByUserId(1L) } returns null

        val ex = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 3))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `removeItem deletes cart when last item is removed`() {
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        val item = CartItem(id = 100L, cart = cart, menuItemId = 10L, quantity = 1, unitPrice = BigDecimal("190.00"))
        cart.items.add(item)

        every { cartItemRepository.findByIdAndCartUserId(100L, 1L) } returns item
        every { cartRepository.delete(cart) } just runs

        val result = cartService.removeItem(1L, 100L)

        assertEquals(0, result.itemCount)
        assertEquals(BigDecimal.ZERO, result.subtotal)
        verify(exactly = 1) { cartRepository.delete(cart) }
    }

    @Test
    fun `addItem saves the chosen options and prices the line with their extras`() {
        stubDishWithOptions()
        every { cartRepository.findByUserId(1L) } returns null

        val result = cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 2, optionIds = listOf(7L, 3L)))

        val line = result.items.single()
        assertEquals(BigDecimal("140.00"), line.unitPrice) // 100 + Large 25 + Rice 15
        assertEquals(BigDecimal("280.00"), result.subtotal)
        assertEquals(listOf("Size: Large", "Extras: Rice"), line.options.map { "${it.groupName}: ${it.name}" })
    }

    @Test
    fun `the same dish with other options is a new line and with the same options adds to its line`() {
        stubDishWithOptions()
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        every { cartRepository.findByUserId(1L) } returns cart

        cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 1, optionIds = listOf(1L)))
        cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 1, optionIds = listOf(3L, 8L)))
        val result = cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 2, optionIds = listOf(8L, 3L)))

        assertEquals(2, cart.items.size)
        assertEquals(listOf("1" to 1, "3,8" to 3), cart.items.map { it.optionsKey to it.quantity })
        assertEquals(listOf(BigDecimal("100.00"), BigDecimal("130.00")), result.items.map { it.unitPrice })
        assertEquals(4, result.itemCount)
    }

    @Test
    fun `addItem refuses a missing required option`() {
        stubDishWithOptions()
        every { cartRepository.findByUserId(1L) } returns null

        val ex = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(7L)))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertEquals("Choose an option for Size", ex.reason)
    }

    @Test
    fun `addItem refuses too many options in a group`() {
        stubDishWithOptions()
        every { cartRepository.findByUserId(1L) } returns null

        val tooManyExtras = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(1L, 7L, 8L, 9L)))
        }
        val twoSizes = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(1L, 3L)))
        }

        assertEquals("Choose up to 2 for Extras", tooManyExtras.reason)
        assertEquals("Choose only one option for Size", twoSizes.reason)
    }

    @Test
    fun `addItem refuses options that do not belong to the dish or are repeated`() {
        stubDishWithOptions()
        every { cartRepository.findByUserId(1L) } returns null

        val unknown = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(1L, 99L)))
        }
        val repeated = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(1L, 7L, 7L)))
        }

        assertEquals(HttpStatus.BAD_REQUEST, unknown.statusCode)
        assertEquals("Some options aren't available for Mahshi Tray", unknown.reason)
        assertEquals(HttpStatus.BAD_REQUEST, repeated.statusCode)
    }

    @Test
    fun `options sent for a dish without option groups are refused`() {
        val dish = sampleMenuItem(id = 10L)
        every { menuItemRepository.findByIdAndDeletedAtIsNull(10L) } returns Optional.of(dish)

        val ex = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(3L)))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `an active offer price is used and the extras are added on top`() {
        stubDishWithOptions(
            sampleMenuItem(price = BigDecimal("100.00"), maxQty = 5, offerPrice = BigDecimal("80.00"), offerEndsAt = now.plusSeconds(3600))
        )
        every { cartRepository.findByUserId(1L) } returns null

        val result = cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, optionIds = listOf(3L)))

        assertEquals(BigDecimal("105.00"), result.items.single().unitPrice) // offer 80 + Large 25
    }

    @Test
    fun `getCart re-prices a line whose offer has ended`() {
        val dish = stubDishWithOptions(
            sampleMenuItem(price = BigDecimal("100.00"), offerPrice = BigDecimal("80.00"), offerEndsAt = now.minusSeconds(60))
        )
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(
            CartItem(id = 100L, cart = cart, menuItemId = dish.id, optionIds = mutableSetOf(3L), quantity = 2, unitPrice = BigDecimal("105.00"))
        )
        every { cartRepository.findByUserId(1L) } returns cart

        val result = cartService.getCart(1L)

        assertEquals(BigDecimal("125.00"), result.items.single().unitPrice) // normal 100 + Large 25
        assertEquals(BigDecimal("250.00"), result.subtotal)
    }

    @Test
    fun `getCart says when the kitchen is busy, so checkout can say why`() {
        stubDishWithOptions(sampleMenuItem(price = BigDecimal("100.00")))
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(CartItem(id = 100L, cart = cart, menuItemId = 10L, optionIds = mutableSetOf(1L), quantity = 1, unitPrice = BigDecimal("100.00")))
        every { cartRepository.findByUserId(1L) } returns cart
        every { kitchenRepository.findByOwnerUserId(20L) } returns Kitchen(
            id = 1L, ownerUserId = 20L, name = "Mama's Kitchen", phoneNumber = "+201001112233",
            neighborhoodArea = "Sidi Gaber", primaryCategory = "SAVORY_HOME_FEASTS"
        ).apply {
            availabilityStatus = KitchenAvailabilityStatus.BUSY
            busyUntil = now.plusSeconds(1800)
        }

        val availability = cartService.getCart(1L).availability

        assertEquals(KitchenAvailabilityStatus.BUSY, availability?.status)
        assertEquals(now.plusSeconds(1800), availability?.busyUntil)
    }

    @Test
    fun `the per-order limit counts every line of the dish`() {
        stubDishWithOptions(sampleMenuItem(price = BigDecimal("100.00"), maxQty = 3))
        val cart = Cart(id = 5L, userId = 1L, vendorId = 20L)
        cart.items.add(CartItem(id = 100L, cart = cart, menuItemId = 10L, optionIds = mutableSetOf(1L), quantity = 2, unitPrice = BigDecimal("100.00")))
        every { cartRepository.findByUserId(1L) } returns cart

        val ex = assertThrows(ResponseStatusException::class.java) {
            cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 2, optionIds = listOf(3L)))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertEquals(1, cart.items.size)
    }
}
