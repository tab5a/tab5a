package com.tab5a.backend.cart.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.dto.CartItemOptionResponse
import com.tab5a.backend.cart.dto.CartItemResponse
import com.tab5a.backend.cart.dto.CartResponse
import com.tab5a.backend.cart.service.CartService
import com.tab5a.backend.cart.service.DifferentKitchenCartException
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal

@WebMvcTest(CartController::class)
@Import(SecurityConfig::class)
class CartControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var cartService: CartService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role) = UsernamePasswordAuthenticationToken(
        AuthenticatedUser(userId = userId, uid = "uid-$userId", email = "u$userId@test.com", role = role),
        null,
        listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
    )

    @Test
    fun `GET api cart returns 200 for CUSTOMER`() {
        val response = CartResponse(
            id = 1L,
            vendorId = 20L,
            kitchenName = "Mama's Kitchen",
            neighborhoodArea = "Sidi Gaber",
            etaMinMinutes = 35,
            etaMaxMinutes = 45,
            items = listOf(
                CartItemResponse(
                    id = 100L,
                    menuItemId = 10L,
                    name = "Mahshi Tray",
                    description = "Serves 4-5",
                    unitPrice = BigDecimal("190.00"),
                    quantity = 2,
                    lineTotal = BigDecimal("380.00"),
                    maxQuantityPerOrder = 4,
                    isSoldOut = false,
                    isAvailable = true,
                    imageKey = null
                )
            ),
            itemCount = 2,
            subtotal = BigDecimal("380.00")
        )

        `when`(cartService.getCart(1L)).thenReturn(response)

        mockMvc.perform(get("/api/cart").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.kitchenName").value("Mama's Kitchen"))
            .andExpect(jsonPath("$.itemCount").value(2))
            .andExpect(jsonPath("$.subtotal").value(380.00))
    }

    @Test
    fun `GET api cart returns 200 for VENDOR dual-role ordering`() {
        `when`(cartService.getCart(2L)).thenReturn(CartResponse.empty())

        mockMvc.perform(get("/api/cart").with(authentication(authAs(2L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.itemCount").value(0))
    }

    @Test
    fun `GET api cart returns 403 for ADMIN`() {
        mockMvc.perform(get("/api/cart").with(authentication(authAs(99L, Role.ADMIN))))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `POST api cart items returns 409 DIFFERENT_KITCHEN on conflict`() {
        `when`(
            cartService.addItem(
                1L,
                com.tab5a.backend.cart.dto.AddCartItemRequest(menuItemId = 11L, quantity = 1, replaceExistingCart = false)
            )
        ).thenThrow(DifferentKitchenCartException(20L, "Mama's Kitchen"))

        mockMvc.perform(
            post("/api/cart/items")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"menuItemId":11,"quantity":1,"replaceExistingCart":false}""")
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("DIFFERENT_KITCHEN"))
            .andExpect(jsonPath("$.currentKitchenName").value("Mama's Kitchen"))
    }

    @Test
    fun `POST api cart items passes the chosen options and returns them on the line`() {
        val line = CartItemResponse(
            id = 100L,
            menuItemId = 10L,
            name = "Molokhia",
            description = "",
            unitPrice = BigDecimal("125.00"),
            quantity = 1,
            lineTotal = BigDecimal("125.00"),
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            imageKey = null,
            options = listOf(CartItemOptionResponse(3L, "Large", "Size", BigDecimal("25.00")))
        )
        val response = CartResponse(
            id = 1L, vendorId = 20L, kitchenName = "Mama's Kitchen", neighborhoodArea = "Sidi Gaber",
            etaMinMinutes = 35, etaMaxMinutes = 45, items = listOf(line), itemCount = 1, subtotal = BigDecimal("125.00")
        )
        `when`(cartService.addItem(1L, AddCartItemRequest(menuItemId = 10L, quantity = 1, optionIds = listOf(3L))))
            .thenReturn(response)

        mockMvc.perform(
            post("/api/cart/items")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"menuItemId":10,"quantity":1,"optionIds":[3]}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.items[0].unitPrice").value(125.00))
            .andExpect(jsonPath("$.items[0].options[0].name").value("Large"))
            .andExpect(jsonPath("$.items[0].options[0].groupName").value("Size"))
            .andExpect(jsonPath("$.items[0].options[0].extraPrice").value(25.00))
    }
}
