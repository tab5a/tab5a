package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.CommunitySearchRequest
import com.tab5a.backend.community.dto.CommunitySearchResultDto
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.model.FeedSort
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.service.CommunityFeedService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus

@RestController
@RequestMapping("/api/community/feed")
class CommunityFeedController(
    private val communityFeedService: CommunityFeedService
) {

    @GetMapping("/for-you")
    fun getForYouFeed(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(required = false) category: PostCategory?,
        @RequestParam(defaultValue = "LATEST") sort: FeedSort,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<PagedFeedResponse> {
        val feed = communityFeedService.getForYouFeed(currentUser.userId, category, sort, page, size)
        return ResponseEntity.ok(feed)
    }


    @GetMapping("/following")
    fun getFollowingFeed(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(required = false) category: PostCategory?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<PagedFeedResponse> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Get following feed failed: userId for the current user is null"
        )

        val feed = communityFeedService.getFollowingFeed(userId, category, page, size)
        return ResponseEntity.ok(feed)
    }
    @GetMapping("/search")
    fun search(
        @Valid request: CommunitySearchRequest,
        @CurrentUser currentUser: AuthenticatedUser
    ): ResponseEntity<List<CommunitySearchResultDto>> {
        val userId = currentUser.userId ?: throw CommunityException(
            status = HttpStatus.UNAUTHORIZED,
            code = "COMMUNITY_USER_ID_MISSING",
            message = "Community search failed: userId for the current user is null"
        )

        val results = communityFeedService.search(request, userId)
        return ResponseEntity.ok(results)
    }
}
