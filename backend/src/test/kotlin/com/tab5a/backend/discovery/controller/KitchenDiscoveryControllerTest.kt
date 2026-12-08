package com.tab5a.backend.discovery.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.discovery.dto.PopularKitchenResponse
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

@WebMvcTest(KitchenDiscoveryController::class)
@Import(SecurityConfig::class)
class KitchenDiscoveryControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var kitchenDiscoveryService: KitchenDiscoveryService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    @Test
    fun `GET api kitchens popular returns 200 without authentication`() {
        val kitchen = PopularKitchenResponse(
            id = 1L,
            name = "Mama Fatma's Pot",
            phoneNumber = "+201001112233",
            neighborhoodArea = "Gleem",
            primaryCategory = "SAVORY_HOME_FEASTS",
            bio = "Slow-cooked Alexandrian classics",
            imageUrl = null,
            rating = 4.9,
            ratingCount = 210,
            followerCount = 480
        )

        `when`(
            kitchenDiscoveryService.getPopularKitchens(
                category = "SAVORY_HOME_FEASTS",
                query = "mahshi",
                limit = 6
            )
        ).thenReturn(listOf(kitchen))

        mockMvc.perform(
            get("/api/kitchens/popular")
                .param("category", "SAVORY_HOME_FEASTS")
                .param("query", "mahshi")
                .param("limit", "6")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].name").value("Mama Fatma's Pot"))
            .andExpect(jsonPath("$[0].primaryCategory").value("SAVORY_HOME_FEASTS"))
            .andExpect(jsonPath("$[0].followerCount").value(480))
            .andExpect(jsonPath("$[0].rating").value(4.9))
    }
}
