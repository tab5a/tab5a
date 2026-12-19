package com.tab5a.backend.community.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.BookmarkStatusResponse
import com.tab5a.backend.community.dto.CommentResponse
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.DeleteCommentResponse
import com.tab5a.backend.community.dto.LikeStatusResponse
import com.tab5a.backend.community.dto.PagedCommentsResponse
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.dto.RepostStatusResponse
import com.tab5a.backend.community.dto.UpdateCommentRequest
import com.tab5a.backend.community.service.PostInteractionService
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant

@WebMvcTest(PostInteractionController::class)
@Import(SecurityConfig::class, GlobalExceptionHandler::class)
class PostInteractionControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var postInteractionService: PostInteractionService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role = Role.CUSTOMER) =
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid-$userId", "u$userId@tab5a.com", userId, role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )

    @Test
    fun `unauthenticated requests return 401`() {
        mockMvc.perform(post("/api/community/posts/10/like")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/api/community/bookmarks")).andExpect(status().isUnauthorized)
        mockMvc.perform(post("/api/community/posts/10/repost")).andExpect(status().isUnauthorized)
    }

    @Test
    fun `like, bookmark, repost, and comment endpoints delegate with current user`() {
        `when`(postInteractionService.likePost(7L, 10L)).thenReturn(LikeStatusResponse(10L, true, 5))
        `when`(postInteractionService.unlikePost(7L, 10L)).thenReturn(LikeStatusResponse(10L, false, 4))
        `when`(postInteractionService.bookmarkPost(7L, 10L)).thenReturn(BookmarkStatusResponse(10L, true))
        `when`(postInteractionService.unbookmarkPost(7L, 10L)).thenReturn(BookmarkStatusResponse(10L, false))
        `when`(postInteractionService.getBookmarkedPosts(7L, 0, 10)).thenReturn(PagedFeedResponse(emptyList(), 0, 10, 0, 0, false))
        `when`(postInteractionService.repostPost(7L, 10L)).thenReturn(RepostStatusResponse(10L, true, 2, 1))
        `when`(postInteractionService.unrepostPost(7L, 10L)).thenReturn(RepostStatusResponse(10L, false, 1, 1))
        `when`(postInteractionService.getPostComments(7L, 10L, 0, 20)).thenReturn(PagedCommentsResponse(emptyList(), 0, 20, 0, 0, false))
        val created = CommentResponse(
            id = 33L,
            postId = 10L,
            author = AuthorSummaryDto(7L, "Salma", "salma", Role.VENDOR, null, false, null),
            content = "Looks delicious",
            createdAt = Instant.parse("2026-12-18T12:00:00Z")
        )
        val edited = created.copy(content = "Even better!", editedAt = Instant.parse("2026-12-18T12:10:00Z"), isEdited = true)
        `when`(postInteractionService.addComment(7L, 10L, CreateCommentRequest("Looks delicious"))).thenReturn(created)
        `when`(postInteractionService.editComment(7L, 33L, UpdateCommentRequest("Even better!"), 10L)).thenReturn(edited)
        `when`(postInteractionService.deleteComment(7L, 33L, 10L)).thenReturn(DeleteCommentResponse(33L, 3, 2))

        mockMvc.perform(post("/api/community/posts/10/like").with(authentication(authAs(7L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.liked").value(true))
            .andExpect(jsonPath("$.likesCount").value(5))

        mockMvc.perform(delete("/api/community/posts/10/like").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.liked").value(false))

        mockMvc.perform(post("/api/community/posts/10/bookmark").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.bookmarked").value(true))

        mockMvc.perform(delete("/api/community/posts/10/bookmark").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.bookmarked").value(false))

        mockMvc.perform(get("/api/community/bookmarks").with(authentication(authAs(7L))))
            .andExpect(status().isOk)

        mockMvc.perform(post("/api/community/posts/10/repost").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.reposted").value(true))
            .andExpect(jsonPath("$.repostsCount").value(2))

        mockMvc.perform(delete("/api/community/posts/10/repost").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.reposted").value(false))

        mockMvc.perform(get("/api/community/posts/10/comments").with(authentication(authAs(7L))))
            .andExpect(status().isOk)

        mockMvc.perform(
            post("/api/community/posts/10/comments")
                .with(authentication(authAs(7L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"Looks delicious"}""")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").value(33))

        mockMvc.perform(
            put("/api/community/posts/10/comments/33")
                .with(authentication(authAs(7L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"Even better!"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.isEdited").value(true))

        mockMvc.perform(delete("/api/community/posts/10/comments/33").with(authentication(authAs(7L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.deletedCount").value(3))
            .andExpect(jsonPath("$.commentsCount").value(2))
        verify(postInteractionService).deleteComment(7L, 33L, 10L)
    }

    @Test
    fun `blank comment returns 400`() {
        mockMvc.perform(
            post("/api/community/posts/10/comments")
                .with(authentication(authAs(7L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"   "}""")
        ).andExpect(status().isBadRequest)
        mockMvc.perform(
            put("/api/community/posts/10/comments/33")
                .with(authentication(authAs(7L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"content":"   "}""")
        ).andExpect(status().isBadRequest)
    }
}
