package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.UploadedPostImageResponse
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.PostService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/community/posts")
class PostController(
    private val postService: PostService
) {

    @PostMapping("/images", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadPostImages(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestPart("files") files: List<MultipartFile>
    ): ResponseEntity<List<UploadedPostImageResponse>> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Upload post images failed: userId for the current user is null"
        )

        val uploaded = postService.uploadPostImages(userId, files)
        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded)
    }

    @PostMapping
    fun createPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @Valid @RequestBody request: CreatePostRequest
    ): ResponseEntity<PostResponse> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Create post failed: userId for the current user is null"
        )

        val createdPost = postService.createPost(userId, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(createdPost)
    }

    @DeleteMapping("/{postId}")
    fun deletePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<Void> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Delete post failed: userId for the current user is null"
        )
        postService.deletePost(userId, postId)
        return ResponseEntity.noContent().build()
    }

    @PutMapping("/{postId}")
    fun updatePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @Valid @RequestBody request: UpdatePostRequest
    ): ResponseEntity<PostResponse> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Update post failed: userId for the current user is null"
        )

        val updatedPost = postService.updatePost(userId, postId, request)
        return ResponseEntity.ok(updatedPost)
    }


    @GetMapping("/{postId}")
    fun getPostById(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<PostResponse> {
        val post = postService.getPostById(postId, currentUser.userId)
        return ResponseEntity.ok(post)
    }

}
