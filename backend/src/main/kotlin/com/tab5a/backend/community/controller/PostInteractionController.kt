package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.BookmarkStatusResponse
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.LikeStatusResponse
import com.tab5a.backend.community.dto.PagedCommentsResponse
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.service.PostInteractionService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/community")
class PostInteractionController(
    private val postInteractionService: PostInteractionService
) {

    // ==================== LIKES ====================

    @PostMapping("/posts/{postId}/like")
    fun likePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<LikeStatusResponse> {
        val userId = requireUserId(currentUser, "Like post")
        return ResponseEntity.ok(postInteractionService.likePost(userId, postId))
    }

    @DeleteMapping("/posts/{postId}/like")
    fun unlikePost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<LikeStatusResponse> {
        val userId = requireUserId(currentUser, "Unlike post")
        return ResponseEntity.ok(postInteractionService.unlikePost(userId, postId))
    }

    // ==================== BOOKMARKS ====================

    @PostMapping("/posts/{postId}/bookmark")
    fun bookmarkPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<BookmarkStatusResponse> {
        val userId = requireUserId(currentUser, "Bookmark post")
        return ResponseEntity.ok(postInteractionService.bookmarkPost(userId, postId))
    }

    @DeleteMapping("/posts/{postId}/bookmark")
    fun unbookmarkPost(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long
    ): ResponseEntity<BookmarkStatusResponse> {
        val userId = requireUserId(currentUser, "Unbookmark post")
        return ResponseEntity.ok(postInteractionService.unbookmarkPost(userId, postId))
    }

    @GetMapping("/posts/bookmarks")
    fun getBookmarkedPosts(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<PagedFeedResponse> {
        val userId = requireUserId(currentUser, "Get bookmarked posts")
        return ResponseEntity.ok(postInteractionService.getBookmarkedPosts(userId, page, size))
    }

    // ==================== COMMENTS ====================

    @PostMapping("/posts/{postId}/comments")
    fun addComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @Valid @RequestBody request: CreateCommentRequest
    ): ResponseEntity<CommentResponse> {
        val userId = requireUserId(currentUser, "Add comment")
        val created = postInteractionService.addComment(userId, postId, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(created)
    }

    @GetMapping("/posts/{postId}/comments")
    fun getPostComments(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable postId: Long,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<PagedCommentsResponse> {
        return ResponseEntity.ok(
            postInteractionService.getPostComments(currentUser.userId, postId, page, size)
        )
    }

    @DeleteMapping("/comments/{commentId}")
    fun deleteComment(
        @CurrentUser currentUser: AuthenticatedUser,
        @PathVariable commentId: Long
    ): ResponseEntity<Void> {
        val userId = requireUserId(currentUser, "Delete comment")
        postInteractionService.deleteComment(userId, commentId)
        return ResponseEntity.noContent().build()
    }

    private fun requireUserId(currentUser: AuthenticatedUser, action: String): Long {
        return currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "$action failed: userId for the current user is null"
        )
    }
}
