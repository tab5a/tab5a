package com.tab5a.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration
import java.math.BigDecimal
import java.time.Duration

/** Order timing and commission (CART-05, epic TAB-296). Set under `app.orders` in application.yml. */
@ConfigurationProperties(prefix = "app.orders")
data class OrderProperties(
    /** How long the customer can still cancel before the kitchen sees the order. */
    val gracePeriod: Duration = Duration.ofMinutes(2),
    /** How long the kitchen has to accept once the order reaches it. */
    val acceptWindow: Duration = Duration.ofMinutes(5),
    /** Tab5a's share of the subtotal (delivery fee not included). */
    val commissionRate: BigDecimal = BigDecimal("0.10")
)

@Configuration
@EnableConfigurationProperties(OrderProperties::class)
class OrderConfig
