package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.FollowUsersPageResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.FollowGraphService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/profiles")
class FollowGraphController(
    private val followGraphService: FollowGraphService
) {

    @GetMapping("/{userId}/followers")
    fun getFollowers(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable userId: Long,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${FollowGraphService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<FollowUsersPageResponse> {
        val viewerId = requireUserId(currentUser)
        return ResponseEntity.ok(followGraphService.getFollowers(viewerId, userId, q, page, size))
    }

    @GetMapping("/{userId}/following")
    fun getFollowing(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable userId: Long,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${FollowGraphService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<FollowUsersPageResponse> {
        val viewerId = requireUserId(currentUser)
        return ResponseEntity.ok(followGraphService.getFollowing(viewerId, userId, q, page, size))
    }

    @GetMapping("/me/follow-requests")
    fun getPendingFollowRequests(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${FollowGraphService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<FollowUsersPageResponse> {
        val viewerId = requireUserId(currentUser)
        return ResponseEntity.ok(followGraphService.getPendingFollowRequests(viewerId, page, size))
    }

    @DeleteMapping("/me/followers/{followerId}")
    fun removeFollower(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable followerId: Long
    ): ResponseEntity<Void> {
        val viewerId = requireUserId(currentUser)
        followGraphService.removeFollower(viewerId, followerId)
        return ResponseEntity.noContent().build()
    }

    private fun requireUserId(currentUser: AuthenticatedUser): Long =
        currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Follow request failed: userId for the current user is null"
        )
}
