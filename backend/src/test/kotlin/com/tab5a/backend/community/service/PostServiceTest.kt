package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.dto.PostMentionRequest
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.util.Optional

class PostServiceTest {

    private lateinit var postRepository: PostRepository
    private lateinit var postImageRepository: PostImageRepository
    private lateinit var postMentionRepository: PostMentionRepository
    private lateinit var postLikeRepository: PostLikeRepository
    private lateinit var postBookmarkRepository: PostBookmarkRepository
    private lateinit var postCommentRepository: PostCommentRepository
    private lateinit var userFollowRepository: UserFollowRepository
    private lateinit var userRepository: UserRepository
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var authorSummaryResolver: AuthorSummaryResolver
    private lateinit var postService: PostService

    private val vendorUser = User(
        id = 5L,
        firebaseUid = "uid-5",
        email = "nadia@tab5a.com",
        name = "Chef Nadia",
        handle = "nadia_cooks",
        role = Role.VENDOR,
        isVerified = true
    )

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
        postCommentRepository = mockk()
        userFollowRepository = mockk()
        userRepository = mockk()
        kitchenRepository = mockk()
        authorSummaryResolver = mockk()
        val imageStorageService = mockk<ImageStorageService>(relaxed = true)
        every { userRepository.findById(5L) } returns Optional.of(vendorUser)
        postService = PostService(
            postRepository = postRepository,
            postImageRepository = postImageRepository,
            postMentionRepository = postMentionRepository,
            postLikeRepository = postLikeRepository,
            postBookmarkRepository = postBookmarkRepository,
            postCommentRepository = postCommentRepository,
            userFollowRepository = userFollowRepository,
            userRepository = userRepository,
            postResponseMapper = PostResponseMapper(imageStorageService, authorSummaryResolver),
            imageValidationService = mockk<ImageValidationService>(relaxed = true),
            imageProcessingService = mockk<ImageProcessingService>(relaxed = true),
            imageStorageService = imageStorageService,
            kitchenRepository = kitchenRepository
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
        every { authorSummaryResolver.resolveOne(vendorUser) } returns vendorAuthor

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
        assertFalse(response.isLikedByMe)
        assertFalse(response.isBookmarked)
    }

    @Test
    fun `updatePost updates title and returns existing like and bookmark flags`() {
        val existing = Post(id = 42L, authorId = 5L, category = PostCategory.RECIPES, caption = "Old")
        every { postRepository.findById(42L) } returns Optional.of(existing)
        every { postRepository.save(existing) } returns existing
        every { postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(42L) } returns emptyList()
        every { postMentionRepository.findAllByPostId(42L) } returns emptyList()
        every { authorSummaryResolver.resolveOne(vendorUser) } returns vendorAuthor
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
        assertTrue(response.isLikedByMe)
        assertTrue(response.isBookmarked)
        assertTrue(response.isEdited)
        assertNotNull(response.editedAt)
    }

    @Test
    fun `updatePost rejects non-owner with 403 FORBIDDEN`() {
        val existing = Post(id = 42L, authorId = 5L, category = PostCategory.RECIPES, caption = "Old")
        every { postRepository.findById(42L) } returns Optional.of(existing)

        val ex = assertThrows(CommunityException::class.java) {
            postService.updatePost(
                userId = 99L,
                postId = 42L,
                request = UpdatePostRequest(category = PostCategory.RECIPES, caption = "Hacked")
            )
        }
        assertEquals(HttpStatus.FORBIDDEN, ex.status)
        assertEquals("POST_EDIT_FORBIDDEN", ex.code)
    }

    @Test
    fun `createPost validates mentions, rejects invalid target, and stores sanitized labels`() {
        val activeUser = User(id = 7L, firebaseUid = "u7", email = "sara@t.com", name = "Sara Ali", handle = "sara_ali")
        val activeKitchen = Kitchen(
            id = 12L,
            ownerUserId = 5L,
            name = "Mama Nadia",
            phoneNumber = "01000000000",
            neighborhoodArea = "Maadi",
            primaryCategory = "SAVORY_HOME_FEASTS",
            rating = BigDecimal("4.9"),
            isActive = true
        )
        every { userRepository.findAllById(listOf(999L)) } returns emptyList()
        val invalid = assertThrows(CommunityException::class.java) {
            postService.createPost(
                userId = 5L,
                request = CreatePostRequest(
                    category = PostCategory.RECIPES,
                    caption = "Hi @ghost",
                    mentions = listOf(PostMentionRequest("USER", 999L, "ghost"))
                )
            )
        }
        assertEquals(HttpStatus.BAD_REQUEST, invalid.status)
        assertEquals("INVALID_MENTION_TARGET", invalid.code)

        every { userRepository.findAllById(listOf(7L)) } returns listOf(activeUser)
        every { kitchenRepository.findAllById(listOf(12L)) } returns listOf(activeKitchen)
        every { postRepository.save(any()) } answers {
            val p = firstArg<Post>()
            Post(id = 77L, authorId = p.authorId, category = p.category, caption = p.caption)
        }
        val mentionsSlot = slot<Iterable<PostMention>>()
        every { postMentionRepository.saveAll(capture(mentionsSlot)) } answers { firstArg<Iterable<PostMention>>().toList() }
        every { authorSummaryResolver.resolveOne(vendorUser) } returns vendorAuthor

        val res = postService.createPost(
            userId = 5L,
            request = CreatePostRequest(
                category = PostCategory.RECIPES,
                caption = "<b>Thanks</b> @sara_ali and @Mama Nadia!",
                mentions = listOf(
                    PostMentionRequest("USER", 7L, "@sara_ali"),
                    PostMentionRequest("KITCHEN", 12L, "Mama Nadia")
                )
            )
        )
        assertEquals("Thanks @sara_ali and @Mama Nadia!", res.caption)
        assertNull(res.editedAt)
        assertFalse(res.isEdited)
        assertEquals(2, res.mentions.size)
        val saved = mentionsSlot.captured.toList()
        assertEquals("sara_ali", saved[0].label)
        assertEquals("Mama Nadia", saved[1].label)
    }

    @Test
    fun `updatePost reconciles added and removed mentions and preserves already-referenced deleted user`() {
        val existing = Post(id = 42L, authorId = 5L, category = PostCategory.RECIPES, caption = "Old")
        val oldDeletedUserMention = PostMention(id = 1L, postId = 42L, mentionedUserId = 8L, label = "gone_user")
        val oldRemovedKitchenMention = PostMention(id = 2L, postId = 42L, mentionedKitchenId = 15L, label = "OldK")
        val newKitchen = Kitchen(
            id = 12L,
            ownerUserId = 5L,
            name = "Mama Nadia",
            phoneNumber = "01000000000",
            neighborhoodArea = "Maadi",
            primaryCategory = "SAVORY_HOME_FEASTS",
            rating = BigDecimal("4.9"),
            isActive = true
        )
        every { postRepository.findById(42L) } returns Optional.of(existing)
        every { postMentionRepository.findAllByPostId(42L) } returns listOf(oldDeletedUserMention, oldRemovedKitchenMention)
        every { userRepository.findAllById(listOf(8L)) } returns emptyList()
        every { kitchenRepository.findAllById(listOf(12L)) } returns listOf(newKitchen)
        every { postRepository.save(existing) } returns existing
        every { postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(42L) } returns emptyList()
        every { postMentionRepository.deleteAll(any()) } returns Unit
        every { postMentionRepository.saveAll(any<Iterable<PostMention>>()) } answers { firstArg<Iterable<PostMention>>().toList() }
        every { authorSummaryResolver.resolveOne(vendorUser) } returns vendorAuthor
        every { postLikeRepository.existsByUserIdAndPostId(5L, 42L) } returns false
        every { postBookmarkRepository.existsByUserIdAndPostId(5L, 42L) } returns false

        val res = postService.updatePost(
            userId = 5L,
            postId = 42L,
            request = UpdatePostRequest(
                category = PostCategory.RECIPES,
                caption = "Updated @gone_user and @Mama Nadia",
                mentions = listOf(
                    PostMentionRequest("USER", 8L, "gone_user"),
                    PostMentionRequest("KITCHEN", 12L, "Mama Nadia")
                )
            )
        )
        assertTrue(res.isEdited)
        assertEquals(2, res.mentions.size)
        assertFalse(res.mentions.first { it.targetId == 8L }.isActive)
        assertTrue(res.mentions.first { it.targetId == 12L }.isActive)
        verify(exactly = 1) { postMentionRepository.deleteAll(listOf(oldRemovedKitchenMention)) }
    }
}
