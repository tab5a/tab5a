package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.FollowUserDto
import com.tab5a.backend.community.dto.FollowUsersPageResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.FollowGraphRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale

@Service
class FollowGraphService(
    private val userRepository: UserRepository,
    private val followGraphRepository: FollowGraphRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val kitchenRepository: KitchenRepository? = null
) {

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val MAX_PAGE_SIZE = 50
    }

    @Transactional(readOnly = true)
    fun getFollowers(
        viewerId: Long,
        targetUserId: Long,
        query: String? = null,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): FollowUsersPageResponse {
        val target = requireVisibleUser(viewerId, targetUserId)
        requireCanView(viewerId, target)
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val followsPage = followGraphRepository.findFollowers(
            userId = target.id,
            status = FollowStatus.ACCEPTED,
            pattern = toLikePattern(query),
            pageable = pageable
        )
        return toPageResponse(followsPage, viewerId) { it.followerId }
    }

    @Transactional(readOnly = true)
    fun getFollowing(
        viewerId: Long,
        targetUserId: Long,
        query: String? = null,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): FollowUsersPageResponse {
        val target = requireVisibleUser(viewerId, targetUserId)
        requireCanView(viewerId, target)
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val followsPage = followGraphRepository.findFollowing(
            userId = target.id,
            status = FollowStatus.ACCEPTED,
            pattern = toLikePattern(query),
            pageable = pageable
        )
        return toPageResponse(followsPage, viewerId) { it.followingId }
    }

    @Transactional(readOnly = true)
    fun getPendingFollowRequests(
        viewerId: Long,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): FollowUsersPageResponse {
        val me = requireVisibleUser(viewerId, viewerId)
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val followsPage = followGraphRepository.findFollowers(
            userId = me.id,
            status = FollowStatus.PENDING,
            pattern = null,
            pageable = pageable
        )
        return toPageResponse(followsPage, viewerId) { it.followerId }
    }

    @Transactional
    fun removeFollower(currentUserId: Long, followerId: Long) {
        val existing = followGraphRepository.findByFollowerIdAndFollowingId(followerId, currentUserId)
            ?: return
        val wasAccepted = existing.status == FollowStatus.ACCEPTED
        followGraphRepository.delete(existing)
        if (wasAccepted) {
            followGraphRepository.decrementFollowersCount(currentUserId)
            followGraphRepository.decrementFollowingCount(followerId)
            kitchenRepository?.decrementFollowerCount(currentUserId)
        }
    }

    private fun toPageResponse(
        followsPage: Page<UserFollow>,
        viewerId: Long,
        otherUserIdSelector: (UserFollow) -> Long
    ): FollowUsersPageResponse {
        val rows = followsPage.content
        if (rows.isEmpty()) {
            return FollowUsersPageResponse(
                content = emptyList(),
                page = followsPage.number,
                size = followsPage.size,
                totalElements = followsPage.totalElements,
                totalPages = followsPage.totalPages,
                hasNext = followsPage.hasNext()
            )
        }

        val otherIds = rows.map(otherUserIdSelector).distinct()
        val authorsById = authorSummaryResolver.resolveAll(otherIds)
        val usersById = userRepository.findAllById(otherIds).associateBy { it.id }

        val nonSelfIds = otherIds.filter { it != viewerId }
        val outgoingByTarget = if (nonSelfIds.isEmpty()) {
            emptyMap()
        } else {
            followGraphRepository.findAllByFollowerIdAndFollowingIdIn(viewerId, nonSelfIds)
                .associateBy { it.followingId }
        }
        val incomingFollowerIds = if (nonSelfIds.isEmpty()) {
            emptySet()
        } else {
            followGraphRepository.findFollowerIdsByFollowerIdInAndFollowingIdAndStatus(
                followerIds = nonSelfIds,
                followingId = viewerId,
                status = FollowStatus.ACCEPTED
            ).toHashSet()
        }

        val content = rows.mapNotNull { follow ->
            val otherId = otherUserIdSelector(follow)
            val author = authorsById[otherId] ?: return@mapNotNull null
            val isMe = otherId == viewerId
            val statusByMe = if (isMe) {
                null
            } else {
                outgoingByTarget[otherId]?.status
                    ?.takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                    ?.name
            }
            FollowUserDto(
                user = author,
                bio = usersById[otherId]?.bio?.trim()?.takeIf { it.isNotEmpty() },
                isMe = isMe,
                followStatusByMe = statusByMe,
                followsMe = !isMe && otherId in incomingFollowerIds,
                followedAt = follow.createdAt
            )
        }

        return FollowUsersPageResponse(
            content = content,
            page = followsPage.number,
            size = followsPage.size,
            totalElements = followsPage.totalElements,
            totalPages = followsPage.totalPages,
            hasNext = followsPage.hasNext()
        )
    }

    private fun requireVisibleUser(viewerId: Long, targetUserId: Long): User {
        val user = userRepository.findById(targetUserId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "PROFILE_NOT_FOUND",
                message = "Profile not found for user $targetUserId"
            )
        }
        if (user.isDeleted || (user.isBanned && viewerId != user.id)) {
            throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "PROFILE_NOT_FOUND",
                message = "Profile not found for user $targetUserId"
            )
        }
        return user
    }

    private fun requireCanView(viewerId: Long, target: User) {
        if (viewerId == target.id || !target.isPrivate) return
        val accepted = followGraphRepository.existsByFollowerIdAndFollowingIdAndStatus(
            followerId = viewerId,
            followingId = target.id,
            status = FollowStatus.ACCEPTED
        )
        if (!accepted) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "PROFILE_PRIVATE",
                message = "This account is private"
            )
        }
    }

    private fun toLikePattern(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val escaped = trimmed
            .lowercase(Locale.ROOT)
            .replace("!", "!!")
            .replace("%", "!%")
            .replace("_", "!_")
        return "%$escaped%"
    }
}
