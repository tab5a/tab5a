package com.tab5a.backend.cart.controller

import com.tab5a.backend.cart.dto.AddCartItemRequest
import com.tab5a.backend.cart.dto.CartConflictErrorResponse
import com.tab5a.backend.cart.dto.CartResponse
import com.tab5a.backend.cart.dto.UpdateCartItemQuantityRequest
import com.tab5a.backend.cart.service.CartService
import com.tab5a.backend.cart.service.DifferentKitchenCartException
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
class CartController(
    private val cartService: CartService
) {

    @GetMapping
    fun getCart(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CartResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(cartService.getCart(userId))
    }

    @PostMapping("/items")
    fun addItem(
        @Valid @RequestBody request: AddCartItemRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CartResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(cartService.addItem(userId, request))
    }

    @PatchMapping("/items/{itemId}")
    fun updateItemQuantity(
        @PathVariable itemId: Long,
        @Valid @RequestBody request: UpdateCartItemQuantityRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CartResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(cartService.updateItemQuantity(userId, itemId, request.quantity))
    }

    @DeleteMapping("/items/{itemId}")
    fun removeItem(
        @PathVariable itemId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CartResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(cartService.removeItem(userId, itemId))
    }

    @DeleteMapping
    fun clearCart(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        val userId = requireUserId(currentUser)
        cartService.clearCart(userId)
        return ResponseEntity.noContent().build()
    }

    @ExceptionHandler(DifferentKitchenCartException::class)
    fun handleDifferentKitchen(
        ex: DifferentKitchenCartException
    ): ResponseEntity<CartConflictErrorResponse> {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
            CartConflictErrorResponse(
                currentVendorId = ex.currentVendorId,
                currentKitchenName = ex.currentKitchenName,
                message = ex.message ?: "Cart contains items from another kitchen"
            )
        )
    }

    private fun requireUserId(currentUser: AuthenticatedUser?): Long {
        return currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
    }
}
