package com.tab5a.backend.onboarding.service

import com.tab5a.backend.config.WhatsAppProperties
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.onboarding.controller.DevPhoneVerificationController
import com.tab5a.backend.onboarding.model.PhoneVerificationChallenge
import com.tab5a.backend.onboarding.model.PhoneVerificationStatus
import com.tab5a.backend.onboarding.repository.PhoneVerificationChallengeRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Optional

class WhatsAppPhoneVerificationServiceTest {

    private lateinit var challengeRepository: PhoneVerificationChallengeRepository
    private lateinit var userRepository: UserRepository
    private lateinit var cloudClient: WhatsAppCloudClient
    private val fixedNow = Instant.parse("2026-12-17T10:00:00Z")
    private val fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC)

    private val customer = User(id = 10L, firebaseUid = "uid_10", email = "c@tab5a.com", role = Role.CUSTOMER, name = "Salma")

    private val validMetaProps = WhatsAppProperties(
        businessPhone = "+20 120 000 0000",
        appSecret = "secret",
        verifyToken = "verify-token"
    )

    @BeforeEach
    fun setUp() {
        challengeRepository = mockk()
        userRepository = mockk()
        cloudClient = mockk(relaxUnitFun = true)
        every { userRepository.findById(10L) } returns Optional.of(customer)
        every { challengeRepository.save(any()) } answers { firstArg() }
        every { challengeRepository.saveAll(any<Iterable<PhoneVerificationChallenge>>()) } answers { firstArg<Iterable<PhoneVerificationChallenge>>().toList() }
    }

    private fun service(gateway: WhatsAppVerificationGateway = MockWhatsAppVerificationGateway()) =
        WhatsAppPhoneVerificationService(challengeRepository, userRepository, gateway).apply {
            clock = fixedClock
        }

    private fun metaGateway(props: WhatsAppProperties = validMetaProps) =
        MetaWhatsAppVerificationGateway(props, cloudClient)

    @Test
    fun `startChallenge returns wa_me link when MetaWhatsAppVerificationGateway is active`() {
        every { challengeRepository.findFirstByUserIdAndPhoneNumberOrderByCreatedAtDesc(10L, "+201012345678") } returns null
        every { challengeRepository.findAllByUserIdAndPhoneNumberAndStatus(10L, "+201012345678", PhoneVerificationStatus.PENDING) } returns emptyList()

        val svc = service(metaGateway())
        val res = svc.startChallenge(10L, "+201012345678")

        assertFalse(res.isSimulated)
        assertTrue(res.code.matches(Regex("^VER-[0-9]{6}$")))
        assertEquals("https://wa.me/201200000000?text=VERIFY%20${res.code}", res.whatsappUrl)
        assertEquals(PhoneVerificationStatus.PENDING, res.status)
    }

    @Test
    fun `startChallenge returns simulated mode when MockWhatsAppVerificationGateway is active`() {
        every { challengeRepository.findFirstByUserIdAndPhoneNumberOrderByCreatedAtDesc(10L, "+201012345678") } returns null
        every { challengeRepository.findAllByUserIdAndPhoneNumberAndStatus(10L, "+201012345678", PhoneVerificationStatus.PENDING) } returns emptyList()

        val svc = service(MockWhatsAppVerificationGateway())
        val res = svc.startChallenge(10L, "+201012345678")

        assertTrue(res.isSimulated)
        assertNull(res.whatsappUrl)
    }

    @Test
    fun `startChallenge enforces 30-second cooldown with 429`() {
        val recent = PhoneVerificationChallenge(
            id = "c1", userId = 10L, phoneNumber = "+201012345678", codeHash = "x".repeat(64),
            status = PhoneVerificationStatus.PENDING, expiresAt = fixedNow.plusSeconds(590), createdAt = fixedNow.minusSeconds(10)
        )
        every { challengeRepository.findFirstByUserIdAndPhoneNumberOrderByCreatedAtDesc(10L, "+201012345678") } returns recent

        val svc = service()
        val ex = assertThrows<ResponseStatusException> { svc.startChallenge(10L, "+201012345678") }
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.statusCode)
    }

    @Test
    fun `handleIncomingMessage verifies matching code and sender phone and sends confirmation reply`() {
        val hash = WhatsAppPhoneVerificationService.sha256Hex("VER-849201")
        val challenge = PhoneVerificationChallenge(
            id = "c1", userId = 10L, phoneNumber = "+201012345678", codeHash = hash,
            status = PhoneVerificationStatus.PENDING, expiresAt = fixedNow.plusSeconds(300), createdAt = fixedNow
        )
        every { challengeRepository.findFirstByCodeHashAndStatusOrderByCreatedAtDesc(hash, PhoneVerificationStatus.PENDING) } returns challenge

        val svc = service(metaGateway())
        val verified = svc.handleIncomingMessage("201012345678", "verify ver-849201")

        assertTrue(verified)
        assertEquals(PhoneVerificationStatus.VERIFIED, challenge.status)
        assertEquals(fixedNow, challenge.verifiedAt)
        verify(exactly = 1) { cloudClient.sendTextReply("201012345678", match { it.contains("verified", ignoreCase = true) }) }
    }

    @Test
    fun `handleIncomingMessage rejects message sent from a different WhatsApp number`() {
        val hash = WhatsAppPhoneVerificationService.sha256Hex("VER-849201")
        val challenge = PhoneVerificationChallenge(
            id = "c1", userId = 10L, phoneNumber = "+201012345678", codeHash = hash,
            status = PhoneVerificationStatus.PENDING, expiresAt = fixedNow.plusSeconds(300), createdAt = fixedNow
        )
        every { challengeRepository.findFirstByCodeHashAndStatusOrderByCreatedAtDesc(hash, PhoneVerificationStatus.PENDING) } returns challenge

        val svc = service(metaGateway())
        val verified = svc.handleIncomingMessage("201199999999", "VERIFY VER-849201")

        assertFalse(verified)
        assertEquals(PhoneVerificationStatus.PENDING, challenge.status)
        assertNull(challenge.verifiedAt)
    }

    @Test
    fun `simulateVerify marks pending challenge VERIFIED and rejects expired or non-pending challenges`() {
        val svc = service()

        val pending = PhoneVerificationChallenge(
            id = "c-pending", userId = 10L, phoneNumber = "+201012345678", codeHash = "x".repeat(64),
            status = PhoneVerificationStatus.PENDING, expiresAt = fixedNow.plusSeconds(300), createdAt = fixedNow
        )
        every { challengeRepository.findById("c-pending") } returns Optional.of(pending)
        val verified = svc.simulateVerify(10L, "c-pending")
        assertEquals(PhoneVerificationStatus.VERIFIED, verified.status)
        assertEquals(fixedNow, verified.verifiedAt)

        val expired = PhoneVerificationChallenge(
            id = "c-expired", userId = 10L, phoneNumber = "+201012345678", codeHash = "x".repeat(64),
            status = PhoneVerificationStatus.PENDING, expiresAt = fixedNow.minusSeconds(1), createdAt = fixedNow.minusSeconds(600)
        )
        every { challengeRepository.findById("c-expired") } returns Optional.of(expired)
        val gone = assertThrows<ResponseStatusException> { svc.simulateVerify(10L, "c-expired") }
        assertEquals(HttpStatus.GONE, gone.statusCode)
        assertEquals(PhoneVerificationStatus.EXPIRED, expired.status)

        val consumed = PhoneVerificationChallenge(
            id = "c-consumed", userId = 10L, phoneNumber = "+201012345678", codeHash = "x".repeat(64),
            status = PhoneVerificationStatus.CONSUMED, expiresAt = fixedNow.plusSeconds(300), createdAt = fixedNow
        )
        every { challengeRepository.findById("c-consumed") } returns Optional.of(consumed)
        val conflict = assertThrows<ResponseStatusException> { svc.simulateVerify(10L, "c-consumed") }
        assertEquals(HttpStatus.CONFLICT, conflict.statusCode)
    }

    @Test
    fun `MetaWhatsAppVerificationGateway fails fast when required credentials are blank`() {
        assertThrows<IllegalArgumentException> {
            MetaWhatsAppVerificationGateway(validMetaProps.copy(businessPhone = "   "), cloudClient)
        }
        assertThrows<IllegalArgumentException> {
            MetaWhatsAppVerificationGateway(validMetaProps.copy(appSecret = ""), cloudClient)
        }
        assertThrows<IllegalArgumentException> {
            MetaWhatsAppVerificationGateway(validMetaProps.copy(verifyToken = " "), cloudClient)
        }
    }

    @Test
    fun `profile annotations strictly isolate mock gateway and dev controller from prod and whatsapp-live`() {
        val mockProfile = MockWhatsAppVerificationGateway::class.java.getAnnotation(Profile::class.java)
        val devControllerProfile = DevPhoneVerificationController::class.java.getAnnotation(Profile::class.java)
        val metaProfile = MetaWhatsAppVerificationGateway::class.java.getAnnotation(Profile::class.java)

        assertNotNull(mockProfile)
        assertNotNull(devControllerProfile)
        assertNotNull(metaProfile)
        assertArrayEquals(arrayOf("!prod & !whatsapp-live"), mockProfile!!.value)
        assertArrayEquals(arrayOf("!prod & !whatsapp-live"), devControllerProfile!!.value)
        assertArrayEquals(arrayOf("prod | whatsapp-live"), metaProfile!!.value)
    }

    @Test
    fun `verifyAndConsume transitions VERIFIED to CONSUMED and blocks replay or wrong phone`() {
        val challenge = PhoneVerificationChallenge(
            id = "c1", userId = 10L, phoneNumber = "+201012345678", codeHash = "x".repeat(64),
            status = PhoneVerificationStatus.VERIFIED, expiresAt = fixedNow.plusSeconds(300),
            verifiedAt = fixedNow.minusSeconds(60), createdAt = fixedNow.minusSeconds(120)
        )
        every { challengeRepository.findById("c1") } returns Optional.of(challenge)

        val svc = service()

        // Wrong phone rejected before consuming
        val wrongPhone = assertThrows<ResponseStatusException> { svc.verifyAndConsume(10L, "c1", "+201100000000") }
        assertEquals(HttpStatus.BAD_REQUEST, wrongPhone.statusCode)
        assertEquals(PhoneVerificationStatus.VERIFIED, challenge.status)

        // Matching phone consumes challenge
        val verifiedAt = svc.verifyAndConsume(10L, "c1", "+201012345678")
        assertNotNull(verifiedAt)
        assertEquals(PhoneVerificationStatus.CONSUMED, challenge.status)

        // Replay blocked with 409
        val replay = assertThrows<ResponseStatusException> { svc.verifyAndConsume(10L, "c1", "+201012345678") }
        assertEquals(HttpStatus.CONFLICT, replay.statusCode)
    }
}
