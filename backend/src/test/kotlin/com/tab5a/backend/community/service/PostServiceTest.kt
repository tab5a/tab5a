package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Optional

class PostServiceTest {

    private lateinit var postRepository: PostRepository
    private lateinit var postImageRepository: PostImageRepository
    private lateinit var postMentionRepository: PostMentionRepository
    private lateinit var postLikeRepository: PostLikeRepository
    private lateinit var postBookmarkRepository: PostBookmarkRepository
    private lateinit var authorSummaryResolver: AuthorSummaryResolver
    private lateinit var postService: PostService

    private val vendorAuthor = AuthorSummaryDto(
        id = 5L,
        name = "Chef Nadia",
        handle = "nadia_cooks",
        role = Role.VENDOR,
        profileImageUrl = null,
        isVerified = true,
        ownedKitchen = OwnedKitchenSummaryDto(12L, "Mama Nadia", "Smouha", null, true)
    )

    @BeforeEach
    fun setUp() {
        postRepository = mockk()
        postImageRepository = mockk()
        postMentionRepository = mockk()
        postLikeRepository = mockk()
        postBookmarkRepository = mockk()
        authorSummaryResolver = mockk()
        postService = PostService(
            postRepository = postRepository,
            postImageRepository = postImageRepository,
            postMentionRepository = postMentionRepository,
            postLikeRepository = postLikeRepository,
            postBookmarkRepository = postBookmarkRepository,
            authorSummaryResolver = authorSummaryResolver,
            imageValidationService = mockk<ImageValidationService>(relaxed = true),
            imageProcessingService = mockk<ImageProcessingService>(relaxed = true),
            imageStorageService = mockk<ImageStorageService>(relaxed = true)
        )
    }

    @Test
    fun `createPost stores trimmed title and populates vendor author summary`() {
        every { postRepository.save(any()) } answers {
            val p = firstArg<Post>()
            Post(
                id = 42L,
                authorId = p.authorId,
                category = p.category,
                title = p.title,
                caption = p.caption,
                isPublic = p.isPublic
            )
        }
        every { authorSummaryResolver.resolveAll(listOf(5L)) } returns mapOf(5L to vendorAuthor)

        val response = postService.createPost(
            userId = 5L,
            request = CreatePostRequest(
                category = PostCategory.RECIPES,
                title = "  Kunafa Nabulsiya  ",
                caption = "Crispy spun pastry"
            )
        )

        assertEquals(42L, response.id)
        assertEquals("Kunafa Nabulsiya", response.title)
        assertEquals("Mama Nadia", response.author?.ownedKitchen?.name)
        assertFalse(response.isLiked)
        assertFalse(response.isBookmarked)
    }

    @Test
    fun `updatePost updates title and returns existing like and bookmark flags`() {
        val existing = Post(id = 42L, authorId = 5L, category = PostCategory.RECIPES, caption = "Old")
        every { postRepository.findById(42L) } returns Optional.of(existing)
        every { postRepository.save(existing) } returns existing
        every { postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(42L) } returns emptyList()
        every { postMentionRepository.findAllByPostId(42L) } returns emptyList()
        every { authorSummaryResolver.resolveAll(listOf(5L)) } returns mapOf(5L to vendorAuthor)
        every { postLikeRepository.existsByUserIdAndPostId(5L, 42L) } returns true
        every { postBookmarkRepository.existsByUserIdAndPostId(5L, 42L) } returns true

        val response = postService.updatePost(
            userId = 5L,
            postId = 42L,
            request = UpdatePostRequest(
                category = PostCategory.RECIPES,
                title = "Updated Title",
                caption = "Updated body"
            )
        )

        assertEquals("Updated Title", response.title)
        assertEquals("Updated body", response.caption)
        assertEquals("Mama Nadia", response.author?.ownedKitchen?.name)
        assertTrue(response.isLiked)
        assertTrue(response.isBookmarked)
    }
}
