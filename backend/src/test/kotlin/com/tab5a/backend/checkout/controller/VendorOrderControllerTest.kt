package com.tab5a.backend.checkout.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.checkout.service.VendorOrderActionService
import com.tab5a.backend.checkout.service.VendorOrderService
import com.tab5a.backend.common.OrderApiException
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(VendorOrderController::class)
@Import(SecurityConfig::class)
class VendorOrderControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var vendorOrderService: VendorOrderService

    @MockBean
    private lateinit var vendorOrderActionService: VendorOrderActionService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long = 20L) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser(uid = "uid-$userId", email = "user$userId@test.com", userId = userId, role = role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    )

    @Test
    fun `a vendor gets their own queue`() {
        `when`(vendorOrderService.getActiveOrders(20L)).thenReturn(emptyList())

        mockMvc.perform(get("/api/vendor/orders/active").with(authAs(Role.VENDOR)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
    }

    @Test
    fun `a customer can't see a vendor queue`() {
        mockMvc.perform(get("/api/vendor/orders/active").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `nobody signed in gets 401`() {
        mockMvc.perform(get("/api/vendor/orders/active"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `a late accept gets 409 with the current status`() {
        `when`(vendorOrderActionService.accept(20L, 7L, 30)).thenThrow(
            OrderApiException(HttpStatus.CONFLICT, "ORDER_STATUS_CHANGED", "This order is already EXPIRED", mapOf("currentStatus" to "EXPIRED"))
        )

        mockMvc.perform(
            post("/api/vendor/orders/7/accept").with(authAs(Role.VENDOR))
                .contentType(MediaType.APPLICATION_JSON).content("""{"prepTimeMinutes":30}""")
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("ORDER_STATUS_CHANGED"))
            .andExpect(jsonPath("$.currentStatus").value("EXPIRED"))
    }

    @Test
    fun `a customer can't reject an order`() {
        mockMvc.perform(
            post("/api/vendor/orders/7/reject").with(authAs(Role.CUSTOMER))
                .contentType(MediaType.APPLICATION_JSON).content("""{"reasonCode":"TOO_BUSY"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `a bad extra-minutes value gets 400 with its code`() {
        `when`(vendorOrderActionService.extendEta(20L, 7L, 20)).thenThrow(
            OrderApiException(HttpStatus.BAD_REQUEST, "INVALID_EXTRA_MINUTES", "Add 10, 15 or 30 minutes")
        )

        mockMvc.perform(
            post("/api/vendor/orders/7/extend-eta").with(authAs(Role.VENDOR))
                .contentType(MediaType.APPLICATION_JSON).content("""{"extraMinutes":20}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_EXTRA_MINUTES"))
    }

    @Test
    fun `a customer can't mark an order delivered`() {
        mockMvc.perform(post("/api/vendor/orders/7/delivered").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isForbidden)
    }
}
