package com.tab5a.backend.menu.service

import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import org.mockito.ArgumentMatchers.anyLong
import com.tab5a.backend.menu.dto.CreateCategoryRequest
import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.ReplaceMenuItemOptionsRequest
import com.tab5a.backend.menu.dto.UpdateAvailabilityRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.dto.VendorOptionDto
import com.tab5a.backend.menu.dto.VendorOptionGroupDto
import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.model.MenuCategory
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Optional

class VendorMenuServiceTest {

    private val menuItemRepository: MenuItemRepository = mock(MenuItemRepository::class.java)
    private val menuCategoryRepository: MenuCategoryRepository = mock(MenuCategoryRepository::class.java)
    private val menuItemOptionGroupRepository: MenuItemOptionGroupRepository = mock(MenuItemOptionGroupRepository::class.java)
    private val menuItemOptionRepository: MenuItemOptionRepository = mock(MenuItemOptionRepository::class.java)
    private val vendorApplicationRepository: VendorApplicationRepository = mock(VendorApplicationRepository::class.java)
    private val imageStorageService: ImageStorageService = mock(ImageStorageService::class.java)
    private val imageProcessingService: ImageProcessingService = mock(ImageProcessingService::class.java)
    private val dailyBatchService: DailyBatchService = mock(DailyBatchService::class.java)
    private val vendorMenuService = VendorMenuService(
        menuItemRepository = menuItemRepository,
        menuCategoryRepository = menuCategoryRepository,
        menuItemOptionGroupRepository = menuItemOptionGroupRepository,
        menuItemOptionRepository = menuItemOptionRepository,
        vendorApplicationRepository = vendorApplicationRepository,
        imageStorageService = imageStorageService,
        imageProcessingService = imageProcessingService,
        dailyBatchService = dailyBatchService
    )

    @BeforeEach
    fun setUpApprovedVendors() {
        // update / delete load the dish with a row lock; answer it like the plain lookup each test stubs
        `when`(menuItemRepository.findActiveByIdForUpdate(anyLong())).thenAnswer {
            menuItemRepository.findByIdAndDeletedAtIsNull(it.getArgument(0))
        }
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(5L, VendorApplicationStatus.APPROVED))
            .thenReturn(true)
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(99L, VendorApplicationStatus.APPROVED))
            .thenReturn(true)
    }

    @Test
    fun `getVendorMenu returns mapped non-deleted items for vendor`() {
        val item = MenuItem(
            id = 10L,
            vendorId = 5L,
            name = "Authentic Egyptian Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("190.00"),
            category = "Trays & Feasts",
            isAvailable = true
        )
        `when`(menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(5L))
            .thenReturn(listOf(item))

        val result = vendorMenuService.getVendorMenu(5L)

        assertEquals(1, result.size)
        assertEquals(10L, result[0].id)
        assertEquals("Authentic Egyptian Meat Tagine", result[0].name)
        assertEquals(BigDecimal("190.00"), result[0].price)
        assertEquals("Trays & Feasts", result[0].category)
        assertTrue(result[0].isAvailable)
        verify(menuItemRepository).findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(5L)
    }

    @Test
    fun `getVendorMenu returns empty list when vendor has no items`() {
        `when`(menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(99L))
            .thenReturn(emptyList())

        val result = vendorMenuService.getVendorMenu(99L)

        assertTrue(result.isEmpty())
    }

    // menu-01 (TAB-111): service tests for adding a menu item
    @Test
    fun `createMenuItem saves item for vendor and returns response`() {
        val request = CreateMenuItemRequest(
            name = "Stuffed Vine Leaves",
            description = "Herbed Egyptian spiced rice",
            price = BigDecimal("130.00"),
            category = "Single Portions",
            imageKey = "dishes/vine-leaves.jpg",
            maxQuantityPerOrder = 5,
            isAvailable = true
        )
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { invocation ->
            val saved = invocation.getArgument<MenuItem>(0)
            MenuItem(
                id = 42L,
                vendorId = saved.vendorId,
                name = saved.name,
                description = saved.description,
                price = saved.price,
                category = saved.category,
                imageKey = saved.imageKey,
                maxQuantityPerOrder = saved.maxQuantityPerOrder,
                isSoldOut = saved.isSoldOut,
                isAvailable = saved.isAvailable
            )
        }

        val result = vendorMenuService.createMenuItem(5L, request)

        assertEquals(42L, result.id)
        assertEquals("Stuffed Vine Leaves", result.name)
        assertEquals(BigDecimal("130.00"), result.price)
        assertEquals("Single Portions", result.category)
        assertNull(result.imageUrl)
        assertNull(result.thumbnailUrl)
        assertEquals(5, result.maxQuantityPerOrder)
        assertTrue(result.isAvailable)
        verify(menuItemRepository).save(any(MenuItem::class.java))
    }

    @Test
    fun `createMenuItem rejects blank name`() {
        val request = CreateMenuItemRequest(
            name = "   ",
            description = "Desc",
            price = BigDecimal("50.00"),
            category = "Single Portions"
        )

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }
    }

    @Test
    fun `createMenuItem rejects non-positive price`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            description = "Classic bowl",
            price = BigDecimal.ZERO,
            category = "Single Portions"
        )

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }
    }

    // menu-02 (TAB-115): service tests for editing a menu item
    @Test
    fun `updateMenuItem updates item fields and returns response`() {
        val existing = MenuItem(
            id = 15L,
            vendorId = 5L,
            name = "Old Name",
            description = "Old desc",
            price = BigDecimal("100.00"),
            category = "Single Portions",
            isAvailable = true
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(15L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        val request = UpdateMenuItemRequest(
            name = "New Tagine",
            description = "Updated description",
            price = BigDecimal("210.00"),
            category = "Trays & Feasts",
            isAvailable = true
        )

        val result = vendorMenuService.updateMenuItem(5L, 15L, request)

        assertEquals(15L, result.id)
        assertEquals("New Tagine", result.name)
        assertEquals("Updated description", result.description)
        assertEquals(BigDecimal("210.00"), result.price)
        assertEquals("Trays & Feasts", result.category)
        verify(menuItemRepository).save(existing)
    }

    @Test
    fun `updateMenuItem throws 404 when item not found`() {
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty())

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(
                5L,
                999L,
                UpdateMenuItemRequest(name = "Tagine", price = BigDecimal("150.00"), category = "Single Portions")
            )
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `updateMenuItem throws 403 when item belongs to another vendor`() {
        val otherVendorItem = MenuItem(
            id = 15L,
            vendorId = 99L,
            name = "Other Dish",
            price = BigDecimal("100.00")
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(15L)).thenReturn(Optional.of(otherVendorItem))

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(
                5L,
                15L,
                UpdateMenuItemRequest(name = "Hack", price = BigDecimal("10.00"), category = "Single Portions")
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    @Test
    fun `updateMenuItem rejects blank name or non-positive price`() {
        val existing = MenuItem(id = 15L, vendorId = 5L, name = "Dish", price = BigDecimal("100.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(15L)).thenReturn(Optional.of(existing))

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(
                5L,
                15L,
                UpdateMenuItemRequest(name = "  ", price = BigDecimal("100.00"), category = "Single Portions")
            )
        }
        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(
                5L,
                15L,
                UpdateMenuItemRequest(name = "Dish", price = BigDecimal.ZERO, category = "Single Portions")
            )
        }
    }

    // menu-03 (TAB-119): service tests for soft-deleting a menu item
    @Test
    fun `deleteMenuItem sets deletedAt for vendor-owned item`() {
        val existing = MenuItem(
            id = 20L,
            vendorId = 5L,
            name = "Molokhia",
            price = BigDecimal("175.00"),
            category = "Single Portions"
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(20L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        vendorMenuService.deleteMenuItem(5L, 20L)

        assertNotNull(existing.deletedAt)
        assertTrue(existing.isDeleted)
        verify(menuItemRepository).save(existing)
    }

    @Test
    fun `deleteMenuItem throws 404 when item not found`() {
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty())

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.deleteMenuItem(5L, 999L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `deleteMenuItem throws 403 when item belongs to another vendor`() {
        val otherItem = MenuItem(
            id = 20L,
            vendorId = 99L,
            name = "Other Dish",
            price = BigDecimal("100.00")
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(20L)).thenReturn(Optional.of(otherItem))

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.deleteMenuItem(5L, 20L)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    // menu-04 (TAB-121): service tests for toggling item availability / sold out
    @Test
    fun `updateAvailability marks item sold out when isAvailable is false`() {
        val existing = MenuItem(
            id = 25L,
            vendorId = 5L,
            name = "Alexandrian Liver",
            price = BigDecimal("150.00"),
            isSoldOut = false,
            isAvailable = true
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(25L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        val result = vendorMenuService.updateAvailability(5L, 25L, UpdateAvailabilityRequest(isAvailable = false))

        assertFalse(result.isAvailable)
        assertTrue(result.isSoldOut)
        verify(menuItemRepository).save(existing)
    }

    @Test
    fun `updateAvailability marks item available when isAvailable is true`() {
        val existing = MenuItem(
            id = 25L,
            vendorId = 5L,
            name = "Alexandrian Liver",
            price = BigDecimal("150.00"),
            isSoldOut = true,
            isAvailable = false
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(25L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        val result = vendorMenuService.updateAvailability(5L, 25L, UpdateAvailabilityRequest(isAvailable = true))

        assertTrue(result.isAvailable)
        assertFalse(result.isSoldOut)
        verify(menuItemRepository).save(existing)
    }

    @Test
    fun `updateAvailability throws 404 when item not found`() {
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty())

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateAvailability(5L, 999L, UpdateAvailabilityRequest(isAvailable = false))
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `updateAvailability throws 403 when item belongs to another vendor`() {
        val otherItem = MenuItem(
            id = 25L,
            vendorId = 99L,
            name = "Other Dish",
            price = BigDecimal("100.00")
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(25L)).thenReturn(Optional.of(otherItem))

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateAvailability(5L, 25L, UpdateAvailabilityRequest(isAvailable = false))
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    // menu-06 (TAB-144): service tests for allergen tags on menu items
    @Test
    fun `createMenuItem persists allergen tags and returns them`() {
        val request = CreateMenuItemRequest(
            name = "Baladi Cream Om Ali",
            description = "With nuts and dairy",
            price = BigDecimal("75.00"),
            category = "Desserts",
            allergens = setOf(AllergenTag.DAIRY, AllergenTag.NUTS, AllergenTag.GLUTEN)
        )
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { invocation ->
            val saved = invocation.getArgument<MenuItem>(0)
            MenuItem(
                id = 30L,
                vendorId = saved.vendorId,
                name = saved.name,
                description = saved.description,
                price = saved.price,
                category = saved.category,
                allergens = saved.allergens
            )
        }

        val result = vendorMenuService.createMenuItem(5L, request)

        assertEquals(setOf(AllergenTag.DAIRY, AllergenTag.NUTS, AllergenTag.GLUTEN), result.allergens)
    }

    @Test
    fun `updateMenuItem replaces allergen tags`() {
        val existing = MenuItem(
            id = 30L,
            vendorId = 5L,
            name = "Om Ali",
            price = BigDecimal("75.00"),
            category = "Desserts",
            allergens = mutableSetOf(AllergenTag.DAIRY, AllergenTag.NUTS)
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(30L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        val request = UpdateMenuItemRequest(
            name = "Om Ali",
            price = BigDecimal("75.00"),
            category = "Desserts",
            allergens = setOf(AllergenTag.DAIRY, AllergenTag.SESAME)
        )

        val result = vendorMenuService.updateMenuItem(5L, 30L, request)

        assertEquals(setOf(AllergenTag.DAIRY, AllergenTag.SESAME), result.allergens)
    }

    // menu-05 (TAB-142): service tests for vendor categories and category validation
    @Test
    fun `getVendorCategories returns default and custom categories`() {
        `when`(menuCategoryRepository.findAllByVendorIdOrderByNameAsc(5L)).thenReturn(
            listOf(MenuCategory(id = 1L, vendorId = 5L, name = "Sandwiches"))
        )

        val result = vendorMenuService.getVendorCategories(5L)

        assertTrue(result.contains("Single Portions"))
        assertTrue(result.contains("Trays & Feasts"))
        assertTrue(result.contains("Desserts"))
        assertTrue(result.contains("Sandwiches"))
    }

    @Test
    fun `createCategory saves new custom category for vendor`() {
        `when`(menuCategoryRepository.existsByVendorIdAndNameIgnoreCase(5L, "Burgers")).thenReturn(false)
        `when`(menuCategoryRepository.save(any(MenuCategory::class.java))).thenAnswer { invocation ->
            val saved = invocation.getArgument<MenuCategory>(0)
            MenuCategory(id = 10L, vendorId = saved.vendorId, name = saved.name)
        }

        val result = vendorMenuService.createCategory(5L, CreateCategoryRequest(name = "Burgers"))

        assertEquals(10L, result.id)
        assertEquals("Burgers", result.name)
    }

    @Test
    fun `createCategory rejects blank name with 400`() {
        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createCategory(5L, CreateCategoryRequest(name = "   "))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `createCategory rejects duplicate category with 409`() {
        `when`(menuCategoryRepository.existsByVendorIdAndNameIgnoreCase(5L, "Sandwiches")).thenReturn(true)

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createCategory(5L, CreateCategoryRequest(name = "Sandwiches"))
        }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
    }

    @Test
    fun `createMenuItem rejects blank category`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            category = "   "
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    // menu-07 (TAB-128): owner-only menu changes on batch category assignment
    @Test
    fun `createCategory throws 403 when itemIds includes another vendor item`() {
        `when`(menuCategoryRepository.existsByVendorIdAndNameIgnoreCase(5L, "Specials")).thenReturn(false)
        `when`(menuItemRepository.findAllById(listOf(20L))).thenReturn(
            listOf(MenuItem(id = 20L, vendorId = 99L, name = "Other Vendor Dish", price = BigDecimal("120.00")))
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createCategory(5L, CreateCategoryRequest(name = "Specials", itemIds = listOf(20L)))
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(menuCategoryRepository, org.mockito.Mockito.never()).save(any())
    }

    // menu-09 (TAB-133): detect conflicting edits via @Version
    @Test
    fun `updateMenuItem throws 409 when request version does not match item version`() {
        val existing = MenuItem(
            id = 15L,
            vendorId = 5L,
            name = "Old Name",
            price = BigDecimal("100.00"),
            version = 3L
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(15L)).thenReturn(Optional.of(existing))

        val request = UpdateMenuItemRequest(
            name = "Stale Edit",
            price = BigDecimal("120.00"),
            category = "Single Portions",
            version = 1L
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(5L, 15L, request)
        }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(menuItemRepository, org.mockito.Mockito.never()).save(any())
    }

    // menu-08 (TAB-130): approved vendors only
    @Test
    fun `createMenuItem throws 403 when vendor application is PENDING`() {
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(77L, VendorApplicationStatus.APPROVED))
            .thenReturn(false)
        `when`(vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(77L))
            .thenReturn(
                VendorApplication(
                    id = 1L,
                    userId = 77L,
                    kitchenName = "Pending Kitchen",
                    phoneNumber = "01000000000",
                    neighborhoodArea = "Smouha",
                    exactAddress = "12 St",
                    primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
                    status = VendorApplicationStatus.PENDING
                )
            )

        val request = CreateMenuItemRequest(name = "Koshary", price = BigDecimal("80.00"))
        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(77L, request)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        assertEquals("Your vendor application is pending approval", ex.reason)
        verify(menuItemRepository, org.mockito.Mockito.never()).save(any())
    }

    @Test
    fun `updateMenuItem throws 403 when vendor application is REJECTED`() {
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(78L, VendorApplicationStatus.APPROVED))
            .thenReturn(false)
        `when`(vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(78L))
            .thenReturn(
                VendorApplication(
                    id = 2L,
                    userId = 78L,
                    kitchenName = "Rejected Kitchen",
                    phoneNumber = "01000000000",
                    neighborhoodArea = "Smouha",
                    exactAddress = "12 St",
                    primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
                    status = VendorApplicationStatus.REJECTED
                )
            )

        val request = UpdateMenuItemRequest(name = "Koshary", price = BigDecimal("80.00"))
        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.updateMenuItem(78L, 10L, request)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        assertEquals("Your vendor application was rejected", ex.reason)
    }

    @Test
    fun `getVendorMenu throws 403 when vendor has no approved application`() {
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(79L, VendorApplicationStatus.APPROVED))
            .thenReturn(false)
        `when`(vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(79L))
            .thenReturn(null)

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.getVendorMenu(79L)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        assertEquals("Only approved vendors can manage menu items", ex.reason)
    }

    // menu-12 (TAB-284): option groups & options tests
    @Test
    fun `getMenuItemOptions returns ordered groups and options for owner`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        val group = MenuItemOptionGroup(
            id = 100L,
            menuItemId = 10L,
            name = "Size",
            isRequired = true,
            minSelect = 1,
            maxSelect = 1,
            sortOrder = 0
        )
        val option = MenuItemOption(
            id = 200L,
            groupId = 100L,
            name = "Large",
            extraPrice = BigDecimal("40.00"),
            sortOrder = 0
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))
        `when`(menuItemOptionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(10L)))
            .thenReturn(listOf(group))
        `when`(menuItemOptionRepository.findAllByGroupIdInOrderBySortOrderAscIdAsc(listOf(100L)))
            .thenReturn(listOf(option))

        val result = vendorMenuService.getMenuItemOptions(5L, 10L)

        assertEquals(1, result.size)
        assertEquals("Size", result[0].name)
        assertTrue(result[0].isRequired)
        assertEquals(1, result[0].options.size)
        assertEquals("Large", result[0].options[0].name)
        assertEquals(BigDecimal("40.00"), result[0].options[0].extraPrice)
    }

    @Test
    fun `getMenuItemOptions throws 403 for non-owner`() {
        val item = MenuItem(id = 10L, vendorId = 99L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.getMenuItemOptions(5L, 10L)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    @Test
    fun `getMenuItemOptions throws 404 for unknown or deleted dish`() {
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty())

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.getMenuItemOptions(5L, 999L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions removes old groups and saves new groups in order`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        val oldGroup = MenuItemOptionGroup(id = 1L, menuItemId = 10L, name = "Old", isRequired = false, minSelect = 0, maxSelect = 1)
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))
        `when`(menuItemOptionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(10L)))
            .thenReturn(listOf(oldGroup))
        `when`(menuItemOptionGroupRepository.save(any(MenuItemOptionGroup::class.java))).thenAnswer { invocation ->
            val g = invocation.getArgument<MenuItemOptionGroup>(0)
            MenuItemOptionGroup(
                id = 50L,
                menuItemId = g.menuItemId,
                name = g.name,
                isRequired = g.isRequired,
                minSelect = g.minSelect,
                maxSelect = g.maxSelect,
                sortOrder = g.sortOrder
            )
        }
        `when`(menuItemOptionRepository.saveAll(any<List<MenuItemOption>>())).thenAnswer { invocation ->
            val list = invocation.getArgument<List<MenuItemOption>>(0)
            list.mapIndexed { idx, o ->
                MenuItemOption(id = 60L + idx, groupId = o.groupId, name = o.name, extraPrice = o.extraPrice, sortOrder = o.sortOrder)
            }
        }

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Size",
                    isRequired = true,
                    minSelect = 1,
                    maxSelect = 1,
                    options = listOf(
                        VendorOptionDto(name = "Regular", extraPrice = BigDecimal.ZERO),
                        VendorOptionDto(name = "Large", extraPrice = BigDecimal("35.00"))
                    )
                )
            )
        )

        val result = vendorMenuService.replaceMenuItemOptions(5L, 10L, request)

        verify(menuItemOptionRepository).deleteAllByGroupIdIn(listOf(1L))
        verify(menuItemOptionGroupRepository).deleteAllByMenuItemId(10L)
        assertEquals(1, result.size)
        assertEquals("Size", result[0].name)
        assertEquals(2, result[0].options.size)
        assertEquals("Large", result[0].options[1].name)
    }

    @Test
    fun `replaceMenuItemOptions rejects blank group name`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "   ",
                    isRequired = false,
                    minSelect = 0,
                    maxSelect = 1,
                    options = listOf(VendorOptionDto(name = "Extra sauce", extraPrice = BigDecimal.ZERO))
                )
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions rejects group with no options`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(name = "Extras", isRequired = false, minSelect = 0, maxSelect = 1, options = emptyList())
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions rejects minSelect greater than maxSelect`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Extras",
                    isRequired = false,
                    minSelect = 2,
                    maxSelect = 1,
                    options = listOf(
                        VendorOptionDto(name = "A", extraPrice = BigDecimal.ZERO),
                        VendorOptionDto(name = "B", extraPrice = BigDecimal("5.00"))
                    )
                )
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions rejects required group with minSelect less than 1`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Size",
                    isRequired = true,
                    minSelect = 0,
                    maxSelect = 1,
                    options = listOf(VendorOptionDto(name = "Regular", extraPrice = BigDecimal.ZERO))
                )
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions rejects maxSelect greater than number of options`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Extras",
                    isRequired = false,
                    minSelect = 0,
                    maxSelect = 2,
                    options = listOf(VendorOptionDto(name = "Rice", extraPrice = BigDecimal("10.00")))
                )
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `replaceMenuItemOptions rejects negative extraPrice`() {
        val item = MenuItem(id = 10L, vendorId = 5L, name = "Tagine", price = BigDecimal("190.00"))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))

        val request = ReplaceMenuItemOptionsRequest(
            groups = listOf(
                VendorOptionGroupDto(
                    name = "Extras",
                    isRequired = false,
                    minSelect = 0,
                    maxSelect = 1,
                    options = listOf(VendorOptionDto(name = "Rice", extraPrice = BigDecimal("-5.00")))
                )
            )
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.replaceMenuItemOptions(5L, 10L, request)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    // menu-11 (TAB-330): offer price & end time tests
    @Test
    fun `createMenuItem saves valid offerPrice and future offerEndsAt`() {
        val endsAt = Instant.now().plus(2, ChronoUnit.HOURS)
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { invocation ->
            val saved = invocation.getArgument<MenuItem>(0)
            MenuItem(
                id = 51L,
                vendorId = saved.vendorId,
                name = saved.name,
                description = saved.description,
                price = saved.price,
                offerPrice = saved.offerPrice,
                offerEndsAt = saved.offerEndsAt,
                category = saved.category
            )
        }

        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("60.00"),
            offerEndsAt = endsAt
        )
        val result = vendorMenuService.createMenuItem(5L, request)

        assertEquals(BigDecimal("60.00"), result.offerPrice)
        assertEquals(endsAt, result.offerEndsAt)
    }

    @Test
    fun `createMenuItem rejects offerPrice not lower than regular price`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("80.00")
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertEquals("Offer price must be lower than regular price", ex.reason)
    }

    @Test
    fun `createMenuItem rejects offerEndsAt in the past`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("60.00"),
            offerEndsAt = Instant.now().minus(1, ChronoUnit.HOURS)
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertEquals("Offer end time must be in the future", ex.reason)
    }

    @Test
    fun `createMenuItem rejects offerEndsAt without offerPrice`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = null,
            offerEndsAt = Instant.now().plus(2, ChronoUnit.HOURS)
        )

        val ex = assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertEquals("Offer end time requires an offer price", ex.reason)
    }

    @Test
    fun `updateMenuItem clears offer when offerPrice and offerEndsAt are null`() {
        val existing = MenuItem(
            id = 52L,
            vendorId = 5L,
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = BigDecimal("60.00"),
            offerEndsAt = Instant.now().plus(3, ChronoUnit.HOURS),
            category = "Single Portions"
        )
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(52L)).thenReturn(Optional.of(existing))
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { it.getArgument<MenuItem>(0) }

        val request = UpdateMenuItemRequest(
            name = "Koshary",
            price = BigDecimal("80.00"),
            offerPrice = null,
            offerEndsAt = null,
            category = "Single Portions"
        )
        val result = vendorMenuService.updateMenuItem(5L, 52L, request)

        assertNull(result.offerPrice)
        assertNull(result.offerEndsAt)
    }
}
