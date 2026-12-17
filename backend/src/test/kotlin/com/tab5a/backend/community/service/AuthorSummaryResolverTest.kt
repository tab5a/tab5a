package com.tab5a.backend.community.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class AuthorSummaryResolverTest {

    private lateinit var userRepository: UserRepository
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var vendorApplicationRepository: VendorApplicationRepository
    private lateinit var imageStorageService: ImageStorageService
    private lateinit var resolver: AuthorSummaryResolver

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        kitchenRepository = mockk()
        vendorApplicationRepository = mockk()
        imageStorageService = mockk()
        every { imageStorageService.resolveUrl(any()) } answers {
            val key = firstArg<String?>()
            key?.let { if (it.startsWith("http")) it else "https://cdn.tab5a/$it" }
        }
        resolver = AuthorSummaryResolver(
            userRepository = userRepository,
            kitchenRepository = kitchenRepository,
            vendorApplicationRepository = vendorApplicationRepository,
            imageStorageService = imageStorageService
        )
    }

    @Test
    fun `customer resolves with null ownedKitchen`() {
        val customer = User(
            id = 1L,
            firebaseUid = "u1",
            email = "salma@tab5a.com",
            name = "Salma",
            handle = "salma_eats",
            profileImageKey = "avatars/1.jpg",
            role = Role.CUSTOMER
        )
        every { kitchenRepository.findAllByOwnerUserIdIn(listOf(1L)) } returns emptyList()

        val summary = resolver.resolveOne(customer)

        assertEquals(1L, summary.id)
        assertEquals("salma_eats", summary.handle)
        assertEquals("https://cdn.tab5a/avatars/1.jpg", summary.profileImageUrl)
        assertNull(summary.ownedKitchen)
        verify(exactly = 0) { vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(any(), any()) }
    }

    @Test
    fun `vendor with active kitchen resolves ownedKitchen from kitchens table`() {
        val vendor = User(id = 2L, firebaseUid = "u2", email = "nadia@tab5a.com", name = "Mama Nadia", role = Role.VENDOR, isVerified = true)
        val kitchen = Kitchen(
            id = 10L,
            ownerUserId = 2L,
            name = "Mama's Kitchen",
            phoneNumber = "01012345678",
            neighborhoodArea = "Smouha",
            primaryCategory = "SAVORY_HOME_FEASTS",
            imageUrl = "https://img/k10.jpg",
            isActive = true
        )
        every { kitchenRepository.findAllByOwnerUserIdIn(listOf(2L)) } returns listOf(kitchen)

        val summary = resolver.resolveOne(vendor)

        assertNotNull(summary.ownedKitchen)
        assertEquals(10L, summary.ownedKitchen?.id)
        assertEquals("Mama's Kitchen", summary.ownedKitchen?.name)
        assertEquals("Smouha", summary.ownedKitchen?.neighborhoodArea)
        assertEquals("https://img/k10.jpg", summary.ownedKitchen?.imageUrl)
        assertTrue(summary.ownedKitchen!!.isActive)
        verify(exactly = 0) { vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(any(), any()) }
    }

    @Test
    fun `vendor without kitchen row falls back to latest approved vendor application`() {
        val vendor = User(id = 3L, firebaseUid = "u3", email = "karim@tab5a.com", name = "Chef Karim", role = Role.VENDOR)
        val newerApp = VendorApplication(
            id = 20L,
            userId = 3L,
            kitchenName = "Karim Grill",
            phoneNumber = "01099999999",
            neighborhoodArea = "Gleem",
            exactAddress = "12 St",
            primaryCategory = CulinaryCategory.CLOUD_KITCHEN,
            status = VendorApplicationStatus.APPROVED
        )
        val olderApp = VendorApplication(
            id = 19L,
            userId = 3L,
            kitchenName = "Old Name",
            phoneNumber = "01099999999",
            neighborhoodArea = "Stanley",
            exactAddress = "10 St",
            primaryCategory = CulinaryCategory.CLOUD_KITCHEN,
            status = VendorApplicationStatus.APPROVED
        )
        every { kitchenRepository.findAllByOwnerUserIdIn(listOf(3L)) } returns emptyList()
        every {
            vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(
                listOf(3L),
                VendorApplicationStatus.APPROVED
            )
        } returns listOf(newerApp, olderApp)

        val summary = resolver.resolveOne(vendor)

        assertNotNull(summary.ownedKitchen)
        assertNull(summary.ownedKitchen?.id)
        assertEquals("Karim Grill", summary.ownedKitchen?.name)
        assertEquals("Gleem", summary.ownedKitchen?.neighborhoodArea)
        assertFalse(summary.ownedKitchen!!.isActive)
    }

    @Test
    fun `vendor with inactive kitchen row does not fall back to approved application`() {
        val vendor = User(id = 4L, firebaseUid = "u4", email = "v4@tab5a.com", name = "Inactive Chef", role = Role.VENDOR)
        val inactiveKitchen = Kitchen(
            id = 11L,
            ownerUserId = 4L,
            name = "Closed Kitchen",
            phoneNumber = "01000000000",
            neighborhoodArea = "Sidi Gaber",
            primaryCategory = "SWEET_DESSERTS",
            isActive = false
        )
        every { kitchenRepository.findAllByOwnerUserIdIn(listOf(4L)) } returns listOf(inactiveKitchen)

        val summary = resolver.resolveOne(vendor)

        assertNull(summary.ownedKitchen)
        verify(exactly = 0) { vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(any(), any()) }
    }

    @Test
    fun `resolveAll returns empty map without querying when input is empty`() {
        val result = resolver.resolveAll(emptyList())

        assertTrue(result.isEmpty())
        verify(exactly = 0) { userRepository.findAllById(any()) }
    }

    @Test
    fun `resolveAll batches queries across mixed users and deduplicates IDs`() {
        val customer = User(id = 1L, firebaseUid = "u1", email = "c@tab5a.com", name = "Customer", role = Role.CUSTOMER)
        val vendorWithKitchen = User(id = 2L, firebaseUid = "u2", email = "v2@tab5a.com", name = "Vendor 2", role = Role.VENDOR)
        val vendorFallback = User(id = 3L, firebaseUid = "u3", email = "v3@tab5a.com", name = "Vendor 3", role = Role.VENDOR)

        every { userRepository.findAllById(listOf(1L, 2L, 3L)) } returns listOf(customer, vendorWithKitchen, vendorFallback)
        every { kitchenRepository.findAllByOwnerUserIdIn(listOf(1L, 2L, 3L)) } returns listOf(
            Kitchen(id = 10L, ownerUserId = 2L, name = "K2", phoneNumber = "010", neighborhoodArea = "Smouha", primaryCategory = "SAVORY_HOME_FEASTS", isActive = true)
        )
        every {
            vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(
                listOf(3L),
                VendorApplicationStatus.APPROVED
            )
        } returns listOf(
            VendorApplication(id = 30L, userId = 3L, kitchenName = "K3", phoneNumber = "010", neighborhoodArea = "Gleem", exactAddress = "1 St", primaryCategory = CulinaryCategory.CLOUD_KITCHEN, status = VendorApplicationStatus.APPROVED)
        )

        val result = resolver.resolveAll(listOf(1L, 2L, 2L, 3L, 1L))

        assertEquals(3, result.size)
        assertNull(result[1L]?.ownedKitchen)
        assertEquals("K2", result[2L]?.ownedKitchen?.name)
        assertEquals("K3", result[3L]?.ownedKitchen?.name)
        verify(exactly = 1) { userRepository.findAllById(any()) }
        verify(exactly = 1) { kitchenRepository.findAllByOwnerUserIdIn(any()) }
        verify(exactly = 1) { vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(any(), any()) }
    }
}
