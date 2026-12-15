package com.tab5a.mobile.feature.menu

import com.tab5a.mobile.core.network.CreateMenuItemRequestDto
import com.tab5a.mobile.core.network.MenuCategoryResponseDto
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.UpdateMenuItemRequestDto
import com.tab5a.mobile.core.network.VendorOptionDto
import com.tab5a.mobile.core.network.VendorOptionGroupDto
import com.tab5a.mobile.data.repository.VendorMenuRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import com.tab5a.mobile.core.network.ImageValidationResponseDto

@OptIn(ExperimentalCoroutinesApi::class)
class VendorMenuViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorMenuRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        coEvery { repository.getCategories() } returns listOf("Single Portions", "Trays & Feasts", "Desserts")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load populates menu items`() = runTest {
        val sampleItems = listOf(
            MenuItemDto(
                id = 1L,
                name = "Molokhia with Roasted Chicken",
                description = "With garlic ta'leya",
                price = 175.0,
                category = "Single Portions",
                imageUrl = null,
                thumbnailUrl = null,
                maxQuantityPerOrder = null,
                isSoldOut = false,
                isAvailable = true,
                version = 0L,
                createdAt = "2026-11-29T10:00:00Z",
                updatedAt = "2026-11-29T10:00:00Z"
            )
        )
        coEvery { repository.getMenuItems() } returns sampleItems

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(1, state.items.size)
        assertEquals("Molokhia with Roasted Chicken", state.items[0].name)
    }

    @Test
    fun `loadMenu with isRefresh fetches latest items from server`() = runTest {
        val initial = emptyList<MenuItemDto>()
        val updated = listOf(
            MenuItemDto(
                id = 2L,
                name = "Family Weekend Feast",
                description = "Serves 5-6",
                price = 480.0,
                category = "Trays & Feasts",
                imageUrl = null,
                thumbnailUrl = null,
                maxQuantityPerOrder = 2,
                isSoldOut = false,
                isAvailable = true,
                version = 0L,
                createdAt = "2026-11-29T11:00:00Z",
                updatedAt = "2026-11-29T11:00:00Z"
            )
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(initial, updated)

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.items.size)

        viewModel.loadMenu(isRefresh = true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertEquals(1, state.items.size)
        assertEquals("Family Weekend Feast", state.items[0].name)
        coVerify(exactly = 2) { repository.getMenuItems() }
    }

    @Test
    fun `loadMenu sets errorMessage when repository fails`() = runTest {
        coEvery { repository.getMenuItems() } throws RuntimeException("Network error")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Network error", state.errorMessage)
    }

    // menu-01 (TAB-138): tests for adding a dish and reloading menu
    @Test
    fun `createMenuItem rejects blank name without calling repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "   ",
            description = "Desc",
            priceText = "120",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem rejects non-positive price without calling repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Koshary",
            description = "Classic",
            priceText = "0",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem posts item, reloads list, and calls onSuccess`() = runTest {
        val created = MenuItemDto(
            id = 5L,
            name = "Stuffed Vine Leaves",
            description = "Herbed rice",
            price = 130.0,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Stuffed Vine Leaves",
            description = "Herbed rice",
            priceText = "130",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.formErrorMessage)
        assertEquals(1, viewModel.uiState.value.items.size)
        coVerify(exactly = 1) {
            repository.createMenuItem(
                CreateMenuItemRequestDto(
                    name = "Stuffed Vine Leaves",
                    description = "Herbed rice",
                    price = 130.0,
                    category = "Single Portions",
                    isAvailable = true
                )
            )
        }
        coVerify(exactly = 2) { repository.getMenuItems() }
    }

    @Test
    fun `createMenuItem sets formErrorMessage when repository throws`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.createMenuItem(any()) } throws RuntimeException("Server error")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Server error", viewModel.uiState.value.formErrorMessage)
    }

    // menu-02 (TAB-139): tests for editing a dish and reloading menu
    @Test
    fun `updateMenuItem rejects blank name without calling repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 5L,
            name = "  ",
            description = "Desc",
            priceText = "150",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.updateMenuItem(any(), any()) }
    }

    @Test
    fun `updateMenuItem rejects non-positive price without calling repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 5L,
            name = "Tagine",
            description = "Desc",
            priceText = "-5",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertNotNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.updateMenuItem(any(), any()) }
    }

    @Test
    fun `updateMenuItem puts changes, reloads list, and calls onSuccess`() = runTest {
        val original = MenuItemDto(
            id = 5L,
            name = "Old Tagine",
            description = "Old",
            price = 190.0,
            category = "Trays & Feasts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        val updated = original.copy(name = "New Tagine", price = 210.0, version = 1L)
        coEvery { repository.getMenuItems() } returnsMany listOf(listOf(original), listOf(updated))
        coEvery { repository.updateMenuItem(5L, any()) } returns updated

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 5L,
            name = "New Tagine",
            description = "Old",
            priceText = "210",
            category = "Trays & Feasts",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.formErrorMessage)
        assertEquals("New Tagine", viewModel.uiState.value.items[0].name)
        assertEquals(210.0, viewModel.uiState.value.items[0].price, 0.01)
        coVerify(exactly = 1) {
            repository.updateMenuItem(
                5L,
                UpdateMenuItemRequestDto(
                    name = "New Tagine",
                    description = "Old",
                    price = 210.0,
                    category = "Trays & Feasts",
                    isAvailable = true
                )
            )
        }
        coVerify(exactly = 2) { repository.getMenuItems() }
    }

    @Test
    fun `updateMenuItem sets formErrorMessage when repository throws`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.updateMenuItem(any(), any()) } throws RuntimeException("Update failed")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 5L,
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Update failed", viewModel.uiState.value.formErrorMessage)
    }

    // menu-03 (TAB-140): tests for deleting a dish and reloading menu
    @Test
    fun `deleteMenuItem deletes item, reloads list, and calls onSuccess`() = runTest {
        val item = MenuItemDto(
            id = 8L,
            name = "Molokhia",
            description = "With garlic",
            price = 175.0,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(listOf(item), emptyList())
        coEvery { repository.deleteMenuItem(8L) } returns Unit

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.items.size)

        var succeeded = false
        viewModel.deleteMenuItem(8L, onSuccess = { succeeded = true })
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(0, viewModel.uiState.value.items.size)
        coVerify(exactly = 1) { repository.deleteMenuItem(8L) }
        coVerify(exactly = 2) { repository.getMenuItems() }
    }

    @Test
    fun `deleteMenuItem sets errorMessage when repository throws`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.deleteMenuItem(8L) } throws RuntimeException("Delete failed")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.deleteMenuItem(8L, onSuccess = { succeeded = true })
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Delete failed", viewModel.uiState.value.errorMessage)
    }

    // menu-04 (TAB-141): tests for toggling item availability / sold out
    @Test
    fun `toggleAvailability patches availability and reloads list`() = runTest {
        val availableItem = MenuItemDto(
            id = 9L,
            name = "Alexandrian Liver",
            description = "Family tray",
            price = 150.0,
            category = "Trays & Feasts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        val soldOutItem = availableItem.copy(isAvailable = false, isSoldOut = true, version = 1L)
        coEvery { repository.getMenuItems() } returnsMany listOf(listOf(availableItem), listOf(soldOutItem))
        coEvery { repository.updateAvailability(9L, false) } returns soldOutItem

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items[0].isAvailable)

        viewModel.toggleAvailability(9L, isAvailable = false)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.items[0].isAvailable)
        assertTrue(viewModel.uiState.value.items[0].isSoldOut)
        coVerify(exactly = 1) { repository.updateAvailability(9L, false) }
        coVerify(exactly = 2) { repository.getMenuItems() }
    }

    @Test
    fun `toggleAvailability sets errorMessage when repository throws`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.updateAvailability(9L, false) } throws RuntimeException("Toggle failed")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.toggleAvailability(9L, isAvailable = false)
        advanceUntilIdle()

        assertEquals("Toggle failed", viewModel.uiState.value.errorMessage)
    }

    // menu-06 (TAB-145): tests for allergen tags on create and update
    @Test
    fun `createMenuItem sends selected allergens and reloads them`() = runTest {
        val allergens = listOf("DAIRY", "NUTS")
        val created = MenuItemDto(
            id = 12L,
            name = "Om Ali",
            description = "Warm dessert",
            price = 75.0,
            category = "Desserts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            allergens = allergens,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Om Ali",
            description = "Warm dessert",
            priceText = "75",
            category = "Desserts",
            isAvailable = true,
            allergens = allergens,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertEquals(allergens, viewModel.uiState.value.items[0].allergens)
        coVerify(exactly = 1) {
            repository.createMenuItem(
                CreateMenuItemRequestDto(
                    name = "Om Ali",
                    description = "Warm dessert",
                    price = 75.0,
                    category = "Desserts",
                    isAvailable = true,
                    allergens = allergens
                )
            )
        }
    }

    @Test
    fun `updateMenuItem sends updated allergens and reloads them`() = runTest {
        val original = MenuItemDto(
            id = 12L,
            name = "Om Ali",
            description = "Warm dessert",
            price = 75.0,
            category = "Desserts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            allergens = listOf("DAIRY"),
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        val updatedAllergens = listOf("DAIRY", "SESAME")
        val updated = original.copy(allergens = updatedAllergens, version = 1L)
        coEvery { repository.getMenuItems() } returnsMany listOf(listOf(original), listOf(updated))
        coEvery { repository.updateMenuItem(12L, any()) } returns updated

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 12L,
            name = "Om Ali",
            description = "Warm dessert",
            priceText = "75",
            category = "Desserts",
            isAvailable = true,
            allergens = updatedAllergens,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertEquals(updatedAllergens, viewModel.uiState.value.items[0].allergens)
        coVerify(exactly = 1) {
            repository.updateMenuItem(
                12L,
                UpdateMenuItemRequestDto(
                    name = "Om Ali",
                    description = "Warm dessert",
                    price = 75.0,
                    category = "Desserts",
                    isAvailable = true,
                    allergens = updatedAllergens
                )
            )
        }
    }

    // menu-05 (TAB-143): tests for custom vendor categories and filter selection
    @Test
    fun `loadMenu populates vendor categories from repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.getCategories() } returns listOf("Single Portions", "Sandwiches", "Burgers")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        assertEquals(listOf("Single Portions", "Sandwiches", "Burgers"), viewModel.uiState.value.categories)
    }

    @Test
    fun `createCategory adds custom category and calls onSuccess`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.getCategories() } returnsMany listOf(
            listOf("Single Portions"),
            listOf("Single Portions", "Burgers")
        )
        coEvery { repository.createCategory("Burgers") } returns MenuCategoryResponseDto(id = 3L, name = "Burgers")

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var createdName: String? = null
        viewModel.createCategory("Burgers") { name -> createdName = name }
        advanceUntilIdle()

        assertEquals("Burgers", createdName)
        assertTrue(viewModel.uiState.value.categories.contains("Burgers"))
        assertNull(viewModel.uiState.value.formErrorMessage)
    }

    @Test
    fun `createCategory rejects blank name without calling repository`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var called = false
        viewModel.createCategory("   ") { called = true }
        advanceUntilIdle()

        assertFalse(called)
        assertNotNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createCategory(any()) }
    }

    @Test
    fun `selectCategory updates selectedCategory in uiState`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.selectCategory("Sandwiches")

        assertEquals("Sandwiches", viewModel.uiState.value.selectedCategory)
    }

    // menu-07 (TAB-146): owner-only 403 error handling tests
    @Test
    fun `updateMenuItem shows ownership message on 403 Forbidden`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val forbidden = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                okhttp3.ResponseBody.create(null, "Forbidden")
            )
        )
        coEvery { repository.updateMenuItem(any(), any()) } throws forbidden

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.updateMenuItem(
            itemId = 99L,
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            onSuccess = {}
        )
        advanceUntilIdle()

        assertEquals(
            "You don't have permission to modify this menu item",
            viewModel.uiState.value.formErrorMessage
        )
    }

    @Test
    fun `deleteMenuItem shows ownership message on 403 Forbidden`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val forbidden = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                okhttp3.ResponseBody.create(null, "Forbidden")
            )
        )
        coEvery { repository.deleteMenuItem(99L) } throws forbidden

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.deleteMenuItem(99L)
        advanceUntilIdle()

        assertEquals(
            "You don't have permission to modify this menu item",
            viewModel.uiState.value.errorMessage
        )
    }

    @Test
    fun `toggleAvailability shows ownership message on 403 Forbidden`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val forbidden = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                okhttp3.ResponseBody.create(null, "Forbidden")
            )
        )
        coEvery { repository.updateAvailability(99L, false) } throws forbidden

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.toggleAvailability(99L, false)
        advanceUntilIdle()

        assertEquals(
            "You don't have permission to modify this menu item",
            viewModel.uiState.value.errorMessage
        )
    }

    // menu-09 (TAB-148): conflicting edit detection (409 Conflict) tests
    @Test
    fun `updateMenuItem passes version and sets conflict prompt on 409`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val conflict = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                409,
                okhttp3.ResponseBody.create(null, "Conflict")
            )
        )
        coEvery { repository.updateMenuItem(any(), any()) } throws conflict

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 5L,
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            version = 2L,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertTrue(viewModel.uiState.value.hasEditConflict)
        assertEquals(
            "Item changed elsewhere, please reload",
            viewModel.uiState.value.formErrorMessage
        )
        coVerify {
            repository.updateMenuItem(
                5L,
                match { it.version == 2L }
            )
        }
    }

    @Test
    fun `clearFormError resets hasEditConflict flag`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val conflict = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                409,
                okhttp3.ResponseBody.create(null, "Conflict")
            )
        )
        coEvery { repository.updateMenuItem(any(), any()) } throws conflict

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.updateMenuItem(
            itemId = 5L,
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            version = 2L,
            onSuccess = {}
        )
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasEditConflict)

        viewModel.clearFormError()
        assertFalse(viewModel.uiState.value.hasEditConflict)
        assertNull(viewModel.uiState.value.formErrorMessage)
    }

    // menu-08 (TAB-147): approved vendors only UI state tests
    @Test
    fun `loadMenu marks vendor unapproved when backend returns 403 with approval message`() = runTest {
        val forbidden = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                okhttp3.ResponseBody.create(
                    null,
                    """{"message":"Your vendor application is pending approval"}"""
                )
            )
        )
        coEvery { repository.getMenuItems() } throws forbidden

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isVendorApproved)
        assertEquals(
            "Your vendor application is pending approval",
            viewModel.uiState.value.vendorApprovalMessage
        )
    }

    @Test
    fun `createMenuItem marks vendor unapproved when backend returns 403 approval error`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val forbidden = retrofit2.HttpException(
            retrofit2.Response.error<Any>(
                403,
                okhttp3.ResponseBody.create(
                    null,
                    """{"message":"Your vendor application was rejected"}"""
                )
            )
        )
        coEvery { repository.createMenuItem(any()) } throws forbidden

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.createMenuItem(
            name = "Koshary",
            description = "",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            onSuccess = {}
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isVendorApproved)
        assertEquals(
            "Your vendor application was rejected",
            viewModel.uiState.value.formErrorMessage
        )
    }

    // TAB-16: tests for dish image upload and partial-save retry behavior
    @Test
    fun `createMenuItem uploads image when image is provided`() = runTest {
        val created = MenuItemDto(
            id = 50L,
            name = "Koshary",
            description = "Classic bowl",
            price = 80.0,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        val imageBytes = byteArrayOf(1, 2, 3)
        val dishImage = DishImage(bytes = imageBytes, mimeType = "image/jpeg")

        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created
        coEvery { repository.uploadMenuItemImage(50L, imageBytes, "image/jpeg") } returns
                ImageValidationResponseDto(
                    message = "Image uploaded",
                    imageUrl = "https://cdn.tab5a.com/50.jpg",
                    thumbnailUrl = "https://cdn.tab5a.com/50_thumb.jpg"
                )

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Koshary",
            description = "Classic bowl",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            image = dishImage,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 1) { repository.createMenuItem(any()) }
        coVerify(exactly = 1) { repository.uploadMenuItemImage(50L, imageBytes, "image/jpeg") }
    }

    @Test
    fun `createMenuItem keeps partial-save prefix on photo failure and retries with updateMenuItem`() = runTest {
        val created = MenuItemDto(
            id = 51L,
            name = "Hawawshi",
            description = "Crispy baladi bread",
            price = 110.0,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-11-29T12:00:00Z",
            updatedAt = "2026-11-29T12:00:00Z"
        )
        val imageBytes = byteArrayOf(4, 5, 6)
        val dishImage = DishImage(bytes = imageBytes, mimeType = "image/png")

        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created
        coEvery { repository.updateMenuItem(51L, any()) } returns created
        coEvery { repository.uploadMenuItemImage(51L, imageBytes, "image/png") } throws
                RuntimeException("S3 unavailable") andThen
                ImageValidationResponseDto(
                    message = "Image uploaded",
                    imageUrl = "https://cdn.tab5a.com/51.png",
                    thumbnailUrl = "https://cdn.tab5a.com/51_thumb.png"
                )

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        // First attempt: dish saves, photo upload fails
        viewModel.createMenuItem(
            name = "Hawawshi",
            description = "Crispy baladi bread",
            priceText = "110",
            category = "Single Portions",
            isAvailable = true,
            image = dishImage,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals(
            "Dish saved, but photo failed: S3 unavailable",
            viewModel.uiState.value.formErrorMessage
        )

        // Retry: should update existing dish instead of creating a duplicate, then upload photo
        viewModel.createMenuItem(
            name = "Hawawshi",
            description = "Crispy baladi bread",
            priceText = "110",
            category = "Single Portions",
            isAvailable = true,
            image = dishImage,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        assertNull(viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 1) { repository.createMenuItem(any()) }
        coVerify(exactly = 1) { repository.updateMenuItem(51L, any()) }
        coVerify(exactly = 2) { repository.uploadMenuItemImage(51L, imageBytes, "image/png") }
    }

    // menu-12 (TAB-285): dish option groups validation, load, and save tests
    @Test
    fun `loadMenuItemOptions populates optionGroups in uiState`() = runTest {
        val groups = listOf(
            VendorOptionGroupDto(
                id = 1L,
                name = "Size",
                isRequired = true,
                minSelect = 1,
                maxSelect = 1,
                options = listOf(VendorOptionDto(id = 10L, name = "Large", extraPrice = 40.0))
            )
        )
        coEvery { repository.getMenuItems() } returns emptyList()
        coEvery { repository.getMenuItemOptions(10L) } returns groups

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        viewModel.loadMenuItemOptions(10L)
        advanceUntilIdle()

        assertEquals(groups, viewModel.uiState.value.optionGroups)
        assertFalse(viewModel.uiState.value.isLoadingOptions)
    }

    @Test
    fun `createMenuItem rejects option group with blank name`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            optionGroups = listOf(
                VendorOptionGroupDto(
                    name = "  ",
                    options = listOf(VendorOptionDto(name = "Rice", extraPrice = 10.0))
                )
            ),
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Option group name is required", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem rejects required option group with minSelect less than 1`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            optionGroups = listOf(
                VendorOptionGroupDto(
                    name = "Size",
                    isRequired = true,
                    minSelect = 0,
                    maxSelect = 1,
                    options = listOf(VendorOptionDto(name = "Regular", extraPrice = 0.0))
                )
            ),
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Required option group must have min choices of at least 1", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem rejects option group when maxSelect exceeds option count`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            optionGroups = listOf(
                VendorOptionGroupDto(
                    name = "Extras",
                    isRequired = false,
                    minSelect = 0,
                    maxSelect = 2,
                    options = listOf(VendorOptionDto(name = "Rice", extraPrice = 15.0))
                )
            ),
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Max choices cannot exceed the number of options", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem saves dish and replaces option groups when valid`() = runTest {
        val created = MenuItemDto(
            id = 70L,
            name = "Tagine",
            description = "",
            price = 190.0,
            category = "Trays & Feasts",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-12-13T12:00:00Z",
            updatedAt = "2026-12-13T12:00:00Z"
        )
        val groups = listOf(
            VendorOptionGroupDto(
                name = "Size",
                isRequired = true,
                minSelect = 1,
                maxSelect = 1,
                options = listOf(
                    VendorOptionDto(name = "Regular", extraPrice = 0.0),
                    VendorOptionDto(name = "Large", extraPrice = 40.0)
                )
            )
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created
        coEvery { repository.replaceMenuItemOptions(70L, groups) } returns groups

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Tagine",
            description = "",
            priceText = "190",
            category = "Trays & Feasts",
            isAvailable = true,
            optionGroups = groups,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        coVerify(exactly = 1) { repository.replaceMenuItemOptions(70L, groups) }
    }

    // menu-11 (TAB-331): offer price & end time validation and save/clear tests
    @Test
    fun `createMenuItem rejects offerPrice not lower than regular price`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Koshary",
            description = "",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            offerPriceText = "80",
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Offer price must be lower than regular price", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem rejects offerEndsAt in the past`() = runTest {
        coEvery { repository.getMenuItems() } returns emptyList()
        val fixedNow = Instant.parse("2026-12-13T12:00:00Z")
        val viewModel = VendorMenuViewModel(repository, clock = { fixedNow })
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Koshary",
            description = "",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            offerPriceText = "60",
            offerEndsAtText = "2026-12-13T11:00:00Z",
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        assertEquals("Offer end time must be in the future", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.createMenuItem(any()) }
    }

    @Test
    fun `createMenuItem sends offerPrice and offerEndsAt when valid`() = runTest {
        val fixedNow = Instant.parse("2026-12-13T12:00:00Z")
        val endsAt = "2026-12-14T18:00:00Z"
        val created = MenuItemDto(
            id = 60L,
            name = "Koshary",
            description = "",
            price = 80.0,
            offerPrice = 60.0,
            offerEndsAt = endsAt,
            category = "Single Portions",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "2026-12-13T12:00:00Z",
            updatedAt = "2026-12-13T12:00:00Z"
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(created))
        coEvery { repository.createMenuItem(any()) } returns created

        val viewModel = VendorMenuViewModel(repository, clock = { fixedNow })
        advanceUntilIdle()

        var succeeded = false
        viewModel.createMenuItem(
            name = "Koshary",
            description = "",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            offerPriceText = "60",
            offerEndsAtText = endsAt,
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        coVerify(exactly = 1) {
            repository.createMenuItem(
                match { it.offerPrice == 60.0 && it.offerEndsAt == endsAt }
            )
        }
    }

    @Test
    fun `updateMenuItem clears offer when offerPriceText and offerEndsAtText are blank`() = runTest {
        val updated = MenuItemDto(
            id = 61L,
            name = "Koshary",
            description = "",
            price = 80.0,
            offerPrice = null,
            offerEndsAt = null,
            category = "Single Portions",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 1L,
            createdAt = "2026-12-13T12:00:00Z",
            updatedAt = "2026-12-13T12:05:00Z"
        )
        coEvery { repository.getMenuItems() } returnsMany listOf(emptyList(), listOf(updated))
        coEvery { repository.updateMenuItem(61L, any()) } returns updated

        val viewModel = VendorMenuViewModel(repository)
        advanceUntilIdle()

        var succeeded = false
        viewModel.updateMenuItem(
            itemId = 61L,
            name = "Koshary",
            description = "",
            priceText = "80",
            category = "Single Portions",
            isAvailable = true,
            offerPriceText = "",
            offerEndsAtText = "",
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertTrue(succeeded)
        coVerify(exactly = 1) {
            repository.updateMenuItem(
                61L,
                match { it.offerPrice == null && it.offerEndsAt == null }
            )
        }
    }
}
