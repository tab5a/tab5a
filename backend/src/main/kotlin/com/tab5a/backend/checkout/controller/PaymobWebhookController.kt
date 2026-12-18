package com.tab5a.backend.checkout.controller

import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.model.CustomerSavedPaymentMethod
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.service.OrderStatusService
import com.tab5a.backend.checkout.model.PaymentTransaction
import com.tab5a.backend.checkout.model.PaymentTransactionStatus
import com.tab5a.backend.checkout.repository.CustomerSavedPaymentMethodRepository
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.PaymentTransactionRepository
import com.tab5a.backend.discovery.model.PaymentMethod
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@RestController
@RequestMapping("/api/webhooks/paymob")
class PaymobWebhookController(
    private val orderRepository: OrderRepository,
    private val cartRepository: CartRepository,
    private val paymentTransactionRepository: PaymentTransactionRepository,
    private val savedPaymentMethodRepository: CustomerSavedPaymentMethodRepository,
    private val orderStatusService: OrderStatusService,
    @Value("\${paymob.hmac-secret:}") private val hmacSecret: String
) {
    private val log = LoggerFactory.getLogger(PaymobWebhookController::class.java)

    @GetMapping("/return", produces = [MediaType.TEXT_HTML_VALUE])
    @Transactional
    fun handleBrowserReturn(
        @RequestParam allParams: Map<String, String>
    ): ResponseEntity<String> {
        val txnId = allParams["id"]?.takeIf { it.isNotBlank() }
        val hmac = allParams["hmac"]?.takeIf { it.isNotBlank() }
        val success = allParams["success"]?.equals("true", ignoreCase = true) == true
        val orderId = (allParams["orderId"]
            ?: allParams["merchant_order_id"]
            ?: allParams["special_reference"]
            ?: allParams["order"])
            ?.toLongOrNull()

        if (success && txnId != null && hmac != null && orderId != null) {
            val objFromQuery = mapOf<String, Any?>(
                "amount_cents" to allParams["amount_cents"],
                "created_at" to allParams["created_at"],
                "currency" to allParams["currency"],
                "error_occured" to allParams["error_occured"],
                "has_parent_transaction" to allParams["has_parent_transaction"],
                "id" to allParams["id"],
                "integration_id" to allParams["integration_id"],
                "is_3d_secure" to allParams["is_3d_secure"],
                "is_auth" to allParams["is_auth"],
                "is_capture" to allParams["is_capture"],
                "is_refunded" to allParams["is_refunded"],
                "is_standalone_payment" to allParams["is_standalone_payment"],
                "is_voided" to allParams["is_voided"],
                "order" to mapOf("id" to allParams["order"]),
                "owner" to allParams["owner"],
                "pending" to allParams["pending"],
                "source_data" to mapOf(
                    "pan" to allParams["source_data.pan"],
                    "sub_type" to allParams["source_data.sub_type"],
                    "type" to allParams["source_data.type"]
                ),
                "success" to allParams["success"]
            )
            if (verifyHmac(objFromQuery, hmac) && !paymentTransactionRepository.existsByProviderTxnId(txnId)) {
                orderRepository.findByIdForUpdate(orderId)?.let { order ->
                    val amountCents = allParams["amount_cents"]?.toLongOrNull() ?: 0L
                    val amountEgp = if (amountCents > 0L) BigDecimal(amountCents).divide(BigDecimal(100)) else order.total
                    paymentTransactionRepository.save(
                        PaymentTransaction(
                            orderId = order.id,
                            provider = "PAYMOB",
                            providerTxnId = txnId,
                            amount = amountEgp,
                            status = PaymentTransactionStatus.SUCCESS
                        )
                    )
                    if (order.status == OrderStatus.PENDING) {
                        order.paymentStatus = PaymentStatus.PAID
                        orderStatusService.move(order, OrderStatus.PLACED, OrderActor.SYSTEM)
                        cartRepository.deleteByUserId(order.userId)
                    }
                    log.info("Paymob browser return marked order {} as paid and placed (txn={})", order.id, txnId)
                }
            }
        }

        val deepLinkUrl = "tab5a://payment-return?success=$success&orderId=${orderId ?: ""}"
        val html = """
            <!DOCTYPE html>
            <html>
              <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1" />
                <title>Returning to Tab5a...</title>
                <meta http-equiv="refresh" content="0;url=$deepLinkUrl" />
              </head>
              <body style="font-family:sans-serif;text-align:center;padding:40px;">
                <h2>${if (success) "Payment Successful" else "Payment Submitted"}</h2>
                <p>Returning you to the Tab5a app...</p>
                <p><a href="$deepLinkUrl" style="display:inline-block;padding:12px 24px;background:#FF5A00;color:#fff;text-decoration:none;border-radius:24px;font-weight:bold;">Return to Tab5a</a></p>
                <script>window.location.href = "$deepLinkUrl";</script>
              </body>
            </html>
        """.trimIndent()
        return ResponseEntity.ok(html)
    }

    @PostMapping
    @Transactional
    fun handleWebhook(
        @RequestParam(name = "hmac", required = false) queryHmac: String?,
        @RequestHeader(name = "X-Paymob-Hmac", required = false) headerHmac: String?,
        @RequestBody payload: Map<String, Any?>
    ): ResponseEntity<Map<String, Any>> {
        val providedHmac = (queryHmac ?: headerHmac)?.trim()
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing HMAC signature")

        @Suppress("UNCHECKED_CAST")
        val obj = (payload["obj"] as? Map<String, Any?>) ?: payload

        if (!verifyHmac(obj, providedHmac)) {
            log.warn("Paymob webhook rejected: invalid HMAC")
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid HMAC signature")
        }

        val txnId = obj["id"]?.toString()?.takeIf { it.isNotBlank() }
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing transaction id")

        // Idempotency: ignore duplicate webhook callbacks for the same provider_txn_id
        if (paymentTransactionRepository.existsByProviderTxnId(txnId)) {
            return ResponseEntity.ok(mapOf("status" to "ignored", "reason" to "duplicate_transaction"))
        }

        @Suppress("UNCHECKED_CAST")
        val orderObj = obj["order"] as? Map<String, Any?>
        val orderId = (orderObj?.get("merchant_order_id") ?: obj["special_reference"] ?: orderObj?.get("id"))
            ?.toString()
            ?.toLongOrNull()
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing merchant_order_id")

        val order = orderRepository.findByIdForUpdate(orderId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order $orderId not found")

        val success = obj["success"] == true
        val amountCents = (obj["amount_cents"] as? Number)?.toLong() ?: 0L
        val amountEgp = BigDecimal(amountCents).divide(BigDecimal(100))

        paymentTransactionRepository.save(
            PaymentTransaction(
                orderId = order.id,
                provider = "PAYMOB",
                providerTxnId = txnId,
                amount = if (amountCents > 0L) amountEgp else order.total,
                status = if (success) PaymentTransactionStatus.SUCCESS else PaymentTransactionStatus.FAILED
            )
        )

        if (success) {
            if (order.status == OrderStatus.PENDING) {
                order.paymentStatus = PaymentStatus.PAID
                orderStatusService.move(order, OrderStatus.PLACED, OrderActor.SYSTEM)
                cartRepository.deleteByUserId(order.userId)
            }
        }

        return ResponseEntity.ok(
            mapOf(
                "status" to "processed",
                "orderId" to order.id,
                "orderStatus" to order.status.name
            )
        )
    }

    private fun saveVerifiedMethodFromCallback(
        userId: Long,
        paymentMethodId: String,
        obj: Map<String, Any?>
    ) {
        @Suppress("UNCHECKED_CAST")
        val sourceData = obj["source_data"] as? Map<String, Any?> ?: emptyMap()
        val now = Instant.now()

        if (paymentMethodId == "vf") {
            val phone = sourceData["pan"]?.toString()?.takeIf { it.isNotBlank() } ?: return
            val existing = savedPaymentMethodRepository.findFirstByUserIdAndMethodTypeAndWalletPhone(
                userId = userId,
                methodType = PaymentMethod.VODAFONE_CASH,
                walletPhone = phone
            )
            if (existing != null) {
                existing.isVerified = true
                existing.updatedAt = now
                savedPaymentMethodRepository.save(existing)
            } else {
                savedPaymentMethodRepository.save(
                    CustomerSavedPaymentMethod(
                        userId = userId,
                        methodType = PaymentMethod.VODAFONE_CASH,
                        displayLabel = "Vodafone Cash ($phone)",
                        walletPhone = phone,
                        isVerified = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        } else if (paymentMethodId == "card") {
            val last4 = sourceData["pan"]?.toString()?.takeLast(4) ?: return
            val brand = sourceData["sub_type"]?.toString()?.ifBlank { "Card" } ?: "Card"
            val token = obj["token"]?.toString()
            savedPaymentMethodRepository.save(
                CustomerSavedPaymentMethod(
                    userId = userId,
                    methodType = PaymentMethod.CARD,
                    displayLabel = "$brand •••• $last4",
                    cardBrand = brand,
                    cardLast4 = last4,
                    gatewayToken = token,
                    isVerified = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun verifyHmac(obj: Map<String, Any?>, providedHmac: String): Boolean {
        if (hmacSecret.isBlank()) return false

        @Suppress("UNCHECKED_CAST")
        val orderMap = obj["order"] as? Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val sourceData = obj["source_data"] as? Map<String, Any?>

        val concatenated = listOf(
            obj["amount_cents"],
            obj["created_at"],
            obj["currency"],
            obj["error_occured"],
            obj["has_parent_transaction"],
            obj["id"],
            obj["integration_id"],
            obj["is_3d_secure"],
            obj["is_auth"],
            obj["is_capture"],
            obj["is_refunded"],
            obj["is_standalone_payment"],
            obj["is_voided"],
            orderMap?.get("id"),
            obj["owner"],
            obj["pending"],
            sourceData?.get("pan"),
            sourceData?.get("sub_type"),
            sourceData?.get("type"),
            obj["success"]
        ).joinToString("") { it?.toString() ?: "" }

        val mac = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(hmacSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA512"))
        val expectedHex = mac.doFinal(concatenated.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        return MessageDigest.isEqual(
            expectedHex.lowercase().toByteArray(StandardCharsets.UTF_8),
            providedHmac.lowercase().toByteArray(StandardCharsets.UTF_8)
        )
    }
}
