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
import com.tab5a.backend.menu.repository.MenuItemRepository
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
import java.util.Optional

class CartServiceTest {

    private lateinit var cartRepository: CartRepository
    private lateinit var cartItemRepository: CartItemRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var vendorApplicationRepository: VendorApplicationRepository
    private lateinit var userRepository: UserRepository
    private lateinit var cartService: CartService

    @BeforeEach
    fun setUp() {
        cartRepository = mockk()
        cartItemRepository = mockk()
        menuItemRepository = mockk()
        vendorApplicationRepository = mockk()
        userRepository = mockk()
        cartService = CartService(
            cartRepository,
            cartItemRepository,
            menuItemRepository,
            vendorApplicationRepository,
            userRepository
        )
    }

    private fun sampleMenuItem(
        id: Long = 10L,
        vendorId: Long = 20L,
        name: String = "Mahshi Tray",
        price: BigDecimal = BigDecimal("190.00"),
        maxQty: Int? = 3,
        isSoldOut: Boolean = false
    ) = MenuItem(
        id = id,
        vendorId = vendorId,
        name = name,
        description = "Freshly cooked",
        price = price,
        maxQuantityPerOrder = maxQty,
        isSoldOut = isSoldOut,
        isAvailable = true
    )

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
}
