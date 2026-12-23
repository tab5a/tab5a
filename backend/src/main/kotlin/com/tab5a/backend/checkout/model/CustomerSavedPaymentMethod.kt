package com.tab5a.backend.checkout.model

import com.tab5a.backend.discovery.model.PaymentMethod
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "customer_saved_payment_methods")
class CustomerSavedPaymentMethod(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "method_type", nullable = false, length = 30)
    val methodType: PaymentMethod,

    @Column(name = "display_label", nullable = false, length = 120)
    var displayLabel: String,

    @Column(name = "wallet_phone", length = 20)
    var walletPhone: String? = null,

    @Column(name = "instapay_address", length = 120)
    var instapayAddress: String? = null,

    @Column(name = "card_brand", length = 30)
    var cardBrand: String? = null,

    @Column(name = "card_last4", length = 4)
    var cardLast4: String? = null,

    @Column(name = "gateway_token", length = 255)
    var gatewayToken: String? = null,

    @Column(name = "is_verified", nullable = false)
    var isVerified: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)
