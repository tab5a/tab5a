package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.FollowActionResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class FollowService(
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository,
    private val kitchenRepository: KitchenRepository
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

        if (!userRepository.existsById(currentUserId)) {
            throw CommunityException(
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
        val now = Instant.now()

        val activated = if (existing != null && existing.status == FollowStatus.REJECTED) {
            userFollowRepository.transitionStatus(
                followerId = currentUserId,
                followingId = targetUserId,
                expectedStatus = FollowStatus.REJECTED,
                nextStatus = newStatus,
                now = now
            ) > 0
        } else {
            userFollowRepository.insertIgnore(
                followerId = currentUserId,
                followingId = targetUserId,
                status = newStatus.name,
                now = now
            ) > 0
        }

        if (activated && newStatus == FollowStatus.ACCEPTED) {
            userFollowRepository.incrementFollowingCount(currentUserId)
            userFollowRepository.incrementFollowersCount(targetUserId)
            kitchenRepository.incrementFollowerCount(targetUserId)
        }

        val resolvedStatus = if (activated) {
            newStatus
        } else {
            userFollowRepository.findByFollowerIdAndFollowingId(currentUserId, targetUserId)?.status ?: newStatus
        }

        return FollowActionResponse(
            followerId = currentUserId,
            followingId = targetUserId,
            status = resolvedStatus
        )
    }

    @Transactional
    fun unfollowUser(currentUserId: Long, targetUserId: Long) {
        val deletedAccepted = userFollowRepository.deletePairWithStatus(
            followerId = currentUserId,
            followingId = targetUserId,
            status = FollowStatus.ACCEPTED
        )
        if (deletedAccepted > 0) {
            userFollowRepository.decrementFollowingCount(currentUserId)
            userFollowRepository.decrementFollowersCount(targetUserId)
            kitchenRepository.decrementFollowerCount(targetUserId)
            return
        }
        // Remove any remaining PENDING or REJECTED row without touching counters.
        userFollowRepository.deletePair(currentUserId, targetUserId)
    }

    @Transactional
    fun acceptFollowRequest(currentUserId: Long, followerId: Long): FollowActionResponse {
        val followRequest = userFollowRepository.findByFollowerIdAndFollowingId(followerId, currentUserId)
            ?: throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "FOLLOW_REQUEST_NOT_FOUND",
                message = "Accept failed: no follow request found from user $followerId"
            )

        if (followRequest.status == FollowStatus.ACCEPTED) {
            return FollowActionResponse(
                followerId = followRequest.followerId,
                followingId = followRequest.followingId,
                status = FollowStatus.ACCEPTED
            )
        }

        if (followRequest.status != FollowStatus.PENDING) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "FOLLOW_REQUEST_NOT_PENDING",
                message = "Accept failed: follow request is already ${followRequest.status}"
            )
        }

        val updated = userFollowRepository.transitionStatus(
            followerId = followerId,
            followingId = currentUserId,
            expectedStatus = FollowStatus.PENDING,
            nextStatus = FollowStatus.ACCEPTED,
            now = Instant.now()
        )

        if (updated > 0) {
            userFollowRepository.incrementFollowingCount(followerId)
            userFollowRepository.incrementFollowersCount(currentUserId)
            kitchenRepository.incrementFollowerCount(currentUserId)
        }

        return FollowActionResponse(
            followerId = followerId,
            followingId = currentUserId,
            status = FollowStatus.ACCEPTED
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

        if (followRequest.status == FollowStatus.REJECTED) {
            return
        }

        if (followRequest.status != FollowStatus.PENDING) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "FOLLOW_REQUEST_NOT_PENDING",
                message = "Reject failed: follow request is already ${followRequest.status}"
            )
        }

        userFollowRepository.transitionStatus(
            followerId = followerId,
            followingId = currentUserId,
            expectedStatus = FollowStatus.PENDING,
            nextStatus = FollowStatus.REJECTED,
            now = Instant.now()
        )
    }
}
