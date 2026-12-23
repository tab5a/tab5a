package com.tab5a.backend.checkout.service

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Runs the order timers every 15 seconds (ORD-03, TAB-317). Off when `app.orders.timer-enabled` is false. */
@Component
@ConditionalOnProperty(prefix = "app.orders", name = ["timer-enabled"], havingValue = "true", matchIfMissing = true)
class OrderTimerJob(
    private val orderTimerService: OrderTimerService
) {
    @Scheduled(initialDelay = INTERVAL_MS, fixedDelay = INTERVAL_MS)
    fun run() = orderTimerService.runOnce()

    companion object {
        const val INTERVAL_MS = 15_000L
    }
}

@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.orders", name = ["timer-enabled"], havingValue = "true", matchIfMissing = true)
class OrderSchedulingConfig
