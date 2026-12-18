package com.tab5a.backend.checkout.gateway

import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.identity.model.User
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import java.math.BigDecimal
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class PaymobIntentionResult(
    val intentionId: String,
    val clientSecret: String,
    val checkoutUrl: String,
    val isSimulated: Boolean
)

/**
 * Creates Paymob Payment Intentions (/v1/intention/) for Card and Vodafone Cash.
 * Falls back to a simulated intention when:
 *   - integration IDs are not configured (0 or blank keys)
 *   - Paymob returns 404 (integration not found) or 401 (invalid credentials)
 */
@Service
class PaymobIntentionService(
    @Value("\${paymob.base-url:https://accept.paymob.com}") private val baseUrl: String,
    @Value("\${paymob.public-base-url:}") private val publicBaseUrl: String,
    @Value("\${paymob.public-key:}") private val publicKey: String,
    @Value("\${paymob.secret-key:}") private val secretKey: String,
    @Value("\${paymob.card-integration-id:0}") private val cardIntegrationId: Long,
    @Value("\${paymob.wallet-integration-id:0}") private val walletIntegrationId: Long
) {
    private val log = LoggerFactory.getLogger(PaymobIntentionService::class.java)
    private val restClient: RestClient = RestClient.builder()
        .baseUrl(baseUrl)
        .build()

    fun createIntention(
        orderId: Long,
        amountEgp: BigDecimal,
        method: PaymentMethod,
        customer: User,
        phone: String
    ): PaymobIntentionResult {
        val integrationId = when (method) {
            PaymentMethod.CARD -> cardIntegrationId
            PaymentMethod.VODAFONE_CASH -> walletIntegrationId
            else -> 0L
        }

        // Fast path: no config → simulated
        if (secretKey.isBlank() || publicKey.isBlank() || integrationId <= 0L) {
            return simulatedResult(orderId)
        }

        val amountCents = amountEgp.multiply(BigDecimal(100)).toLong()
        val nameParts = customer.name.trim().split(" ").filter { it.isNotEmpty() }
        val firstName = nameParts.firstOrNull() ?: "Tab5a"
        val lastName = nameParts.drop(1).joinToString(" ").ifBlank { "Customer" }

        val body = mutableMapOf<String, Any>(
            "amount" to amountCents,
            "currency" to "EGP",
            "payment_methods" to listOf(integrationId),
            "special_reference" to orderId.toString(),
            "billing_data" to mapOf(
                "first_name" to firstName,
                "last_name" to lastName,
                "email" to customer.email,
                "phone_number" to phone
            )
        )
        val trimmedPublicBase = publicBaseUrl.trim().trimEnd('/')
        if (trimmedPublicBase.isNotEmpty()) {
            body["notification_url"] = "$trimmedPublicBase/api/webhooks/paymob"
            body["redirection_url"] = "$trimmedPublicBase/api/webhooks/paymob/return?orderId=$orderId"
        }

        return try {
            log.debug("Creating Paymob intention: orderId=$orderId, amountCents=$amountCents, integrationId=$integrationId, method=$method")
            log.debug("Paymob request body: {}", body)

            @Suppress("UNCHECKED_CAST")
            val response = restClient.post()
                .uri("/v1/intention/")
                .header("Authorization", "Token $secretKey")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map::class.java) as? Map<String, Any?>
                ?: throw IllegalStateException("Empty response from Paymob Intention API")

            log.debug("Paymob intention response: {}", response)

            val clientSecret = response["client_secret"] as? String
                ?: throw IllegalStateException("Paymob Intention API did not return client_secret")
            val intentionId = (response["id"] ?: "int_$orderId").toString()

            val encodedPk = URLEncoder.encode(publicKey, StandardCharsets.UTF_8)
            val encodedCs = URLEncoder.encode(clientSecret, StandardCharsets.UTF_8)
            val checkoutUrl = "$baseUrl/unifiedcheckout/?publicKey=$encodedPk&clientSecret=$encodedCs"

            PaymobIntentionResult(
                intentionId = intentionId,
                clientSecret = clientSecret,
                checkoutUrl = checkoutUrl,
                isSimulated = false
            )
        } catch (e: HttpClientErrorException) {
            // Fall back to simulated on 404 (integration not found) or 401 (bad credentials)
            when (e.statusCode) {
                HttpStatus.NOT_FOUND, HttpStatus.UNAUTHORIZED -> {
                    log.warn("Paymob intention failed ({}): falling back to simulated mode. Request body: {}, Response: {}",
                        e.statusCode, body, e.responseBodyAsString)
                    simulatedResult(orderId)
                }
                else -> {
                    log.error("Paymob intention error ({}): Request body: {}, Response: {}",
                        e.statusCode, body, e.responseBodyAsString)
                    throw e
                }
            }
        }
    }

    private fun simulatedResult(orderId: Long): PaymobIntentionResult {
        val simSecret = "sim_cs_${orderId}_${System.currentTimeMillis()}"
        return PaymobIntentionResult(
            intentionId = "sim_int_$orderId",
            clientSecret = simSecret,
            checkoutUrl = "/api/orders/$orderId/payment",
            isSimulated = true
        )
    }
}
