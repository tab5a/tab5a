package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.math.BigDecimal

class CommunitySearchServiceTest {

    private val userRepository: UserRepository = mockk()
    private val kitchenRepository: KitchenRepository = mockk()
    private val authorSummaryResolver: AuthorSummaryResolver = mockk()
    private val userFollowRepository: UserFollowRepository = mockk()
    private val imageStorageService: ImageStorageService = mockk()

    private val service = CommunitySearchService(
        userRepository = userRepository,
        kitchenRepository = kitchenRepository,
        authorSummaryResolver = authorSummaryResolver,
        userFollowRepository = userFollowRepository,
        imageStorageService = imageStorageService
    )

    @Test
    fun `blank query returns empty without querying repositories`() {
        val users = service.searchUsers(1L, "   ")
        val kitchens = service.searchKitchens(1L, "")

        assertTrue(users.content.isEmpty())
        assertTrue(kitchens.content.isEmpty())
        verify(exactly = 0) { userRepository.searchCommunityUsers(any(), any()) }
        verify(exactly = 0) { kitchenRepository.searchCommunityKitchens(any(), any()) }
    }

    @Test
    fun `searchUsers escapes wildcards and batches summaries and follow statuses`() {
        val me = User(id = 1L, firebaseUid = "u1", email = "a@b.com", name = "50% Chef", role = Role.CUSTOMER)
        val other = User(id = 2L, firebaseUid = "u2", email = "c@d.com", name = "50_Baker", role = Role.VENDOR, isVerified = true)
        every { userRepository.searchCommunityUsers("%50!%!_%", any()) } returns
            PageImpl(listOf(me, other), PageRequest.of(0, 15), 2)
        every { authorSummaryResolver.resolveAll(listOf(1L, 2L)) } returns mapOf(
            1L to AuthorSummaryDto(1L, "50% Chef", null, Role.CUSTOMER, null, false, null),
            2L to AuthorSummaryDto(2L, "50_Baker", "baker", Role.VENDOR, "https://cdn/2.jpg", true, null)
        )
        every { userFollowRepository.findAllByFollowerIdAndFollowingIdIn(1L, listOf(2L)) } returns listOf(
            UserFollow(id = 9L, followerId = 1L, followingId = 2L, status = FollowStatus.ACCEPTED)
        )
        every { imageStorageService.resolveUrl(null) } returns null

        val result = service.searchUsers(1L, "50%_")
        assertEquals(2, result.content.size)
        assertTrue(result.content[0].isMe)
        assertFalse(result.content[1].isMe)
        assertEquals("ACCEPTED", result.content[1].followStatusByMe)
        verify(exactly = 1) { authorSummaryResolver.resolveAll(listOf(1L, 2L)) }
    }

    @Test
    fun `searchKitchens returns resolved images, verified flag, isOwnKitchen, and follow status`() {
        val k1 = Kitchen(
            id = 50L,
            ownerUserId = 2L,
            name = "Mama Kitchen",
            phoneNumber = "01000000000",
            neighborhoodArea = "Maadi",
            primaryCategory = "SAVORY_HOME_FEASTS",
            imageUrl = "kitchen-images/50.jpg",
            rating = BigDecimal("4.80"),
            ratingCount = 24,
            followerCount = 120
        )
        every { kitchenRepository.searchCommunityKitchens("%mama%", any()) } returns
            PageImpl(listOf(k1), PageRequest.of(0, 15), 1)
        every { userRepository.findAllById(listOf(2L)) } returns listOf(
            User(id = 2L, firebaseUid = "u2", email = "v@b.com", name = "Chef", role = Role.VENDOR, isVerified = true)
        )
        every { userFollowRepository.findAllByFollowerIdAndFollowingIdIn(1L, listOf(2L)) } returns listOf(
            UserFollow(id = 8L, followerId = 1L, followingId = 2L, status = FollowStatus.PENDING)
        )
        every { imageStorageService.resolveUrl("kitchen-images/50.jpg") } returns "https://cdn/50.jpg"

        val result = service.searchKitchens(1L, "Mama")
        val item = result.content.single()
        assertEquals("Mama Kitchen", item.name)
        assertEquals("https://cdn/50.jpg", item.imageUrl)
        assertTrue(item.isVerified)
        assertFalse(item.isOwnKitchen)
        assertEquals("PENDING", item.followStatusByMe)
        assertEquals(4.8, item.rating, 0.001)
    }

    @Test
    fun `searchMentions strips leading at, interleaves users and kitchens, and caps limit at 8`() {
        val users = (1..6).map { i ->
            User(id = i.toLong(), firebaseUid = "u$i", email = "u$i@t.com", name = "Sara $i", handle = "sara_$i")
        }
        val kitchens = (1..6).map { i ->
            Kitchen(
                id = (100 + i).toLong(),
                ownerUserId = 1L,
                name = "Sara Kitchen $i",
                phoneNumber = "01000000000",
                neighborhoodArea = "Maadi",
                primaryCategory = "SAVORY_HOME_FEASTS",
                rating = BigDecimal("4.5")
            )
        }
        every { userRepository.searchCommunityUsers("%sara%", any()) } returns PageImpl(users, PageRequest.of(0, 8), 6)
        every { kitchenRepository.searchCommunityKitchens("%sara%", any()) } returns PageImpl(kitchens, PageRequest.of(0, 8), 6)
        every { authorSummaryResolver.resolveAll(any()) } returns users.associate { u ->
            u.id to AuthorSummaryDto(u.id, u.name, u.handle, Role.CUSTOMER, null, false, null)
        }
        every { userRepository.findAllById(listOf(1L)) } returns listOf(users.first())
        every { imageStorageService.resolveUrl(null) } returns null

        val results = service.searchMentions(viewerUserId = 1L, query = "@Sara", limit = 25)
        assertEquals(8, results.size)
        assertEquals("USER", results[0].targetType)
        assertEquals("sara_1", results[0].insertLabel)
        assertEquals("KITCHEN", results[1].targetType)
        assertEquals("Sara Kitchen 1", results[1].insertLabel)
    }
}
