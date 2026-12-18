package com.tab5a.backend.checkout.controller

import com.tab5a.backend.checkout.dto.CheckoutOrderResponse
import com.tab5a.backend.checkout.dto.CancelOrderRequest
import com.tab5a.backend.checkout.dto.DeliveryDetailsRequest
import com.tab5a.backend.checkout.dto.DeliveryDetailsResponse
import com.tab5a.backend.checkout.dto.PaymentMethodsResponse
import com.tab5a.backend.checkout.dto.ProcessSimulatedPaymentRequest
import com.tab5a.backend.checkout.dto.ProcessSimulatedPaymentResponse
import com.tab5a.backend.checkout.dto.SavedAddressResponse
import com.tab5a.backend.checkout.dto.SelectPaymentMethodRequest
import com.tab5a.backend.checkout.dto.SelectPaymentMethodResponse
import com.tab5a.backend.checkout.service.CheckoutService
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/checkout")
@PreAuthorize("hasRole('CUSTOMER')")
class CheckoutController(
    private val checkoutService: CheckoutService
) {

    @GetMapping("/saved-addresses")
    fun getSavedAddresses(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<SavedAddressResponse>> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(checkoutService.getSavedAddresses(userId))
    }

    @PostMapping("/delivery-details")
    fun submitDeliveryDetails(
        @Valid @RequestBody request: DeliveryDetailsRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DeliveryDetailsResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(checkoutService.submitDeliveryDetails(userId, request))
    }

    @GetMapping("/payment-methods")
    fun getPaymentMethods(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<PaymentMethodsResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(checkoutService.getPaymentMethods(userId))
    }

    @PostMapping("/select-payment")
    fun selectPaymentMethod(
        @Valid @RequestBody request: SelectPaymentMethodRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<SelectPaymentMethodResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(checkoutService.selectPaymentMethod(userId, request))
    }

    @GetMapping("/order/{orderId}")
    fun getOrder(
        @PathVariable orderId: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<CheckoutOrderResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(checkoutService.getOrder(userId, orderId))
    }

    private fun requireUserId(currentUser: AuthenticatedUser?): Long {
        return currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
    }
}

@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
class OrderPaymentController(
    private val checkoutService: CheckoutService
) {

    @PostMapping("/{orderId}/cancel")
    fun cancelOrder(
        @PathVariable orderId: Long,
        @RequestBody(required = false) request: CancelOrderRequest? = null,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        val userId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        checkoutService.cancelOrder(userId, orderId, request?.reason ?: CancellationReason.CUSTOMER_REQUEST)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{orderId}/payment")
    fun processSimulatedPayment(
        @PathVariable orderId: Long,
        @Valid @RequestBody request: ProcessSimulatedPaymentRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<ProcessSimulatedPaymentResponse> {
        val userId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return ResponseEntity.ok(
            checkoutService.processSimulatedPayment(userId, orderId, request.outcome)
        )
    }
}
