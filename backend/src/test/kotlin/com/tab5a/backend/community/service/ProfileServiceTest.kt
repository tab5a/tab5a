package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.Optional

class ProfileServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var postRepository: PostRepository
    private lateinit var postImageRepository: PostImageRepository
    private lateinit var postMentionRepository: PostMentionRepository
    private lateinit var postLikeRepository: PostLikeRepository
    private lateinit var postBookmarkRepository: PostBookmarkRepository
    private lateinit var authorSummaryResolver: AuthorSummaryResolver
    private lateinit var imageStorageService: ImageStorageService
    private lateinit var profileService: ProfileService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        postRepository = mockk()
        postImageRepository = mockk()
        postMentionRepository = mockk()
        postLikeRepository = mockk()
        postBookmarkRepository = mockk()
        authorSummaryResolver = mockk()
        imageStorageService = mockk()
        every { imageStorageService.resolveUrl(any()) } answers {
            firstArg<String?>()?.let { "https://cdn.tab5a/$it" }
        }
        profileService = ProfileService(
            userRepository,
            postRepository,
            postImageRepository,
            postMentionRepository,
            postLikeRepository,
            postBookmarkRepository,
            authorSummaryResolver,
            imageStorageService
        )
    }

    private fun activeUser(id: Long = 1L, role: Role = Role.CUSTOMER, isPrivate: Boolean = false) = User(
        id = id,
        firebaseUid = "uid-$id",
        email = "user$id@tab5a.com",
        name = "Salma Mostafa",
        role = role,
        handle = "salma_eats",
        bio = "Home baker in Alexandria",
        location = "Gleem, Alexandria",
        profileImageKey = "avatars/$id.jpg",
        isPrivate = isPrivate,
        isVerified = true,
        followersCount = 1200,
        followingCount = 348
    )

    @Test
    fun `getMyProfile returns full profile counts and ownedKitchen`() {
        val user = activeUser(role = Role.VENDOR)
        val kitchen = OwnedKitchenSummaryDto(10L, "Mama's Kitchen", "Smouha", null, true)
        every { userRepository.findById(1L) } returns Optional.of(user)
        every { postRepository.countByAuthorIdAndDeletedAtIsNull(1L) } returns 14L
        every { postBookmarkRepository.countVisibleByUserId(1L) } returns 5L
        every { authorSummaryResolver.resolveOwnedKitchen(user) } returns kitchen

        val response = profileService.getMyProfile(1L)

        assertEquals(1L, response.id)
        assertEquals("salma_eats", response.handle)
        assertEquals("https://cdn.tab5a/avatars/1.jpg", response.profileImageUrl)
        assertEquals(14L, response.postsCount)
        assertEquals(5L, response.savedPostsCount)
        assertEquals(1200, response.followersCount)
        assertEquals(348, response.followingCount)
        assertEquals("Mama's Kitchen", response.ownedKitchen?.name)
    }

    @Test
    fun `getMyProfile throws 404 when user is missing or deleted`() {
        every { userRepository.findById(99L) } returns Optional.empty()
        val missingEx = assertThrows(CommunityException::class.java) {
            profileService.getMyProfile(99L)
        }
        assertEquals(HttpStatus.NOT_FOUND, missingEx.status)

        val deletedUser = activeUser(id = 2L).apply { deletedAt = Instant.now() }
        every { userRepository.findById(2L) } returns Optional.of(deletedUser)
        val deletedEx = assertThrows(CommunityException::class.java) {
            profileService.getMyProfile(2L)
        }
        assertEquals(HttpStatus.NOT_FOUND, deletedEx.status)
    }

    @Test
    fun `getMyPosts clamps page and size and skips batch hydration when empty`() {
        val user = activeUser()
        val pageableSlot = slot<Pageable>()
        every { userRepository.findById(1L) } returns Optional.of(user)
        every {
            postRepository.findAllByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(1L, capture(pageableSlot))
        } returns PageImpl(emptyList(), PageRequest.of(0, 50), 0)

        val page = profileService.getMyPosts(1L, page = -3, size = 500)

        assertEquals(0, pageableSlot.captured.pageNumber)
        assertEquals(50, pageableSlot.captured.pageSize)
        assertTrue(page.content.isEmpty())
        assertFalse(page.hasNext)
        verify(exactly = 0) { postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(any()) }
        verify(exactly = 0) { postLikeRepository.findLikedPostIds(any(), any()) }
        verify(exactly = 0) { postBookmarkRepository.findBookmarkedPostIds(any(), any()) }
    }

    @Test
    fun `getMyPosts hydrates images mentions author and viewer flags`() {
        val user = activeUser(role = Role.VENDOR)
        val post = Post(
            id = 100L,
            authorId = 1L,
            category = PostCategory.RECIPES,
            title = "Spiced Hawawshi",
            caption = "Crispy and juicy",
            likesCount = 12,
            commentsCount = 3
        )
        val author = AuthorSummaryDto(
            id = 1L,
            name = "Salma Mostafa",
            handle = "salma_eats",
            role = Role.VENDOR,
            profileImageUrl = null,
            isVerified = true,
            ownedKitchen = OwnedKitchenSummaryDto(10L, "Salma's Oven", "Gleem", null, true)
        )
        every { userRepository.findById(1L) } returns Optional.of(user)
        every {
            postRepository.findAllByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(1L, PageRequest.of(0, 10))
        } returns PageImpl(listOf(post), PageRequest.of(0, 10), 15)
        every { postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(listOf(100L)) } returns listOf(
            PostImage(id = 1L, postId = 100L, imageKey = "p/1.jpg", thumbnailKey = "p/1_t.jpg", displayOrder = 0)
        )
        every { postMentionRepository.findAllByPostIdIn(listOf(100L)) } returns listOf(
            PostMention(id = 2L, postId = 100L, mentionedUserId = 7L),
            PostMention(id = 3L, postId = 100L, mentionedKitchenId = 10L)
        )
        every { postLikeRepository.findLikedPostIds(1L, listOf(100L)) } returns listOf(100L)
        every { postBookmarkRepository.findBookmarkedPostIds(1L, listOf(100L)) } returns emptyList()
        every { authorSummaryResolver.resolveAll(listOf(1L)) } returns mapOf(1L to author)

        val result = profileService.getMyPosts(1L, page = 0, size = 10)

        assertEquals(1, result.content.size)
        assertTrue(result.hasNext)
        assertEquals(15L, result.totalElements)
        val item = result.content.single()
        assertEquals("Spiced Hawawshi", item.title)
        assertTrue(item.isLiked)
        assertFalse(item.isBookmarked)
        assertEquals("Salma's Oven", item.author?.ownedKitchen?.name)
        assertEquals(listOf(7L), item.mentionedUserIds)
        assertEquals(listOf(10L), item.mentionedKitchenIds)
        assertEquals("https://cdn.tab5a/p/1.jpg", item.images.single().imageUrl)
    }

    @Test
    fun `getMySavedPosts marks items bookmarked and avoids redundant bookmark lookup`() {
        val user = activeUser()
        val savedPost = Post(id = 200L, authorId = 2L, category = PostCategory.REVIEWS, caption = "Great koshari")
        val vendorAuthor = AuthorSummaryDto(
            id = 2L,
            name = "Chef Nadia",
            handle = null,
            role = Role.VENDOR,
            profileImageUrl = null,
            isVerified = false,
            ownedKitchen = OwnedKitchenSummaryDto(null, "Nadia Pot", "Smouha", null, false)
        )
        every { userRepository.findById(1L) } returns Optional.of(user)
        every {
            postBookmarkRepository.findVisibleBookmarkedPosts(1L, PageRequest.of(0, 10))
        } returns PageImpl(listOf(savedPost), PageRequest.of(0, 10), 1)
        every { postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(listOf(200L)) } returns emptyList()
        every { postMentionRepository.findAllByPostIdIn(listOf(200L)) } returns emptyList()
        every { postLikeRepository.findLikedPostIds(1L, listOf(200L)) } returns emptyList()
        every { authorSummaryResolver.resolveAll(listOf(2L)) } returns mapOf(2L to vendorAuthor)

        val result = profileService.getMySavedPosts(1L)

        assertTrue(result.content.single().isBookmarked)
        assertEquals("Nadia Pot", result.content.single().author?.ownedKitchen?.name)
        verify(exactly = 0) { postBookmarkRepository.findBookmarkedPostIds(any(), any()) }
    }

    @Test
    fun `updatePrivacy toggles isPrivate and persists user`() {
        val user = activeUser(isPrivate = false)
        every { userRepository.findById(1L) } returns Optional.of(user)
        every { userRepository.save(user) } returns user
        every { postRepository.countByAuthorIdAndDeletedAtIsNull(1L) } returns 0L
        every { postBookmarkRepository.countVisibleByUserId(1L) } returns 0L
        every { authorSummaryResolver.resolveOwnedKitchen(user) } returns null

        val updated = profileService.updatePrivacy(1L, true)

        assertTrue(updated.isPrivate)
        assertTrue(user.isPrivate)
        verify(exactly = 1) { userRepository.save(user) }
    }
}
