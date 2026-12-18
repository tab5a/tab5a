package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.FollowGraphRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.Optional

class FollowGraphServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var followGraphRepository: FollowGraphRepository
    private lateinit var authorSummaryResolver: AuthorSummaryResolver
    private lateinit var service: FollowGraphService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        followGraphRepository = mockk()
        authorSummaryResolver = mockk()
        service = FollowGraphService(userRepository, followGraphRepository, authorSummaryResolver)
    }

    private fun user(id: Long, isPrivate: Boolean = false, bio: String? = "Bio $id") = User(
        id = id, firebaseUid = "uid-$id", email = "u$id@tab5a.com", name = "User $id",
        handle = "user_$id", bio = bio, isPrivate = isPrivate
    )

    private fun summary(id: Long) = AuthorSummaryDto(
        id = id, name = "User $id", handle = "user_$id", role = Role.CUSTOMER,
        profileImageUrl = null, isVerified = false, ownedKitchen = null
    )

    @Test
    fun `getFollowers returns paginated items with batched relationship flags and escaped query`() {
        val target = user(2L)
        val follower = user(3L, bio = "Home chef")
        val row = UserFollow(id = 10L, followerId = 3L, followingId = 2L, status = FollowStatus.ACCEPTED, createdAt = Instant.parse("2026-12-01T10:00:00Z"))
        every { userRepository.findById(2L) } returns Optional.of(target)
        every {
            followGraphRepository.findFollowers(2L, FollowStatus.ACCEPTED, "%a!%b!_c%", PageRequest.of(0, 20))
        } returns PageImpl(listOf(row), PageRequest.of(0, 20), 1)
        every { authorSummaryResolver.resolveAll(listOf(3L)) } returns mapOf(3L to summary(3L))
        every { userRepository.findAllById(listOf(3L)) } returns listOf(follower)
        every { followGraphRepository.findAllByFollowerIdAndFollowingIdIn(1L, listOf(3L)) } returns listOf(
            UserFollow(followerId = 1L, followingId = 3L, status = FollowStatus.ACCEPTED)
        )
        every {
            followGraphRepository.findFollowerIdsByFollowerIdInAndFollowingIdAndStatus(listOf(3L), 1L, FollowStatus.ACCEPTED)
        } returns listOf(3L)

        val page = service.getFollowers(viewerId = 1L, targetUserId = 2L, query = "A%B_C", page = 0, size = 20)

        assertEquals(1, page.content.size)
        val item = page.content.single()
        assertEquals("Home chef", item.bio)
        assertEquals("ACCEPTED", item.followStatusByMe)
        assertTrue(item.followsMe)
        assertFalse(item.isMe)
    }

    @Test
    fun `getFollowers rejects non-follower on private account with 403`() {
        every { userRepository.findById(2L) } returns Optional.of(user(2L, isPrivate = true))
        every { followGraphRepository.existsByFollowerIdAndFollowingIdAndStatus(1L, 2L, FollowStatus.ACCEPTED) } returns false

        val ex = assertThrows(CommunityException::class.java) {
            service.getFollowers(viewerId = 1L, targetUserId = 2L)
        }
        assertEquals(HttpStatus.FORBIDDEN, ex.status)
        assertEquals("PROFILE_PRIVATE", ex.code)
    }

    @Test
    fun `getPendingFollowRequests returns pending incoming rows`() {
        every { userRepository.findById(1L) } returns Optional.of(user(1L))
        val row = UserFollow(id = 11L, followerId = 4L, followingId = 1L, status = FollowStatus.PENDING)
        every {
            followGraphRepository.findFollowers(1L, FollowStatus.PENDING, null, PageRequest.of(0, 20))
        } returns PageImpl(listOf(row), PageRequest.of(0, 20), 1)
        every { authorSummaryResolver.resolveAll(listOf(4L)) } returns mapOf(4L to summary(4L))
        every { userRepository.findAllById(listOf(4L)) } returns listOf(user(4L))
        every { followGraphRepository.findAllByFollowerIdAndFollowingIdIn(1L, listOf(4L)) } returns emptyList()
        every { followGraphRepository.findFollowerIdsByFollowerIdInAndFollowingIdAndStatus(listOf(4L), 1L, FollowStatus.ACCEPTED) } returns emptyList()

        val result = service.getPendingFollowRequests(1L)
        assertEquals(listOf(4L), result.content.map { it.user.id })
    }

    @Test
    fun `removeFollower decrements counters only when ACCEPTED and is idempotent`() {
        val accepted = UserFollow(id = 20L, followerId = 5L, followingId = 1L, status = FollowStatus.ACCEPTED)
        every { followGraphRepository.findByFollowerIdAndFollowingId(5L, 1L) } returns accepted
        every { followGraphRepository.delete(accepted) } just runs
        every { followGraphRepository.decrementFollowersCount(1L) } returns 1
        every { followGraphRepository.decrementFollowingCount(5L) } returns 1

        service.removeFollower(currentUserId = 1L, followerId = 5L)
        verify(exactly = 1) { followGraphRepository.decrementFollowersCount(1L) }
        verify(exactly = 1) { followGraphRepository.decrementFollowingCount(5L) }

        val pending = UserFollow(id = 21L, followerId = 6L, followingId = 1L, status = FollowStatus.PENDING)
        every { followGraphRepository.findByFollowerIdAndFollowingId(6L, 1L) } returns pending
        every { followGraphRepository.delete(pending) } just runs

        service.removeFollower(currentUserId = 1L, followerId = 6L)
        verify(exactly = 0) { followGraphRepository.decrementFollowingCount(6L) }

        every { followGraphRepository.findByFollowerIdAndFollowingId(7L, 1L) } returns null
        service.removeFollower(currentUserId = 1L, followerId = 7L)
    }
}
