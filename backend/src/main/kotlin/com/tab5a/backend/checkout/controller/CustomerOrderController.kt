package com.tab5a.backend.checkout.controller

import com.tab5a.backend.checkout.dto.CancelOrderRequest
import com.tab5a.backend.checkout.dto.CustomerOrderDetail
import com.tab5a.backend.checkout.dto.CustomerOrderPage
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.checkout.service.CustomerOrderService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

/** The customer's orders: list, tracking and cancel (ORD-05, TAB-322 / TAB-323). */
@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
class CustomerOrderController(
    private val customerOrderService: CustomerOrderService
) {

    @GetMapping
    fun listOrders(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CustomerOrderPage> =
        ResponseEntity.ok(customerOrderService.listOrders(requireUserId(currentUser), page, size))

    @GetMapping("/{orderId}")
    fun getOrder(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CustomerOrderDetail> =
        ResponseEntity.ok(customerOrderService.getOrder(requireUserId(currentUser), orderId))

    @PostMapping("/{orderId}/cancel")
    fun cancelOrder(
        @PathVariable orderId: Long,
        @RequestBody(required = false) request: CancelOrderRequest? = null,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CustomerOrderDetail> =
        ResponseEntity.ok(
            customerOrderService.cancel(
                requireUserId(currentUser), orderId, request?.reason ?: CancellationReason.CUSTOMER_REQUEST
            )
        )

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
