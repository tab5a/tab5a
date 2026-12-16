package com.tab5a.backend.checkout.gateway

import java.math.BigDecimal

data class PaymentGatewayResult(
    val success: Boolean,
    val gatewayReference: String,
    val message: String
)

/**
 * Abstraction for digital payment providers (CART-03 / TAB-187).
 * Allows swapping SimulatedPaymentGateway for PayPal Sandbox or Paymob in a future story.
 */
interface PaymentGateway {
    fun charge(orderId: Long, amount: BigDecimal): PaymentGatewayResult
    fun refund(orderId: Long, amount: BigDecimal): PaymentGatewayResult
}
