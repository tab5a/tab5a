package com.tab5a.backend.discovery.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.discovery.dto.DeliveryQuoteResponse
import com.tab5a.backend.discovery.dto.CustomerMenuItemResponse
import com.tab5a.backend.discovery.dto.KitchenDetailsResponse
import com.tab5a.backend.discovery.dto.KitchenMenuResponse
import com.tab5a.backend.discovery.dto.MenuSectionResponse
import com.tab5a.backend.discovery.dto.OptionGroupResponse
import com.tab5a.backend.discovery.dto.OptionResponse
import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
import com.tab5a.backend.discovery.service.KitchenDetailsService
import com.tab5a.backend.discovery.service.KitchenDiscoveryService
import com.tab5a.backend.discovery.service.KitchenMenuService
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
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.service.ClosedReason
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalTime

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
    private lateinit var kitchenMenuService: KitchenMenuService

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
            followerCount = 480,
            availability = KitchenAvailabilityResponse(
                status = KitchenAvailabilityStatus.BUSY,
                closedReason = null,
                opensAt = null,
                busyUntil = Instant.parse("2026-12-13T18:30:00Z")
            )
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
            .andExpect(jsonPath("$.content[0].availability.status").value("BUSY"))
            .andExpect(jsonPath("$.content[0].availability.busyUntil").value("2026-12-13T18:30:00Z"))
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
            ),
            availability = KitchenAvailabilityResponse(
                status = KitchenAvailabilityStatus.CLOSED,
                closedReason = ClosedReason.OUTSIDE_HOURS,
                opensAt = LocalTime.of(9, 0),
                busyUntil = null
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
            .andExpect(jsonPath("$.availability.status").value("CLOSED"))
            .andExpect(jsonPath("$.availability.closedReason").value("OUTSIDE_HOURS"))
            .andExpect(jsonPath("$.availability.opensAt").value("09:00"))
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

    @Test
    fun `GET api kitchens id menu returns sections without authentication`() {
        `when`(kitchenMenuService.getKitchenMenu(1L)).thenReturn(
            KitchenMenuResponse(
                kitchenId = 1L,
                sections = listOf(
                    MenuSectionResponse(
                        key = "Single Portions",
                        title = "Single Portions",
                        items = listOf(
                            CustomerMenuItemResponse(
                                id = 10L,
                                name = "Molokhia with Chicken",
                                description = "Garlicky molokhia",
                                imageUrl = null,
                                price = BigDecimal("145.00"),
                                offerPrice = null,
                                offerEndsAt = null,
                                isSoldOut = false,
                                maxQuantityPerOrder = 5,
                                dailyBatchLimit = null,
                                portionsOrderedToday = 0,
                                remainingDailyPortions = null,
                                allergens = emptyList(),
                                hasOptions = true,
                                optionGroups = listOf(
                                    OptionGroupResponse(
                                        id = 1L,
                                        name = "Size",
                                        isRequired = true,
                                        minSelect = 1,
                                        maxSelect = 1,
                                        options = listOf(
                                            OptionResponse(1L, "Regular", BigDecimal.ZERO),
                                            OptionResponse(2L, "Large", BigDecimal("45.00"))
                                        )
                                    )
                                )
                            )
                        )
                    )
                )
            )
        )

        mockMvc.perform(get("/api/kitchens/1/menu"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.kitchenId").value(1))
            .andExpect(jsonPath("$.sections[0].title").value("Single Portions"))
            .andExpect(jsonPath("$.sections[0].items[0].name").value("Molokhia with Chicken"))
            .andExpect(jsonPath("$.sections[0].items[0].isSoldOut").value(false))
            .andExpect(jsonPath("$.sections[0].items[0].hasOptions").value(true))
            .andExpect(jsonPath("$.sections[0].items[0].offerPrice").isEmpty)
            .andExpect(jsonPath("$.sections[0].items[0].optionGroups[0].isRequired").value(true))
            .andExpect(jsonPath("$.sections[0].items[0].optionGroups[0].options[1].extraPrice").value(45.0))
    }

    @Test
    fun `GET api kitchens id menu sends offer end time as UTC ISO-8601`() {
        `when`(kitchenMenuService.getKitchenMenu(1L)).thenReturn(
            KitchenMenuResponse(
                kitchenId = 1L,
                sections = listOf(
                    MenuSectionResponse(
                        key = "offers",
                        title = "Offers",
                        items = listOf(
                            CustomerMenuItemResponse(
                                id = 10L,
                                name = "Om Ali",
                                description = "",
                                imageUrl = null,
                                price = BigDecimal("90.00"),
                                offerPrice = BigDecimal("70.00"),
                                offerEndsAt = java.time.Instant.parse("2026-12-11T18:00:00Z"),
                                isSoldOut = false,
                                maxQuantityPerOrder = null,
                                dailyBatchLimit = null,
                                portionsOrderedToday = 0,
                                remainingDailyPortions = null,
                                allergens = emptyList(),
                                hasOptions = false,
                                optionGroups = emptyList()
                            )
                        )
                    )
                )
            )
        )

        mockMvc.perform(get("/api/kitchens/1/menu"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.sections[0].key").value("offers"))
            .andExpect(jsonPath("$.sections[0].items[0].offerPrice").value(70.0))
            .andExpect(jsonPath("$.sections[0].items[0].offerEndsAt").value("2026-12-11T18:00:00Z"))
    }

    @Test
    fun `GET api kitchens id menu returns 404 for an unknown kitchen`() {
        `when`(kitchenMenuService.getKitchenMenu(99L))
            .thenThrow(ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found"))

        mockMvc.perform(get("/api/kitchens/99/menu"))
            .andExpect(status().isNotFound)
    }
}
