package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.UpdateProfilePrivacyRequest
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.ProfileService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/profiles")
class ProfileController(
    private val profileService: ProfileService
) {

    @GetMapping("/me")
    fun getMyProfile(
        @CurrentUser currentUser: AuthenticatedUser
    ): ResponseEntity<UserProfileResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.getMyProfile(userId))
    }

    @GetMapping("/me/posts")
    fun getMyPosts(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${ProfileService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<PostsPageResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.getMyPosts(userId, page, size))
    }

    @GetMapping("/me/saved-posts")
    fun getMySavedPosts(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${ProfileService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<PostsPageResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.getMySavedPosts(userId, page, size))
    }

    @PatchMapping("/me/privacy")
    fun updatePrivacy(
        @CurrentUser currentUser: AuthenticatedUser,
        @Valid @RequestBody request: UpdateProfilePrivacyRequest
    ): ResponseEntity<UserProfileResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.updatePrivacy(userId, request.isPrivate))
    }

    private fun requireUserId(currentUser: AuthenticatedUser): Long =
        currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Profile request failed: userId for the current user is null"
        )
}
