package com.tab5a.backend.checkout.gateway

import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.Instant

@Component
class SimulatedPaymentGateway : PaymentGateway {

    override fun charge(orderId: Long, amount: BigDecimal): PaymentGatewayResult {
        val ref = "SIM-PAY-$orderId-${Instant.now().toEpochMilli()}"
        return PaymentGatewayResult(
            success = true,
            gatewayReference = ref,
            message = "Simulated payment of $amount EGP succeeded"
        )
    }

    override fun refund(orderId: Long, amount: BigDecimal): PaymentGatewayResult {
        val ref = "SIM-REF-$orderId-${Instant.now().toEpochMilli()}"
        return PaymentGatewayResult(
            success = true,
            gatewayReference = ref,
            message = "Simulated refund of $amount EGP succeeded"
        )
    }
}
