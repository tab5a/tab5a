package com.tab5a.backend.discovery.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.discovery.dto.DeliveryQuoteResponse
import com.tab5a.backend.discovery.dto.KitchenDetailsResponse
import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
import com.tab5a.backend.discovery.service.KitchenDetailsService
import com.tab5a.backend.discovery.service.KitchenDiscoveryService
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal

@WebMvcTest(KitchenDiscoveryController::class)
@Import(SecurityConfig::class)
class KitchenDiscoveryControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var kitchenDiscoveryService: KitchenDiscoveryService

    @MockBean
    private lateinit var kitchenDetailsService: KitchenDetailsService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    @Test
    fun `GET api kitchens popular returns 200 without authentication`() {
        val kitchen = PopularKitchenResponse(
            id = 1L,
            name = "Mama Fatma's Pot",
            neighborhoodArea = "Gleem",
            primaryCategory = "SAVORY_HOME_FEASTS",
            bio = "Slow-cooked Alexandrian classics",
            imageUrl = null,
            rating = 4.9,
            ratingCount = 210,
            followerCount = 480
        )

        val pageResponse = PopularKitchensPageResponse(
            content = listOf(kitchen),
            page = 0,
            size = 6,
            totalElements = 1,
            totalPages = 1,
            hasNext = false
        )

        `when`(
            kitchenDiscoveryService.getPopularKitchens(
                category = "SAVORY_HOME_FEASTS",
                query = "mahshi",
                page = 0,
                size = 6
            )
        ).thenReturn(pageResponse)

        mockMvc.perform(
            get("/api/kitchens/popular")
                .param("category", "SAVORY_HOME_FEASTS")
                .param("query", "mahshi")
                .param("page", "0")
                .param("size", "6")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].id").value(1))
            .andExpect(jsonPath("$.content[0].name").value("Mama Fatma's Pot"))
            .andExpect(jsonPath("$.content[0].primaryCategory").value("SAVORY_HOME_FEASTS"))
            .andExpect(jsonPath("$.content[0].followerCount").value(480))
            .andExpect(jsonPath("$.content[0].rating").value(4.9))
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(6))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.totalPages").value(1))
            .andExpect(jsonPath("$.hasNext").value(false))
    }

    @Test
    fun `GET api kitchens id returns details and delivery quote without authentication`() {
        val details = KitchenDetailsResponse(
            id = 1L,
            name = "Mama Fatma's Pot",
            phoneNumber = "+201001112233",
            bio = "Slow-cooked Alexandrian classics",
            imageUrl = null,
            neighborhoodArea = "Gleem",
            primaryCategory = "SAVORY_HOME_FEASTS",
            rating = 4.9,
            ratingCount = 210,
            followerCount = 480,
            dishCount = 12,
            delivery = DeliveryQuoteResponse(
                locationProvided = true,
                outOfRange = false,
                distanceKm = BigDecimal("1.4"),
                fee = BigDecimal("22.00"),
                baseFee = BigDecimal("15.00"),
                etaMinMinutes = 35,
                etaMaxMinutes = 45
            )
        )
        `when`(kitchenDetailsService.getKitchenDetails(1L, 31.01, 30.0)).thenReturn(details)

        mockMvc.perform(
            get("/api/kitchens/1")
                .param("lat", "31.01")
                .param("lng", "30.0")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.phoneNumber").value("+201001112233"))
            .andExpect(jsonPath("$.dishCount").value(12))
            .andExpect(jsonPath("$.delivery.distanceKm").value(1.4))
            .andExpect(jsonPath("$.delivery.fee").value(22.0))
            .andExpect(jsonPath("$.delivery.etaMinMinutes").value(35))
            .andExpect(jsonPath("$.latitude").doesNotExist())
            .andExpect(jsonPath("$.longitude").doesNotExist())
    }

    @Test
    fun `GET api kitchens id returns 404 for an unknown kitchen`() {
        `when`(kitchenDetailsService.getKitchenDetails(99L, null, null))
            .thenThrow(ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found"))

        mockMvc.perform(get("/api/kitchens/99"))
            .andExpect(status().isNotFound)
    }
}
