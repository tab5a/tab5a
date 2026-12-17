package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.FollowActionResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.FollowService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/community/follows")
class FollowController(
    private val followService: FollowService
) {

    @PostMapping("/{targetUserId}")
    fun followUser(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable targetUserId: Long
    ): ResponseEntity<FollowActionResponse> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Follow failed: userId for the current user is null"
        )

        val response = followService.followUser(userId, targetUserId)
        return ResponseEntity.ok(response)
    }

    @DeleteMapping("/{targetUserId}")
    fun unfollowUser(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable targetUserId: Long
    ): ResponseEntity<Void> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Unfollow failed: userId for the current user is null"
        )

        followService.unfollowUser(userId, targetUserId)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/requests/{followerId}/accept")
    fun acceptFollowRequest(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable followerId: Long
    ): ResponseEntity<FollowActionResponse> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Accept follow request failed: userId for the current user is null"
        )

        val response = followService.acceptFollowRequest(userId, followerId)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/requests/{followerId}/reject")
    fun rejectFollowRequest(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable followerId: Long
    ): ResponseEntity<Void> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Reject follow request failed: userId for the current user is null"
        )

        followService.rejectFollowRequest(userId, followerId)
        return ResponseEntity.noContent().build()
    }
}
