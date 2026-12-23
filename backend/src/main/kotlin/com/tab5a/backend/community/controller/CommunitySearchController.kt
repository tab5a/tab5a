package com.tab5a.backend.community.controller

import com.tab5a.backend.community.dto.CommunityKitchensPageResponse
import com.tab5a.backend.community.dto.CommunityUsersPageResponse
import com.tab5a.backend.community.dto.MentionSuggestionDto
import com.tab5a.backend.community.service.CommunitySearchService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/community/search")
class CommunitySearchController(
    private val communitySearchService: CommunitySearchService
) {

    @GetMapping("/users")
    fun searchUsers(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "15") size: Int
    ): ResponseEntity<CommunityUsersPageResponse> =
        ResponseEntity.ok(communitySearchService.searchUsers(currentUser.userId, q, page, size))

    @GetMapping("/kitchens")
    fun searchKitchens(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "15") size: Int
    ): ResponseEntity<CommunityKitchensPageResponse> =
        ResponseEntity.ok(communitySearchService.searchKitchens(currentUser.userId, q, page, size))

    @GetMapping("/mentions")
    fun searchMentions(
        @CurrentUser currentUser: AuthenticatedUser,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "8") limit: Int
    ): ResponseEntity<List<MentionSuggestionDto>> =
        ResponseEntity.ok(communitySearchService.searchMentions(currentUser.userId, q, limit))
}
