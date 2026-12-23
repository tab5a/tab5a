package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.BookmarkStatusResponse
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.DeleteCommentResponse
import com.tab5a.backend.community.dto.LikeStatusResponse
import com.tab5a.backend.community.dto.PagedCommentsResponse
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.dto.RepostStatusResponse
import com.tab5a.backend.community.dto.UpdateCommentRequest
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.PostInteractionService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/community")
class PostInteractionController(
    private val postInteractionService: PostInteractionService
) {

    @PostMapping("/posts/{postId}/like")
    fun likePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<LikeStatusResponse> =
        ResponseEntity.ok(postInteractionService.likePost(requireUserId(currentUser), postId))

    @DeleteMapping("/posts/{postId}/like")
    fun unlikePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<LikeStatusResponse> =
        ResponseEntity.ok(postInteractionService.unlikePost(requireUserId(currentUser), postId))

    @PostMapping("/posts/{postId}/bookmark")
    fun bookmarkPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<BookmarkStatusResponse> =
        ResponseEntity.ok(postInteractionService.bookmarkPost(requireUserId(currentUser), postId))

    @DeleteMapping("/posts/{postId}/bookmark")
    fun unbookmarkPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<BookmarkStatusResponse> =
        ResponseEntity.ok(postInteractionService.unbookmarkPost(requireUserId(currentUser), postId))

    @GetMapping("/bookmarks")
    fun getBookmarkedPosts(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<PagedFeedResponse> =
        ResponseEntity.ok(postInteractionService.getBookmarkedPosts(requireUserId(currentUser), page, size))

    @PostMapping("/posts/{postId}/repost")
    fun repostPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<RepostStatusResponse> =
        ResponseEntity.ok(postInteractionService.repostPost(requireUserId(currentUser), postId))

    @DeleteMapping("/posts/{postId}/repost")
    fun unrepostPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<RepostStatusResponse> =
        ResponseEntity.ok(postInteractionService.unrepostPost(requireUserId(currentUser), postId))

    @GetMapping("/posts/{postId}/comments")
    fun getPostComments(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<PagedCommentsResponse> =
        ResponseEntity.ok(postInteractionService.getPostComments(currentUser.userId, postId, page, size))

    @PostMapping("/posts/{postId}/comments")
    fun addComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @Valid @RequestBody request: CreateCommentRequest
    ): ResponseEntity<CommentResponse> =
        ResponseEntity.status(HttpStatus.CREATED)
            .body(postInteractionService.addComment(requireUserId(currentUser), postId, request))

    @PutMapping("/posts/{postId}/comments/{commentId}")
    fun editPostComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @PathVariable commentId: Long,
        @Valid @RequestBody request: UpdateCommentRequest
    ): ResponseEntity<CommentResponse> =
        ResponseEntity.ok(
            postInteractionService.editComment(requireUserId(currentUser), commentId, request, expectedPostId = postId)
        )

    @PutMapping("/comments/{commentId}")
    fun editComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable commentId: Long,
        @Valid @RequestBody request: UpdateCommentRequest
    ): ResponseEntity<CommentResponse> =
        ResponseEntity.ok(postInteractionService.editComment(requireUserId(currentUser), commentId, request))

    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    fun deletePostComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @PathVariable commentId: Long
    ): ResponseEntity<DeleteCommentResponse> =
        ResponseEntity.ok(
            postInteractionService.deleteComment(requireUserId(currentUser), commentId, expectedPostId = postId)
        )

    @DeleteMapping("/comments/{commentId}")
    fun deleteComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable commentId: Long
    ): ResponseEntity<DeleteCommentResponse> =
        ResponseEntity.ok(postInteractionService.deleteComment(requireUserId(currentUser), commentId))

    private fun requireUserId(currentUser: AuthenticatedUser): Long =
        currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Authenticated userId is missing"
        )
}
