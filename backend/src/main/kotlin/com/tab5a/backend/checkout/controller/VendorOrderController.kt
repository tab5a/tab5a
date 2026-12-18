package com.tab5a.backend.checkout.controller

import com.tab5a.backend.checkout.dto.AcceptOrderRequest
import com.tab5a.backend.checkout.dto.ExtendEtaRequest
import com.tab5a.backend.checkout.dto.OrderReasonRequest
import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.dto.VendorOrderSummaryResponse
import com.tab5a.backend.checkout.dto.VendorPastOrdersPageResponse
import com.tab5a.backend.checkout.service.VendorOrderActionService
import com.tab5a.backend.checkout.service.VendorOrderService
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

/** The vendor's live order queue (ORD-02, TAB-313) and their answer to new orders (ORD-03, TAB-316). */
@RestController
@RequestMapping("/api/vendor/orders")
@PreAuthorize("hasRole('VENDOR')")
class VendorOrderController(
    private val vendorOrderService: VendorOrderService,
    private val vendorOrderActionService: VendorOrderActionService
) {

    @GetMapping("/active")
    fun getActiveOrders(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<VendorOrderResponse>> =
        ResponseEntity.ok(vendorOrderService.getActiveOrders(requireUserId(currentUser)))

    @GetMapping("/summary")
    fun getOrderSummary(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderSummaryResponse> =
        ResponseEntity.ok(vendorOrderService.getOrderSummary(requireUserId(currentUser)))

    @GetMapping("/past")
    fun getPastOrders(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "ALL") filter: String?,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorPastOrdersPageResponse> =
        ResponseEntity.ok(vendorOrderService.getPastOrders(requireUserId(currentUser), page, size, search, filter))

    @GetMapping("/{orderId}")
    fun getOrder(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderService.getOrder(requireUserId(currentUser), orderId))

    @PostMapping("/{orderId}/accept")
    fun accept(
        @PathVariable orderId: Long,
        @RequestBody request: AcceptOrderRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderActionService.accept(requireUserId(currentUser), orderId, request.prepTimeMinutes))

    @PostMapping("/{orderId}/reject")
    fun reject(
        @PathVariable orderId: Long,
        @RequestBody request: OrderReasonRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(
            vendorOrderActionService.reject(requireUserId(currentUser), orderId, request.reasonCode, request.note)
        )

    // ORD-04 (TAB-319 / TAB-320): moving an accepted order along

    @PostMapping("/{orderId}/ready")
    fun markReady(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderActionService.markReady(requireUserId(currentUser), orderId))

    @PostMapping("/{orderId}/out-for-delivery")
    fun markOutForDelivery(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderActionService.markOutForDelivery(requireUserId(currentUser), orderId))

    @PostMapping("/{orderId}/delivered")
    fun markDelivered(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderActionService.markDelivered(requireUserId(currentUser), orderId))

    @PostMapping("/{orderId}/refused")
    fun markRefused(
        @PathVariable orderId: Long,
        @RequestBody request: OrderReasonRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(
            vendorOrderActionService.markRefused(requireUserId(currentUser), orderId, request.reasonCode, request.note)
        )

    @PostMapping("/{orderId}/cancel")
    fun cancel(
        @PathVariable orderId: Long,
        @RequestBody request: OrderReasonRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(
            vendorOrderActionService.cancel(requireUserId(currentUser), orderId, request.reasonCode, request.note)
        )

    @PostMapping("/{orderId}/extend-eta")
    fun extendEta(
        @PathVariable orderId: Long,
        @RequestBody request: ExtendEtaRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorOrderResponse> =
        ResponseEntity.ok(vendorOrderActionService.extendEta(requireUserId(currentUser), orderId, request.extraMinutes))

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
