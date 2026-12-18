package com.tab5a.backend.checkout.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.checkout.dto.CustomerOrderPage
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.checkout.service.CustomerOrderService
import com.tab5a.backend.common.OrderApiException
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
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(CustomerOrderController::class)
@Import(SecurityConfig::class)
class CustomerOrderControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var customerOrderService: CustomerOrderService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long = 1L) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser(uid = "uid-$userId", email = "user$userId@test.com", userId = userId, role = role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    )

    @Test
    fun `the list is paged for the signed-in customer`() {
        `when`(customerOrderService.listOrders(1L, 2, 10)).thenReturn(CustomerOrderPage(emptyList(), 2, 10, false))

        mockMvc.perform(get("/api/orders?page=2&size=10").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.page").value(2))
            .andExpect(jsonPath("$.hasMore").value(false))
    }

    @Test
    fun `a late cancel gets 409 CANCEL_WINDOW_CLOSED`() {
        `when`(customerOrderService.cancel(1L, 55L, CancellationReason.CUSTOMER_REQUEST)).thenThrow(
            OrderApiException(HttpStatus.CONFLICT, "CANCEL_WINDOW_CLOSED", "The kitchen already has this order",
                mapOf("currentStatus" to "PLACED"))
        )

        mockMvc.perform(post("/api/orders/55/cancel").with(authAs(Role.CUSTOMER)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CANCEL_WINDOW_CLOSED"))
    }

    @Test
    fun `nobody signed in gets 401`() {
        mockMvc.perform(get("/api/orders")).andExpect(status().isUnauthorized)
    }
}
