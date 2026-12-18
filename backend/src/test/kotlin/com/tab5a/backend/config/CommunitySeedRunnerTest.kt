package com.tab5a.backend.config

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.FollowGraphRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.boot.DefaultApplicationArguments
import java.util.Optional

class CommunitySeedRunnerTest {

    @Test
    fun `run seeds target edges idempotently and reconciles counts`() {
        val usersById = linkedMapOf<Long, User>()
        val target = User(id = 100L, firebaseUid = "real-uid", email = "me@tab5a.com", role = Role.CUSTOMER, name = "Me")
        usersById[100L] = target
        var nextUserId = 1L

        val follows = mutableListOf<UserFollow>()
        var nextFollowId = 1L

        val userRepository = mockk<UserRepository>()
        every { userRepository.findByFirebaseUid(any()) } answers {
            val uid = firstArg<String>()
            Optional.ofNullable(usersById.values.firstOrNull { it.firebaseUid == uid })
        }
        every { userRepository.findByEmailIgnoreCase(any()) } answers {
            val email = firstArg<String>()
            Optional.ofNullable(usersById.values.firstOrNull { it.email.equals(email, ignoreCase = true) })
        }
        every { userRepository.save(any<User>()) } answers {
            val incoming = firstArg<User>()
            val stored = if (incoming.id == 0L) {
                User(
                    id = nextUserId++,
                    firebaseUid = incoming.firebaseUid,
                    email = incoming.email,
                    role = incoming.role,
                    name = incoming.name,
                    handle = incoming.handle,
                    bio = incoming.bio,
                    location = incoming.location,
                    isPrivate = incoming.isPrivate,
                    isVerified = incoming.isVerified
                )
            } else incoming
            usersById[stored.id] = stored
            stored
        }
        every { userRepository.findAllById(any()) } answers {
            firstArg<Iterable<Long>>().mapNotNull { usersById[it] }
        }
        every { userRepository.saveAll(any<Iterable<User>>()) } answers {
            firstArg<Iterable<User>>().toList()
        }

        val followRepo = mockk<FollowGraphRepository>()
        every { followRepo.findByFollowerIdAndFollowingId(any(), any()) } answers {
            val f = firstArg<Long>()
            val t = secondArg<Long>()
            follows.firstOrNull { it.followerId == f && it.followingId == t }
        }
        every { followRepo.save(any<UserFollow>()) } answers {
            val incoming = firstArg<UserFollow>()
            val stored = UserFollow(
                id = nextFollowId++,
                followerId = incoming.followerId,
                followingId = incoming.followingId,
                status = incoming.status
            )
            follows.add(stored)
            stored
        }
        every { followRepo.countByFollowingIdAndStatus(any(), any()) } answers {
            val id = firstArg<Long>()
            val st = secondArg<FollowStatus>()
            follows.count { it.followingId == id && it.status == st }.toLong()
        }
        every { followRepo.countByFollowerIdAndStatus(any(), any()) } answers {
            val id = firstArg<Long>()
            val st = secondArg<FollowStatus>()
            follows.count { it.followerId == id && it.status == st }.toLong()
        }

        val runner = CommunitySeedRunner(userRepository, followRepo, targetEmail = "ME@tab5a.com")
        runner.run(DefaultApplicationArguments())
        val countAfterFirst = follows.size

        runner.run(DefaultApplicationArguments())
        assertEquals(countAfterFirst, follows.size)
        assertEquals(11, usersById.size)
        assertEquals(8, target.followersCount)
        assertEquals(5, target.followingCount)
        assertEquals(2, follows.count { it.followingId == 100L && it.status == FollowStatus.PENDING })
    }
}
