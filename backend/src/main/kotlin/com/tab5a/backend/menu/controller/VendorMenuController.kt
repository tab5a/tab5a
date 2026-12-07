package com.tab5a.backend.menu.controller

import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.ImageValidationResponse
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.service.ImageValidationService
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
@RequestMapping("/api/vendor/menu-items")
class VendorMenuController(
    private val vendorMenuService: VendorMenuService,
    private val imageValidationService: ImageValidationService
) {

    @GetMapping
    @PreAuthorize("hasRole('VENDOR')")
    fun getVendorMenu(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<MenuItemResponse>> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(vendorMenuService.getVendorMenu(vendorId))
    }

    @PostMapping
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

    @PutMapping("/{id}")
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

    @DeleteMapping("/{id}")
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

    @PostMapping("/{id}/image", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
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

        return ResponseEntity.ok(
            ImageValidationResponse(
                message = "Image validated successfully",
                contentType = validated.contentType,
                width = validated.width,
                height = validated.height
            )
        )
    }
}
