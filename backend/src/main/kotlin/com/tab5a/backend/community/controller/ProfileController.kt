package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.HandleAvailabilityResponse
import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.PublicProfileResponse
import com.tab5a.backend.community.dto.UpdateProfilePrivacyRequest
import com.tab5a.backend.community.dto.UpdateProfileRequest
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.ProfileService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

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

    @PatchMapping("/me")
    fun updateMyProfile(
        @CurrentUser currentUser: AuthenticatedUser,
        @Valid @RequestBody request: UpdateProfileRequest
    ): ResponseEntity<UserProfileResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.updateProfile(userId, request))
    }

    @GetMapping("/handle-availability")
    fun checkHandleAvailability(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam handle: String
    ): ResponseEntity<HandleAvailabilityResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.checkHandleAvailability(userId, handle))
    }

    @PutMapping("/me/avatar", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadMyAvatar(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestPart("file") file: MultipartFile
    ): ResponseEntity<UserProfileResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.updateAvatar(userId, file))
    }

    @DeleteMapping("/me/avatar")
    fun removeMyAvatar(
        @CurrentUser currentUser: AuthenticatedUser
    ): ResponseEntity<UserProfileResponse> {
        val userId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.removeAvatar(userId))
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

    @GetMapping("/{userId}")
    fun getPublicProfile(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable userId: Long
    ): ResponseEntity<PublicProfileResponse> {
        val viewerId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.getPublicProfile(viewerId, userId))
    }

    @GetMapping("/{userId}/posts")
    fun getUserPosts(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable userId: Long,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${ProfileService.DEFAULT_PAGE_SIZE}") size: Int
    ): ResponseEntity<PostsPageResponse> {
        val viewerId = requireUserId(currentUser)
        return ResponseEntity.ok(profileService.getUserPosts(viewerId, userId, page, size))
    }

    private fun requireUserId(currentUser: AuthenticatedUser): Long =
        currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Profile request failed: userId for the current user is null"
        )
}
