package com.tab5a.backend.discovery.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.discovery.dto.UpdateVendorKitchenSettingsRequest
import com.tab5a.backend.discovery.dto.VendorKitchenSettingsResponse
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.service.VendorKitchenSettingsService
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal
import java.time.LocalTime

// kit-06 (TAB-286): controller tests for GET and PUT /api/vendor/kitchen
@WebMvcTest(VendorKitchenSettingsController::class)
@Import(SecurityConfig::class)
class VendorKitchenSettingsControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var settingsService: VendorKitchenSettingsService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long = 7L): UsernamePasswordAuthenticationToken {
        val principal = AuthenticatedUser(
            uid = "uid-$userId",
            email = "user$userId@test.com",
            userId = userId,
            role = role
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    }

    @Test
    fun `GET vendor kitchen returns settings for vendor`() {
        val response = VendorKitchenSettingsResponse(
            id = 10L,
            name = "Mama's Kitchen",
            bio = "Home cooked food",
            phoneNumber = "01012345678",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = null,
            latitude = BigDecimal("31.215600"),
            longitude = BigDecimal("29.955300"),
            baseDeliveryFee = BigDecimal("15.00"),
            deliveryFeePerKm = BigDecimal("5.00"),
            maxDeliveryKm = BigDecimal("10.00"),
            prepTimeMinutes = 30,
            opensAt = LocalTime.of(10, 0),
            closesAt = LocalTime.of(23, 0)
        )
        `when`(settingsService.getSettings(7L)).thenReturn(response)

        mockMvc.perform(get("/api/vendor/kitchen").with(authentication(authAs(Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Mama's Kitchen"))
            .andExpect(jsonPath("$.deliveryFeePerKm").value(5.00))
    }

    @Test
    fun `GET vendor kitchen returns 403 for non-vendor`() {
        mockMvc.perform(get("/api/vendor/kitchen").with(authentication(authAs(Role.CUSTOMER))))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `PUT vendor kitchen updates settings for vendor`() {
        val request = UpdateVendorKitchenSettingsRequest(
            name = "Nadia's Kitchen",
            bio = "Fresh trays",
            phoneNumber = "01012345678",
            neighborhoodArea = "Smouha",
            imageUrl = null,
            latitude = BigDecimal("31.215600"),
            longitude = BigDecimal("29.955300"),
            baseDeliveryFee = BigDecimal("20.00"),
            deliveryFeePerKm = BigDecimal("6.00"),
            maxDeliveryKm = BigDecimal("12.00"),
            prepTimeMinutes = 40,
            opensAt = LocalTime.of(18, 0),
            closesAt = LocalTime.of(2, 0),
            acceptedPaymentMethods = setOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.INSTAPAY)
        )
        val response = VendorKitchenSettingsResponse(
            id = 10L,
            name = "Nadia's Kitchen",
            bio = "Fresh trays",
            phoneNumber = "01012345678",
            neighborhoodArea = "Smouha",
            imageUrl = null,
            latitude = BigDecimal("31.215600"),
            longitude = BigDecimal("29.955300"),
            baseDeliveryFee = BigDecimal("20.00"),
            deliveryFeePerKm = BigDecimal("6.00"),
            maxDeliveryKm = BigDecimal("12.00"),
            prepTimeMinutes = 40,
            opensAt = LocalTime.of(18, 0),
            closesAt = LocalTime.of(2, 0),
            acceptedPaymentMethods = setOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.INSTAPAY)
        )
        `when`(settingsService.updateSettings(7L, request)).thenReturn(response)

        mockMvc.perform(
            put("/api/vendor/kitchen")
                .with(authentication(authAs(Role.VENDOR)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"name":"Nadia's Kitchen","bio":"Fresh trays","phoneNumber":"01012345678","neighborhoodArea":"Smouha","latitude":31.215600,"longitude":29.955300,"baseDeliveryFee":20.00,"deliveryFeePerKm":6.00,"maxDeliveryKm":12.00,"prepTimeMinutes":40,"opensAt":"18:00","closesAt":"02:00","acceptedPaymentMethods":["CASH_ON_DELIVERY","INSTAPAY"]}"""
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Nadia's Kitchen"))
            .andExpect(jsonPath("$.opensAt").value("18:00:00"))
            .andExpect(jsonPath("$.acceptedPaymentMethods.length()").value(2))
    }
}
