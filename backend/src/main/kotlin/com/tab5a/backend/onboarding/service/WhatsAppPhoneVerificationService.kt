package com.tab5a.backend.onboarding.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.onboarding.dto.PhoneVerificationStatusResponse
import com.tab5a.backend.onboarding.dto.StartPhoneVerificationResponse
import com.tab5a.backend.onboarding.model.PhoneVerificationChallenge
import com.tab5a.backend.onboarding.model.PhoneVerificationStatus
import com.tab5a.backend.onboarding.repository.PhoneVerificationChallengeRepository
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Reverse OTP (user-initiated) phone verification via Meta WhatsApp Cloud API.
 *
 * The backend generates a short-lived code (e.g. `VER-849201`), stores its SHA-256 hash tied to
 * `(userId, phoneNumber)`, and returns a `wa.me` deep link. When the applicant sends that message,
 * Meta posts the inbound webhook containing WhatsApp's verified `from` sender number; we confirm
 * both the code and `from == phoneNumber` before marking the challenge VERIFIED.
 */
@Service
class WhatsAppPhoneVerificationService(
    private val challengeRepository: PhoneVerificationChallengeRepository,
    private val userRepository: UserRepository,
    private val verificationGateway: WhatsAppVerificationGateway
) {
    private val log = LoggerFactory.getLogger(WhatsAppPhoneVerificationService::class.java)
    private val secureRandom = SecureRandom()

    internal var clock: Clock = Clock.systemUTC()

    companion object {
        private val EGYPT_PHONE_REGEX = Regex("^\\+201[0125][0-9]{8}$")
        private val CODE_EXTRACTION_REGEX = Regex("(?i)\\b(VER-[0-9]{6})\\b")
        private val CHALLENGE_TTL: Duration = Duration.ofMinutes(10)
        private val VERIFIED_VALIDITY: Duration = Duration.ofMinutes(60)
        private val RESEND_COOLDOWN: Duration = Duration.ofSeconds(30)

        fun sha256Hex(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(StandardCharsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun normalizePhone(raw: String): String {
            val cleaned = raw.trim().replace(Regex("[\\s\\-()]"), "")
            return when {
                cleaned.startsWith("+") -> cleaned
                cleaned.startsWith("20") && cleaned.length == 12 -> "+$cleaned"
                cleaned.startsWith("0") && cleaned.length == 11 -> "+20${cleaned.drop(1)}"
                else -> "+$cleaned"
            }
        }
    }

    @Transactional
    fun startChallenge(userId: Long, rawPhone: String): StartPhoneVerificationResponse {
        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found") }

        if (user.isBanned || user.isDeleted) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not eligible to verify a phone number")
        }
        if (user.role != Role.CUSTOMER) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Only customers can start vendor phone verification")
        }

        val normalizedPhone = rawPhone.trim()
        if (!EGYPT_PHONE_REGEX.matches(normalizedPhone)) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Phone number must be a valid Egyptian mobile number in +20 format (e.g., +201012345678)"
            )
        }

        val now = Instant.now(clock)
        val latest = challengeRepository.findFirstByUserIdAndPhoneNumberOrderByCreatedAtDesc(userId, normalizedPhone)
        if (latest != null && latest.status == PhoneVerificationStatus.PENDING &&
            latest.expiresAt.isAfter(now) &&
            Duration.between(latest.createdAt, now) < RESEND_COOLDOWN
        ) {
            val remaining = (RESEND_COOLDOWN.seconds - Duration.between(latest.createdAt, now).seconds).coerceAtLeast(1)
            throw ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Please wait $remaining seconds before requesting a new WhatsApp code."
            )
        }

        // Expire any older pending challenges for the same (user, phone).
        val existingPending = challengeRepository.findAllByUserIdAndPhoneNumberAndStatus(
            userId,
            normalizedPhone,
            PhoneVerificationStatus.PENDING
        )
        if (existingPending.isNotEmpty()) {
            existingPending.forEach { it.status = PhoneVerificationStatus.EXPIRED }
            challengeRepository.saveAll(existingPending)
        }

        val code = generateCode()
        val expiresAt = now.plus(CHALLENGE_TTL)
        val challenge = challengeRepository.save(
            PhoneVerificationChallenge(
                id = UUID.randomUUID().toString(),
                userId = userId,
                phoneNumber = normalizedPhone,
                codeHash = sha256Hex(code),
                status = PhoneVerificationStatus.PENDING,
                expiresAt = expiresAt,
                createdAt = now
            )
        )

        val whatsappUrl = verificationGateway.buildVerificationLink(challenge.id, userId, code)

        return StartPhoneVerificationResponse(
            challengeId = challenge.id,
            phoneNumber = challenge.phoneNumber,
            code = code,
            whatsappUrl = whatsappUrl,
            status = challenge.status,
            expiresAt = challenge.expiresAt,
            isSimulated = verificationGateway.isSimulated
        )
    }

    @Transactional
    fun getChallengeStatus(userId: Long, challengeId: String): PhoneVerificationStatusResponse {
        val challenge = requireOwnedChallenge(userId, challengeId)
        val now = Instant.now(clock)
        if (challenge.status == PhoneVerificationStatus.PENDING && !challenge.expiresAt.isAfter(now)) {
            challenge.status = PhoneVerificationStatus.EXPIRED
            challengeRepository.save(challenge)
        }
        return challenge.toStatusResponse()
    }

    @Transactional
    fun simulateVerify(userId: Long, challengeId: String): PhoneVerificationStatusResponse {
        val challenge = requireOwnedChallenge(userId, challengeId)
        val now = Instant.now(clock)
        if (challenge.status == PhoneVerificationStatus.VERIFIED) {
            return challenge.toStatusResponse()
        }
        if (challenge.status != PhoneVerificationStatus.PENDING) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Verification challenge is no longer pending (status: ${challenge.status})"
            )
        }
        if (!challenge.expiresAt.isAfter(now)) {
            challenge.status = PhoneVerificationStatus.EXPIRED
            challengeRepository.save(challenge)
            throw ResponseStatusException(HttpStatus.GONE, "Verification code has expired. Please request a new one.")
        }

        challenge.status = PhoneVerificationStatus.VERIFIED
        challenge.verifiedAt = now
        val saved = challengeRepository.save(challenge)
        log.info("[DEV WHATSAPP SIM] Challenge {} marked VERIFIED for user {}", saved.id, userId)
        return saved.toStatusResponse()
    }

    /**
     * Handles an inbound WhatsApp text message delivered by Meta's webhook.
     * Returns `true` if a pending challenge was verified.
     */
    @Transactional
    fun handleIncomingMessage(rawFrom: String, textBody: String): Boolean {
        val match = CODE_EXTRACTION_REGEX.find(textBody) ?: return false
        val code = match.groupValues[1].uppercase()
        val codeHash = sha256Hex(code)

        val challenge = challengeRepository.findFirstByCodeHashAndStatusOrderByCreatedAtDesc(
            codeHash = codeHash,
            status = PhoneVerificationStatus.PENDING
        ) ?: return false

        val now = Instant.now(clock)
        if (!challenge.expiresAt.isAfter(now)) {
            challenge.status = PhoneVerificationStatus.EXPIRED
            challengeRepository.save(challenge)
            verificationGateway.sendTextReply(
                rawFrom,
                "This Tab5a verification code has expired. Please request a new one in the app."
            )
            return false
        }

        val normalizedSender = normalizePhone(rawFrom)
        if (normalizedSender != challenge.phoneNumber) {
            log.warn("WhatsApp verification sender mismatch for challenge {}", challenge.id)
            verificationGateway.sendTextReply(
                rawFrom,
                "This verification code was requested for a different phone number. Please send it from the number entered in Tab5a."
            )
            return false
        }

        challenge.status = PhoneVerificationStatus.VERIFIED
        challenge.verifiedAt = now
        challengeRepository.save(challenge)
        log.info("Verified WhatsApp phone for challenge {} (user {})", challenge.id, challenge.userId)

        verificationGateway.sendTextReply(
            rawFrom,
            "Your Tab5a phone number is verified! Return to the app to finish your vendor application."
        )
        return true
    }

    @Transactional
    fun verifyAndConsume(userId: Long, challengeId: String, expectedPhone: String): Instant {
        val trimmedId = challengeId.trim()
        if (trimmedId.isEmpty()) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Please verify your phone number via WhatsApp before submitting."
            )
        }

        val challenge = challengeRepository.findById(trimmedId)
            .orElseThrow {
                ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "WhatsApp verification was not found. Please verify your phone number again."
                )
            }

        if (challenge.userId != userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "WhatsApp verification does not belong to your account.")
        }
        if (challenge.phoneNumber != expectedPhone) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Phone number does not match the verified WhatsApp number. Please verify the new number."
            )
        }

        val now = Instant.now(clock)
        when (challenge.status) {
            PhoneVerificationStatus.PENDING -> {
                if (!challenge.expiresAt.isAfter(now)) {
                    challenge.status = PhoneVerificationStatus.EXPIRED
                    challengeRepository.save(challenge)
                }
                throw ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Your phone number is not verified yet. Please send the code on WhatsApp first."
                )
            }
            PhoneVerificationStatus.EXPIRED -> {
                throw ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "WhatsApp verification expired. Please request a new code."
                )
            }
            PhoneVerificationStatus.CONSUMED -> {
                throw ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This WhatsApp verification was already used. Please verify again."
                )
            }
            PhoneVerificationStatus.VERIFIED -> {
                val verifiedAt = challenge.verifiedAt ?: now
                if (Duration.between(verifiedAt, now) > VERIFIED_VALIDITY) {
                    challenge.status = PhoneVerificationStatus.EXPIRED
                    challengeRepository.save(challenge)
                    throw ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "WhatsApp verification timed out. Please verify your phone number again."
                    )
                }
                challenge.status = PhoneVerificationStatus.CONSUMED
                challenge.consumedAt = now
                challengeRepository.save(challenge)
                return verifiedAt
            }
        }
    }

    private fun requireOwnedChallenge(userId: Long, challengeId: String): PhoneVerificationChallenge {
        val challenge = challengeRepository.findById(challengeId.trim())
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Verification challenge not found") }
        if (challenge.userId != userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this verification challenge")
        }
        return challenge
    }

    private fun generateCode(): String = "VER-%06d".format(secureRandom.nextInt(1_000_000))

    private fun PhoneVerificationChallenge.toStatusResponse() = PhoneVerificationStatusResponse(
        challengeId = id,
        phoneNumber = phoneNumber,
        status = status,
        expiresAt = expiresAt,
        verifiedAt = verifiedAt
    )
}
