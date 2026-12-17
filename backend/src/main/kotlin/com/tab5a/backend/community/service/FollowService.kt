package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.FollowActionResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class FollowService(
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository
) {

    @Transactional
    fun followUser(currentUserId: Long, targetUserId: Long): FollowActionResponse {
        if (currentUserId == targetUserId) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "CANNOT_FOLLOW_SELF",
                message = "Follow failed: you cannot follow yourself"
            )
        }

        val currentUser = userRepository.findById(currentUserId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "USER_NOT_FOUND",
                message = "Follow failed: user with id $currentUserId was not found"
            )
        }

        val targetUser = userRepository.findById(targetUserId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "TARGET_USER_NOT_FOUND",
                message = "Follow failed: target user with id $targetUserId was not found"
            )
        }

        if (targetUser.isDeleted || targetUser.isBanned) {
            throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "TARGET_USER_UNAVAILABLE",
                message = "Follow failed: target user is not available"
            )
        }

        val existing = userFollowRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId)
        if (existing != null && (existing.status == FollowStatus.ACCEPTED || existing.status == FollowStatus.PENDING)) {
            return FollowActionResponse(
                followerId = currentUserId,
                followingId = targetUserId,
                status = existing.status
            )
        }

        val newStatus = if (targetUser.isPrivate) FollowStatus.PENDING else FollowStatus.ACCEPTED

        val savedFollow = if (existing != null) {
            // كان REJECTED قبل كده، فنحدّث نفس الصف
            existing.status = newStatus
            existing.updatedAt = Instant.now()
            userFollowRepository.save(existing)
        } else {
            userFollowRepository.save(
                UserFollow(
                    followerId = currentUserId,
                    followingId = targetUserId,
                    status = newStatus
                )
            )
        }

        if (newStatus == FollowStatus.ACCEPTED) {
            currentUser.followingCount += 1
            targetUser.followersCount += 1
            userRepository.saveAll(listOf(currentUser, targetUser))
        }

        return FollowActionResponse(
            followerId = savedFollow.followerId,
            followingId = savedFollow.followingId,
            status = savedFollow.status
        )
    }

    @Transactional
    fun unfollowUser(currentUserId: Long, targetUserId: Long) {
        val existing = userFollowRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId)
            ?: return

        val wasAccepted = existing.status == FollowStatus.ACCEPTED
        userFollowRepository.delete(existing)

        if (wasAccepted) {
            val currentUser = userRepository.findById(currentUserId).orElse(null)
            val targetUser = userRepository.findById(targetUserId).orElse(null)

            if (currentUser != null) {
                currentUser.followingCount = (currentUser.followingCount - 1).coerceAtLeast(0)
                userRepository.save(currentUser)
            }
            if (targetUser != null) {
                targetUser.followersCount = (targetUser.followersCount - 1).coerceAtLeast(0)
                userRepository.save(targetUser)
            }
        }
    }

    @Transactional
    fun acceptFollowRequest(currentUserId: Long, followerId: Long): FollowActionResponse {
        val followRequest = userFollowRepository.findByFollowerIdAndFollowingId(followerId, currentUserId)
            ?: throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "FOLLOW_REQUEST_NOT_FOUND",
                message = "Accept failed: no follow request found from user $followerId"
            )

        if (followRequest.status != FollowStatus.PENDING) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "FOLLOW_REQUEST_NOT_PENDING",
                message = "Accept failed: follow request is already ${followRequest.status}"
            )
        }

        followRequest.status = FollowStatus.ACCEPTED
        followRequest.updatedAt = Instant.now()
        userFollowRepository.save(followRequest)

        val follower = userRepository.findById(followerId).orElse(null)
        val currentUser = userRepository.findById(currentUserId).orElse(null)

        if (follower != null) {
            follower.followingCount += 1
            userRepository.save(follower)
        }
        if (currentUser != null) {
            currentUser.followersCount += 1
            userRepository.save(currentUser)
        }

        return FollowActionResponse(
            followerId = followRequest.followerId,
            followingId = followRequest.followingId,
            status = followRequest.status
        )
    }

    @Transactional
    fun rejectFollowRequest(currentUserId: Long, followerId: Long) {
        val followRequest = userFollowRepository.findByFollowerIdAndFollowingId(followerId, currentUserId)
            ?: throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "FOLLOW_REQUEST_NOT_FOUND",
                message = "Reject failed: no follow request found from user $followerId"
            )

        if (followRequest.status != FollowStatus.PENDING) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "FOLLOW_REQUEST_NOT_PENDING",
                message = "Reject failed: follow request is already ${followRequest.status}"
            )
        }

        followRequest.status = FollowStatus.REJECTED
        followRequest.updatedAt = Instant.now()
        userFollowRepository.save(followRequest)
    }
}
