package com.tab5a.backend.community.service

import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.util.Optional

class FollowServiceTest {

    private val userFollowRepository: UserFollowRepository = mockk(relaxed = true)
    private val userRepository: UserRepository = mockk(relaxed = true)
    private val kitchenRepository: KitchenRepository = mockk(relaxed = true)

    private val service = FollowService(userFollowRepository, userRepository, kitchenRepository)

    private fun user(id: Long, isPrivate: Boolean = false, role: Role = Role.CUSTOMER) = User(
        id = id,
        firebaseUid = "uid-$id",
        email = "u$id@tab5a.com",
        name = "User $id",
        role = role,
        isPrivate = isPrivate
    )

    @Test
    fun `followUser rejects self-follow with 400`() {
        val ex = assertThrows(CommunityException::class.java) {
            service.followUser(1L, 1L)
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.status)
        assertEquals("CANNOT_FOLLOW_SELF", ex.code)
    }

    @Test
    fun `followUser on public vendor increments user and kitchen follower counts`() {
        every { userRepository.existsById(1L) } returns true
        every { userRepository.findById(2L) } returns Optional.of(user(2L, isPrivate = false, role = Role.VENDOR))
        every { userFollowRepository.findByFollowerIdAndFollowingId(1L, 2L) } returns null
        every { userFollowRepository.insertIgnore(1L, 2L, "ACCEPTED", any()) } returns 1

        val result = service.followUser(1L, 2L)

        assertEquals(FollowStatus.ACCEPTED, result.status)
        verify(exactly = 1) { userFollowRepository.incrementFollowingCount(1L) }
        verify(exactly = 1) { userFollowRepository.incrementFollowersCount(2L) }
        verify(exactly = 1) { kitchenRepository.incrementFollowerCount(2L) }
    }

    @Test
    fun `followUser is idempotent when concurrent insertIgnore returns 0`() {
        every { userRepository.existsById(1L) } returns true
        every { userRepository.findById(2L) } returns Optional.of(user(2L, isPrivate = false))
        every { userFollowRepository.findByFollowerIdAndFollowingId(1L, 2L) } returnsMany listOf(
            null,
            UserFollow(id = 9L, followerId = 1L, followingId = 2L, status = FollowStatus.ACCEPTED)
        )
        every { userFollowRepository.insertIgnore(1L, 2L, "ACCEPTED", any()) } returns 0

        val result = service.followUser(1L, 2L)

        assertEquals(FollowStatus.ACCEPTED, result.status)
        verify(exactly = 0) { userFollowRepository.incrementFollowingCount(any()) }
        verify(exactly = 0) { userFollowRepository.incrementFollowersCount(any()) }
        verify(exactly = 0) { kitchenRepository.incrementFollowerCount(any()) }
    }

    @Test
    fun `followUser on private account creates PENDING without incrementing counters`() {
        every { userRepository.existsById(1L) } returns true
        every { userRepository.findById(3L) } returns Optional.of(user(3L, isPrivate = true))
        every { userFollowRepository.findByFollowerIdAndFollowingId(1L, 3L) } returns null
        every { userFollowRepository.insertIgnore(1L, 3L, "PENDING", any()) } returns 1

        val result = service.followUser(1L, 3L)

        assertEquals(FollowStatus.PENDING, result.status)
        verify(exactly = 0) { userFollowRepository.incrementFollowingCount(any()) }
        verify(exactly = 0) { userFollowRepository.incrementFollowersCount(any()) }
    }

    @Test
    fun `unfollowUser decrements counters only when an ACCEPTED row was deleted`() {
        every { userFollowRepository.deletePairWithStatus(1L, 2L, FollowStatus.ACCEPTED) } returns 1

        service.unfollowUser(1L, 2L)

        verify(exactly = 1) { userFollowRepository.decrementFollowingCount(1L) }
        verify(exactly = 1) { userFollowRepository.decrementFollowersCount(2L) }
        verify(exactly = 1) { kitchenRepository.decrementFollowerCount(2L) }

        every { userFollowRepository.deletePairWithStatus(1L, 3L, FollowStatus.ACCEPTED) } returns 0
        every { userFollowRepository.deletePair(1L, 3L) } returns 1

        service.unfollowUser(1L, 3L)

        verify(exactly = 0) { userFollowRepository.decrementFollowersCount(3L) }
    }

    @Test
    fun `acceptFollowRequest transitions PENDING to ACCEPTED and is idempotent on repeat`() {
        every { userFollowRepository.findByFollowerIdAndFollowingId(1L, 3L) } returns
            UserFollow(id = 4L, followerId = 1L, followingId = 3L, status = FollowStatus.PENDING)
        every {
            userFollowRepository.transitionStatus(1L, 3L, FollowStatus.PENDING, FollowStatus.ACCEPTED, any())
        } returns 1

        val accepted = service.acceptFollowRequest(3L, 1L)
        assertEquals(FollowStatus.ACCEPTED, accepted.status)
        verify(exactly = 1) { userFollowRepository.incrementFollowingCount(1L) }
        verify(exactly = 1) { userFollowRepository.incrementFollowersCount(3L) }
        verify(exactly = 1) { kitchenRepository.incrementFollowerCount(3L) }

        every { userFollowRepository.findByFollowerIdAndFollowingId(1L, 3L) } returns
            UserFollow(id = 4L, followerId = 1L, followingId = 3L, status = FollowStatus.ACCEPTED)
        val repeat = service.acceptFollowRequest(3L, 1L)
        assertEquals(FollowStatus.ACCEPTED, repeat.status)
        verify(exactly = 1) { userFollowRepository.incrementFollowersCount(3L) }
    }
}
