package com.tab5a.backend.checkout.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.checkout.dto.DeliveryDetailsResponse
import com.tab5a.backend.checkout.dto.PaymentMethodOptionDto
import com.tab5a.backend.checkout.dto.PaymentMethodsResponse
import com.tab5a.backend.checkout.dto.ProcessSimulatedPaymentResponse
import com.tab5a.backend.checkout.service.CheckoutService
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

@WebMvcTest(CheckoutController::class, OrderPaymentController::class)
@Import(SecurityConfig::class)
class CheckoutControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var checkoutService: CheckoutService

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
    fun `GET checkout payment-methods returns 200 for CUSTOMER`() {
        `when`(checkoutService.getPaymentMethods(1L)).thenReturn(
            PaymentMethodsResponse(
                methods = listOf(
                    PaymentMethodOptionDto("cod", "Cash on Delivery", "Pay upon hot arrival", "cash", false),
                    PaymentMethodOptionDto("instapay", "InstaPay", "Instant transfer", "instapay", true)
                ),
                defaultMethodId = "cod"
            )
        )

        mockMvc.perform(get("/api/checkout/payment-methods").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.defaultMethodId").value("cod"))
            .andExpect(jsonPath("$.methods[1].id").value("instapay"))
    }

    @Test
    fun `GET checkout payment-methods returns 200 for VENDOR dual-role ordering`() {
        `when`(checkoutService.getPaymentMethods(2L)).thenReturn(
            PaymentMethodsResponse(methods = emptyList(), defaultMethodId = "cod")
        )

        mockMvc.perform(get("/api/checkout/payment-methods").with(authentication(authAs(2L, Role.VENDOR))))
            .andExpect(status().isOk)
    }

    @Test
    fun `GET checkout payment-methods returns 403 for ADMIN`() {
        mockMvc.perform(get("/api/checkout/payment-methods").with(authentication(authAs(99L, Role.ADMIN))))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `POST checkout delivery-details rejects invalid Egyptian phone with 400`() {
        mockMvc.perform(
            post("/api/checkout/delivery-details")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"phone":"12345","address":"Sidi Gaber"}""")
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `POST orders id payment processes simulated payment for CUSTOMER`() {
        `when`(checkoutService.processSimulatedPayment(1L, 55L, "SUCCESS")).thenReturn(
            ProcessSimulatedPaymentResponse(
                orderId = 55L,
                status = "PLACED",
                gatewayReference = "SIM-PAY-55",
                message = "Paid"
            )
        )

        mockMvc.perform(
            post("/api/orders/55/payment")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"outcome":"SUCCESS"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("PLACED"))
            .andExpect(jsonPath("$.gatewayReference").value("SIM-PAY-55"))
    }
}
