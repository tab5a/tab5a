package com.tab5a.backend.menu.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.dto.CreateCategoryRequest
import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.MenuCategoryResponse
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.dto.ReplaceMenuItemOptionsRequest
import com.tab5a.backend.menu.dto.UpdateAvailabilityRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.dto.VendorOptionDto
import com.tab5a.backend.menu.dto.VendorOptionGroupDto
import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.service.ImageValidationService
import com.tab5a.backend.menu.service.VendorMenuService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doNothing
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant

@WebMvcTest(VendorMenuController::class)
@Import(SecurityConfig::class)
class VendorMenuControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var vendorMenuService: VendorMenuService

    @MockBean
    private lateinit var imageValidationService: ImageValidationService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    @Test
    fun `GET vendor menu items returns 200 with items for VENDOR`() {
        val now = Instant.now()
        val items = listOf(
            MenuItemResponse(
                id = 1L,
                name = "Stuffed Vine Leaves",
                description = "Herbed Egyptian spiced rice",
                price = BigDecimal("130.00"),
                category = "Single Portions",
                imageUrl = null,
thumbnailUrl = null,
                maxQuantityPerOrder = null,
                dailyBatchLimit = null,
                portionsOrderedToday = 0,
                remainingDailyPortions = null,
                batchStartTime = null,
                selloutTime = null,
                isManuallySoldOut = false,
                isSoldOut = false,
                isAvailable = true,
                version = 0L,
                createdAt = now,
                updatedAt = now
            )
        )
        `when`(vendorMenuService.getVendorMenu(7L)).thenReturn(items)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(get("/api/vendor/menu-items").with(authentication(auth)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].name").value("Stuffed Vine Leaves"))
            .andExpect(jsonPath("$[0].price").value(130.00))
            .andExpect(jsonPath("$[0].category").value("Single Portions"))
            .andExpect(jsonPath("$[0].isAvailable").value(true))
    }

    @Test
    fun `GET vendor menu items returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(get("/api/vendor/menu-items").with(authentication(auth)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `GET vendor menu items returns 401 when unauthenticated`() {
        mockMvc.perform(get("/api/vendor/menu-items"))
            .andExpect(status().isUnauthorized)
    }

    // menu-01 (TAB-111): controller tests for POST /api/vendor/menu-items
    @Test
    fun `POST vendor menu items returns 201 when VENDOR sends valid item`() {
        val now = Instant.now()
        val created = MenuItemResponse(
            id = 10L,
            name = "Authentic Egyptian Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("190.00"),
            category = "Trays & Feasts",
            imageUrl = null,
thumbnailUrl = null,
            maxQuantityPerOrder = null,
            dailyBatchLimit = null,
            portionsOrderedToday = 0,
            remainingDailyPortions = null,
            batchStartTime = null,
            selloutTime = null,
            isManuallySoldOut = false,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = now,
            updatedAt = now
        )
        val expectedRequest = CreateMenuItemRequest(
            name = "Authentic Egyptian Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("190.00"),
            category = "Trays & Feasts",
            isAvailable = true
        )
        `when`(vendorMenuService.createMenuItem(7L, expectedRequest))
            .thenReturn(created)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Authentic Egyptian Meat Tagine",
                      "description": "Slow-cooked Baladi beef",
                      "price": 190.00,
                      "category": "Trays & Feasts",
                      "isAvailable": true
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.name").value("Authentic Egyptian Meat Tagine"))
            .andExpect(jsonPath("$.price").value(190.00))
    }

    @Test
    fun `POST vendor menu items returns 400 when name is blank or price is invalid`() {
        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "",
                      "description": "Missing name and invalid price",
                      "price": 0,
                      "category": "Single Portions"
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `POST vendor menu items returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Koshary","price":80.00,"category":"Single Portions"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `POST vendor menu items returns 401 when unauthenticated`() {
        mockMvc.perform(
            post("/api/vendor/menu-items")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Koshary","price":80.00,"category":"Single Portions"}""")
        )
            .andExpect(status().isUnauthorized)
    }

    // menu-02 (TAB-115): controller tests for PUT /api/vendor/menu-items/{id}
    @Test
    fun `PUT vendor menu item returns 200 when VENDOR sends valid update`() {
        val now = Instant.now()
        val updated = MenuItemResponse(
            id = 10L,
            name = "Updated Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts",
            imageUrl = null,
thumbnailUrl = null,
            maxQuantityPerOrder = null,
            dailyBatchLimit = null,
            portionsOrderedToday = 0,
            remainingDailyPortions = null,
            batchStartTime = null,
            selloutTime = null,
            isManuallySoldOut = false,
            isSoldOut = false,
            isAvailable = true,
            version = 1L,
            createdAt = now,
            updatedAt = now
        )
        val expectedRequest = UpdateMenuItemRequest(
            name = "Updated Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts",
            isAvailable = true
        )
        `when`(vendorMenuService.updateMenuItem(7L, 10L, expectedRequest)).thenReturn(updated)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Updated Meat Tagine",
                      "description": "Slow-cooked Baladi beef",
                      "price": 210.00,
                      "category": "Trays & Feasts",
                      "isAvailable": true
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.name").value("Updated Meat Tagine"))
            .andExpect(jsonPath("$.price").value(210.00))
    }

    @Test
    fun `PUT vendor menu item returns 400 when name is blank or price is invalid`() {
        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"","price":0,"category":"Single Portions"}""")
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `PUT vendor menu item returns 404 when item is not found`() {
        val request = UpdateMenuItemRequest(
            name = "Updated Meat Tagine",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts"
        )
        `when`(vendorMenuService.updateMenuItem(7L, 999L, request))
            .thenThrow(ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/999")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Updated Meat Tagine","price":210.00,"category":"Trays & Feasts"}""")
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `PUT vendor menu item returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Updated","price":100.00,"category":"Single Portions"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `PUT vendor menu item returns 401 when unauthenticated`() {
        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Updated","price":100.00,"category":"Single Portions"}""")
        )
            .andExpect(status().isUnauthorized)
    }

    // menu-03 (TAB-119): controller tests for DELETE /api/vendor/menu-items/{id}
    @Test
    fun `DELETE vendor menu item returns 204 when VENDOR deletes own item`() {
        doNothing().`when`(vendorMenuService).deleteMenuItem(7L, 10L)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(delete("/api/vendor/menu-items/10").with(authentication(auth)))
            .andExpect(status().isNoContent)
    }

    @Test
    fun `DELETE vendor menu item returns 404 when item is not found`() {
        doThrow(ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found"))
            .`when`(vendorMenuService).deleteMenuItem(7L, 999L)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(delete("/api/vendor/menu-items/999").with(authentication(auth)))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `DELETE vendor menu item returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(delete("/api/vendor/menu-items/10").with(authentication(auth)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `DELETE vendor menu item returns 401 when unauthenticated`() {
        mockMvc.perform(delete("/api/vendor/menu-items/10"))
            .andExpect(status().isUnauthorized)
    }

    // menu-04 (TAB-121): controller tests for PATCH /api/vendor/menu-items/{id}/availability
    @Test
    fun `PATCH vendor menu item availability returns 200 for VENDOR`() {
        val now = Instant.now()
        val updated = MenuItemResponse(
            id = 10L,
            name = "Alexandrian Liver",
            description = "Family tray",
            price = BigDecimal("150.00"),
            category = "Trays & Feasts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            dailyBatchLimit = null,
            portionsOrderedToday = 0,
            remainingDailyPortions = null,
            batchStartTime = null,
            selloutTime = null,
            isManuallySoldOut = false,
            isSoldOut = true,
            isAvailable = false,
            version = 1L,
            createdAt = now,
            updatedAt = now
        )
        `when`(vendorMenuService.updateAvailability(7L, 10L, UpdateAvailabilityRequest(isAvailable = false)))
            .thenReturn(updated)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            patch("/api/vendor/menu-items/10/availability")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isAvailable":false}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.isAvailable").value(false))
            .andExpect(jsonPath("$.isSoldOut").value(true))
    }

    @Test
    fun `PATCH vendor menu item availability returns 404 when item not found`() {
        `when`(vendorMenuService.updateAvailability(7L, 999L, UpdateAvailabilityRequest(isAvailable = false)))
            .thenThrow(ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            patch("/api/vendor/menu-items/999/availability")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isAvailable":false}""")
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `PATCH vendor menu item availability returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(
            patch("/api/vendor/menu-items/10/availability")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isAvailable":false}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `PATCH vendor menu item availability returns 401 when unauthenticated`() {
        mockMvc.perform(
            patch("/api/vendor/menu-items/10/availability")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isAvailable":false}""")
        )
            .andExpect(status().isUnauthorized)
    }

    // menu-06 (TAB-144): controller tests for allergen tags on create and update
    @Test
    fun `POST vendor menu items returns allergens in response`() {
        val now = Instant.now()
        val created = MenuItemResponse(
            id = 30L,
            name = "Om Ali",
            description = "Dessert",
            price = BigDecimal("75.00"),
            category = "Desserts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            dailyBatchLimit = null,
            portionsOrderedToday = 0,
            remainingDailyPortions = null,
            batchStartTime = null,
            selloutTime = null,
            isManuallySoldOut = false,
            isSoldOut = false,
            isAvailable = true,
            allergens = setOf(AllergenTag.DAIRY, AllergenTag.NUTS),
            version = 0L,
            createdAt = now,
            updatedAt = now
        )
        val expectedRequest = CreateMenuItemRequest(
            name = "Om Ali",
            description = "Dessert",
            price = BigDecimal("75.00"),
            category = "Desserts",
            allergens = setOf(AllergenTag.DAIRY, AllergenTag.NUTS)
        )
        `when`(vendorMenuService.createMenuItem(7L, expectedRequest)).thenReturn(created)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Om Ali",
                      "description": "Dessert",
                      "price": 75.00,
                      "category": "Desserts",
                      "allergens": ["DAIRY", "NUTS"]
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.allergens.length()").value(2))
    }

    // menu-05 (TAB-142): controller tests for vendor categories
    @Test
    fun `GET vendor categories returns 200 for VENDOR`() {
        `when`(vendorMenuService.getVendorCategories(7L))
            .thenReturn(listOf("Single Portions", "Trays & Feasts", "Sandwiches"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(get("/api/vendor/categories").with(authentication(auth)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[2]").value("Sandwiches"))
    }

    @Test
    fun `POST vendor categories returns 201 when VENDOR creates category`() {
        `when`(vendorMenuService.createCategory(7L, CreateCategoryRequest(name = "Sandwiches")))
            .thenReturn(MenuCategoryResponse(id = 4L, name = "Sandwiches"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/categories")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Sandwiches"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(4))
            .andExpect(jsonPath("$.name").value("Sandwiches"))
    }

    @Test
    fun `POST vendor categories returns 400 when name is blank`() {
        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/categories")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":""}""")
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `POST vendor categories returns 403 for CUSTOMER`() {
        val principal = AuthenticatedUser(uid = "uid-cust", email = "cust@test.com", userId = 8L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(
            post("/api/vendor/categories")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Sandwiches"}""")
        )
            .andExpect(status().isForbidden)
    }

    // menu-07 (TAB-128): controller tests for 403 when vendor does not own menu item
    @Test
    fun `PUT vendor menu item returns 403 when vendor does not own item`() {
        val request = UpdateMenuItemRequest(
            name = "Updated Meat Tagine",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts"
        )
        `when`(vendorMenuService.updateMenuItem(7L, 99L, request))
            .thenThrow(ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/99")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Updated Meat Tagine","price":210.00,"category":"Trays & Feasts"}""")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `DELETE vendor menu item returns 403 when vendor does not own item`() {
        doThrow(ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item"))
            .`when`(vendorMenuService).deleteMenuItem(7L, 99L)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(delete("/api/vendor/menu-items/99").with(authentication(auth)))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `PATCH vendor menu item availability returns 403 when vendor does not own item`() {
        val request = UpdateAvailabilityRequest(isAvailable = false)
        `when`(vendorMenuService.updateAvailability(7L, 99L, request))
            .thenThrow(ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            patch("/api/vendor/menu-items/99/availability")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isAvailable":false}""")
        )
            .andExpect(status().isForbidden)
    }

    // menu-09 (TAB-133): controller test for 409 Conflict on stale version edit
    @Test
    fun `PUT vendor menu item returns 409 when item was modified concurrently`() {
        val request = UpdateMenuItemRequest(
            name = "Updated Meat Tagine",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts",
            version = 1L
        )
        `when`(vendorMenuService.updateMenuItem(7L, 10L, request))
            .thenThrow(ResponseStatusException(HttpStatus.CONFLICT, "Menu item was modified elsewhere, please reload"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Updated Meat Tagine","price":210.00,"category":"Trays & Feasts","version":1}""")
        )
            .andExpect(status().isConflict)
    }

    // menu-08 (TAB-130): controller test for 403 when vendor is not approved
    @Test
    fun `POST vendor menu items returns 403 when vendor is not approved`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            category = "Single Portions"
        )
        `when`(vendorMenuService.createMenuItem(7L, request))
            .thenThrow(ResponseStatusException(HttpStatus.FORBIDDEN, "Your vendor application is pending approval"))

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Koshary","price":80.00,"category":"Single Portions"}""")
        )
            .andExpect(status().isForbidden)
    }

    // menu-12 (TAB-284): controller tests for vendor option groups
    @Test
    fun `GET vendor menu item options returns ordered groups`() {
        val groups = listOf(
            VendorOptionGroupDto(
                id = 1L,
                name = "Size",
                isRequired = true,
                minSelect = 1,
                maxSelect = 1,
                options = listOf(VendorOptionDto(id = 10L, name = "Large", extraPrice = BigDecimal("40.00")))
            )
        )
        `when`(vendorMenuService.getMenuItemOptions(7L, 10L)).thenReturn(groups)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(get("/api/vendor/menu-items/10/options").with(authentication(auth)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].name").value("Size"))
            .andExpect(jsonPath("$[0].options[0].name").value("Large"))
    }

    @Test
    fun `PUT vendor menu item options replaces groups and returns 200`() {
        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Size",
                    isRequired = true,
                    minSelect = 1,
                    maxSelect = 1,
                    options = listOf(VendorOptionDto(name = "Large", extraPrice = BigDecimal("40.00")))
                )
            )
        )
        val saved = listOf(
            VendorOptionGroupDto(
                id = 2L,
                name = "Size",
                isRequired = true,
                minSelect = 1,
                maxSelect = 1,
                options = listOf(VendorOptionDto(id = 20L, name = "Large", extraPrice = BigDecimal("40.00")))
            )
        )
        `when`(vendorMenuService.replaceMenuItemOptions(7L, 10L, request)).thenReturn(saved)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10/options")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"groups":[{"name":"Size","isRequired":true,"minSelect":1,"maxSelect":1,"options":[{"name":"Large","extraPrice":40.00}]}]}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(2))
            .andExpect(jsonPath("$[0].options[0].id").value(20))
    }

    // menu-11 (TAB-330): controller tests for dish offer price & end time
    @Test
    fun `POST vendor menu items accepts offerPrice and offerEndsAt`() {
        val endsAt = Instant.parse("2026-12-20T18:00:00Z")
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("60.00"),
            offerEndsAt = endsAt,
            category = "Single Portions"
        )
        val response = MenuItemResponse(
            id = 51L,
            name = "Koshary",
            description = "",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("60.00"),
            offerEndsAt = endsAt,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            dailyBatchLimit = null,
            portionsOrderedToday = 0,
            remainingDailyPortions = null,
            batchStartTime = null,
            selloutTime = null,
            isManuallySoldOut = false,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = Instant.now(),
            updatedAt = Instant.now()
        )
        `when`(vendorMenuService.createMenuItem(7L, request)).thenReturn(response)

        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            post("/api/vendor/menu-items")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Koshary","price":80.00,"offerPrice":60.00,"offerEndsAt":"2026-12-20T18:00:00Z","category":"Single Portions"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.offerPrice").value(60.00))
            .andExpect(jsonPath("$.offerEndsAt").value("2026-12-20T18:00:00Z"))
    }

    @Test
    fun `PUT vendor menu item returns 400 when offerPrice is zero`() {
        val principal = AuthenticatedUser(uid = "uid-vendor", email = "vendor@test.com", userId = 7L, role = Role.VENDOR)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_VENDOR"))
        )

        mockMvc.perform(
            put("/api/vendor/menu-items/10")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Koshary","price":80.00,"offerPrice":0,"category":"Single Portions"}""")
        )
            .andExpect(status().isBadRequest)
    }
}
