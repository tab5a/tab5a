package com.tab5a.backend.menu.controller

import com.tab5a.backend.menu.dto.CreateCategoryRequest
import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.MenuCategoryResponse
import com.tab5a.backend.menu.dto.ImageValidationResponse
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.dto.ReplaceMenuItemOptionsRequest
import com.tab5a.backend.menu.dto.UpdateAvailabilityRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemOfferRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemPriceRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.dto.VendorOptionGroupDto
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.menu.service.VendorMenuService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/vendor")
class VendorMenuController(
    private val vendorMenuService: VendorMenuService,
    private val imageValidationService: ImageValidationService
) {

    @GetMapping("/menu-items")
    @PreAuthorize("hasRole('VENDOR')")
    fun getVendorMenu(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<MenuItemResponse>> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.getVendorMenu(vendorId))
    }

    @PostMapping("/menu-items")
    @PreAuthorize("hasRole('VENDOR')")
    fun createMenuItem(
        @Valid @RequestBody request: CreateMenuItemRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuItemResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val created = vendorMenuService.createMenuItem(vendorId, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(created)
    }

    @PutMapping("/menu-items/{id}")
    @PreAuthorize("hasRole('VENDOR')")
    fun updateMenuItem(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateMenuItemRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuItemResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.updateMenuItem(vendorId, id, request))
    }

    @DeleteMapping("/menu-items/{id}")
    @PreAuthorize("hasRole('VENDOR')")
    fun deleteMenuItem(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        vendorMenuService.deleteMenuItem(vendorId, id)
        return ResponseEntity.noContent().build()
    }

    @PatchMapping("/menu-items/{id}/availability")
    @PreAuthorize("hasRole('VENDOR')")
    fun updateAvailability(
        @PathVariable id: Long,
        @RequestBody request: UpdateAvailabilityRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuItemResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.updateAvailability(vendorId, id, request))
    }

    @PatchMapping("/menu-items/{id}/price")
    @PreAuthorize("hasRole('VENDOR')")
    fun updatePrice(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateMenuItemPriceRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuItemResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return ResponseEntity.ok(vendorMenuService.updatePrice(vendorId, id, request))
    }

    @PatchMapping("/menu-items/{id}/offer")
    @PreAuthorize("hasRole('VENDOR')")
    fun updateOffer(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateMenuItemOfferRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuItemResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return ResponseEntity.ok(vendorMenuService.updateOffer(vendorId, id, request))
    }

    @GetMapping("/categories")
    @PreAuthorize("hasRole('VENDOR')")
    fun getVendorCategories(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<String>> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.getVendorCategories(vendorId))
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('VENDOR')")
    fun createCategory(
        @Valid @RequestBody request: CreateCategoryRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<MenuCategoryResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val created = vendorMenuService.createCategory(vendorId, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(created)
    }

    @PostMapping("/menu-items/{id}/image", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("hasRole('VENDOR')")
    fun uploadMenuItemImage(
        @PathVariable id: Long,
        @RequestParam("file") file: MultipartFile,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<ImageValidationResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        vendorMenuService.verifyItemOwnership(vendorId, id)

        val validated = imageValidationService.validate(file)
        val urls = vendorMenuService.uploadMenuItemImage(vendorId, id, validated)

        return ResponseEntity.ok(
            ImageValidationResponse(
                message = "Image uploaded successfully",
                imageUrl = urls.imageUrl,
                thumbnailUrl = urls.thumbnailUrl
            )
        )
    }

    // menu-12: read and replace option groups on a dish
    @GetMapping("/menu-items/{id}/options")
    @PreAuthorize("hasRole('VENDOR')")
    fun getMenuItemOptions(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<VendorOptionGroupDto>> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.getMenuItemOptions(vendorId, id))
    }

    @PutMapping("/menu-items/{id}/options")
    @PreAuthorize("hasRole('VENDOR')")
    fun replaceMenuItemOptions(
        @PathVariable id: Long,
        @RequestBody request: ReplaceMenuItemOptionsRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<VendorOptionGroupDto>> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.replaceMenuItemOptions(vendorId, id, request))
    }
}
