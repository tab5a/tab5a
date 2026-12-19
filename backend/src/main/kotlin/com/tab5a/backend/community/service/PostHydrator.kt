package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.PostMentionDto
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.QuotedPostSummaryDto
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.model.PostRepost
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.data.domain.Page
import org.springframework.stereotype.Component
import java.time.Instant
import kotlin.math.ceil

data class PostFeedEntry(
    val post: Post,
    val reposterId: Long? = null,
    val repostedAt: Instant? = null
) {
    val sortAt: Instant get() = repostedAt ?: post.createdAt
}

data class MergedFeedSlice(
    val entries: List<PostFeedEntry>,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

/**
 * Shared zero-N+1 batch hydrator for PostResponse payloads across feeds, post detail,
 * saved posts, and profiles (including 1-level quoted post previews and repost attribution).
 */
@Component
class PostHydrator(
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val postRepostRepository: PostRepostRepository,
    private val postCommentRepository: PostCommentRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository,
    private val postResponseMapper: PostResponseMapper,
    private val kitchenRepository: KitchenRepository? = null
) {

    fun mergeSlice(
        postsPage: Page<Post>,
        repostsPage: Page<PostRepost>,
        page: Int,
        size: Int
    ): MergedFeedSlice {
        val totalElements = postsPage.totalElements + repostsPage.totalElements
        val totalPages = if (totalElements == 0L) 0 else ceil(totalElements.toDouble() / size.toDouble()).toInt()
        val reposts = repostsPage.content
        val repostEntries = if (reposts.isEmpty()) {
            emptyList()
        } else {
            val existingById = postsPage.content.mapNotNull { p -> p.id?.let { it to p } }.toMap()
            val missingIds = reposts.map { it.postId }.distinct().filter { it !in existingById }
            val fetchedById = if (missingIds.isEmpty()) {
                emptyMap()
            } else {
                postRepository.findAllByIdIn(missingIds).mapNotNull { p -> p.id?.let { it to p } }.toMap()
            }
            reposts.mapNotNull { r ->
                val target = existingById[r.postId] ?: fetchedById[r.postId] ?: return@mapNotNull null
                PostFeedEntry(post = target, reposterId = r.userId, repostedAt = r.createdAt)
            }
        }

        val combined = (postsPage.content.map { PostFeedEntry(it) } + repostEntries)
            .sortedWith(
                compareByDescending<PostFeedEntry> { it.sortAt }
                    .thenByDescending { it.post.id ?: 0L }
                    .thenByDescending { it.reposterId ?: 0L }
            )

        val fromIndex = (page * size).coerceAtMost(combined.size)
        val toIndex = (fromIndex + size).coerceAtMost(combined.size)
        val slice = combined.subList(fromIndex, toIndex)
        val hasNext = toIndex < combined.size || postsPage.hasNext() || repostsPage.hasNext()

        return MergedFeedSlice(
            entries = slice,
            totalElements = totalElements,
            totalPages = totalPages,
            hasNext = hasNext
        )
    }

    fun hydrateSingle(post: Post, viewerUserId: Long?): PostResponse =
        hydrate(listOf(PostFeedEntry(post)), viewerUserId, includeTopComment = true, includeFollowStatus = true).first()

    fun hydrate(
        entries: List<PostFeedEntry>,
        viewerUserId: Long?,
        includeTopComment: Boolean = true,
        includeFollowStatus: Boolean = true,
        allBookmarked: Boolean = false,
        dropMissingAuthor: Boolean = true
    ): List<PostResponse> {
        if (entries.isEmpty()) return emptyList()

        val posts = entries.map { it.post }
        val postIds = posts.map { checkNotNull(it.id) { "Loaded Post has null ID" } }.distinct()

        // 1. Resolve quoted posts (1 level deep) and check visibility
        val quotedIds = posts.mapNotNull { it.quotedPostId }.distinct()
        val quotedPostsById = if (quotedIds.isEmpty()) {
            emptyMap()
        } else {
            val loaded = postRepository.findAllByIdIn(quotedIds)
            loaded.mapNotNull { q -> q.id?.let { it to q } }.toMap()
        }
        val quotedAuthorIds = quotedPostsById.values.map { it.authorId }.distinct()
        val quotedAuthorUsers = if (quotedAuthorIds.isEmpty()) {
            emptyMap()
        } else {
            userRepository.findAllById(quotedAuthorIds).associateBy { it.id }
        }

        // 2. Follow statuses (for both main authors and private quoted authors)
        val followCandidateIds = buildSet {
            if (includeFollowStatus) {
                posts.forEach { add(it.authorId) }
            }
            quotedPostsById.values.forEach { add(it.authorId) }
        }.filter { viewerUserId != null && it != viewerUserId }

        val followStatusByAuthorId = if (viewerUserId != null && followCandidateIds.isNotEmpty()) {
            userFollowRepository.findAllByFollowerIdAndFollowingIdIn(viewerUserId, followCandidateIds)
                .mapNotNull { follow ->
                    follow.status
                        .takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                        ?.let { follow.followingId to it.name }
                }
                .toMap()
        } else {
            emptyMap()
        }

        val visibleQuotedIds = quotedPostsById.values.mapNotNull { q ->
            val qId = q.id ?: return@mapNotNull null
            val qAuthor = quotedAuthorUsers[q.authorId] ?: return@mapNotNull null
            if (qAuthor.isDeleted || qAuthor.isBanned) return@mapNotNull null
            val canView = q.isPublic ||
                !qAuthor.isPrivate ||
                (viewerUserId != null && (q.authorId == viewerUserId || followStatusByAuthorId[q.authorId] == FollowStatus.ACCEPTED.name))
            if (canView) qId else null
        }.toHashSet()

        // 3. Batch media, mentions, viewer interaction flags, and latest comments
        val allImagePostIds = (postIds + visibleQuotedIds).distinct()
        val imagesByPostId = postImageRepository
            .findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(allImagePostIds)
            .groupBy { it.postId }

        val allMentions = postMentionRepository.findAllByPostIdIn(allImagePostIds)
        val mentionsByPostId = allMentions.groupBy { it.postId }
        val resolvedMentionsByPostId = resolveMentionsBatch(allMentions)

        val likedPostIds = if (viewerUserId != null) {
            postLikeRepository.findLikedPostIds(viewerUserId, postIds).toHashSet()
        } else {
            emptySet()
        }

        val bookmarkedPostIds = when {
            allBookmarked -> postIds.toHashSet()
            viewerUserId != null -> postBookmarkRepository.findBookmarkedPostIds(viewerUserId, postIds).toHashSet()
            else -> emptySet()
        }

        val repostedPostIds = if (viewerUserId != null) {
            postRepostRepository.findRepostedPostIds(viewerUserId, postIds).toHashSet()
        } else {
            emptySet()
        }

        val latestCommentByPostId = if (includeTopComment) {
            postCommentRepository.findLatestByPostIdIn(postIds).associateBy { it.postId }
        } else {
            emptyMap()
        }

        // 4. Batch author summaries (post authors + quoted authors + reposters + comment authors)
        val allUserIds = buildSet {
            posts.forEach { add(it.authorId) }
            entries.forEach { entry -> entry.reposterId?.let { add(it) } }
            visibleQuotedIds.forEach { qId -> quotedPostsById[qId]?.let { add(it.authorId) } }
            latestCommentByPostId.values.forEach { add(it.authorId) }
        }
        val authorsById = authorSummaryResolver.resolveAll(allUserIds)

        val quotedSummariesById: Map<Long, QuotedPostSummaryDto> = visibleQuotedIds.mapNotNull { qId ->
            val q = quotedPostsById[qId] ?: return@mapNotNull null
            qId to postResponseMapper.toQuotedPostSummary(
                post = q,
                author = authorsById[q.authorId],
                images = imagesByPostId[qId].orEmpty(),
                mentions = resolvedMentionsByPostId[qId].orEmpty()
            )
        }.toMap()

        // 5. Assemble responses
        return entries.mapNotNull { entry ->
            val post = entry.post
            val id = checkNotNull(post.id) { "Loaded Post has null ID" }
            val author = authorsById[post.authorId]
            if (author == null && dropMissingAuthor) return@mapNotNull null

            val topComment = latestCommentByPostId[id]?.let { comment ->
                authorsById[comment.authorId]?.let { commentAuthor ->
                    postResponseMapper.toCommentResponse(comment, commentAuthor)
                }
            }

            val reposter = entry.reposterId?.let { authorsById[it] }
            if (entry.reposterId != null && reposter == null) return@mapNotNull null

            postResponseMapper.toPostResponse(
                post = post,
                author = author,
                images = imagesByPostId[id].orEmpty(),
                mentions = mentionsByPostId[id].orEmpty(),
                resolvedMentions = resolvedMentionsByPostId[id].orEmpty(),
                isLikedByMe = id in likedPostIds,
                isBookmarked = id in bookmarkedPostIds,
                topComment = topComment,
                authorFollowStatus = if (includeFollowStatus) followStatusByAuthorId[post.authorId] else null,
                isRepostedByMe = id in repostedPostIds,
                quotedPost = post.quotedPostId?.let { quotedSummariesById[it] },
                repostedBy = reposter,
                repostedAt = entry.repostedAt
            )
        }
    }

    private fun resolveMentionsBatch(mentions: List<PostMention>): Map<Long, List<PostMentionDto>> {
        if (mentions.isEmpty()) return emptyMap()
        val userIds = mentions.mapNotNull { it.mentionedUserId }.distinct()
        val kitchenIds = mentions.mapNotNull { it.mentionedKitchenId }.distinct()
        val usersById = if (userIds.isEmpty()) emptyMap() else userRepository.findAllById(userIds).associateBy { it.id }
        val kitchensById = if (kitchenIds.isEmpty() || kitchenRepository == null) {
            emptyMap()
        } else {
            kitchenRepository.findAllById(kitchenIds).associateBy { it.id }
        }
        return mentions.groupBy { it.postId }.mapValues { (_, list) ->
            list.mapNotNull { m ->
                val uid = m.mentionedUserId
                val kid = m.mentionedKitchenId
                when {
                    uid != null -> {
                        val user = usersById[uid]
                        val handle = user?.handle?.trim()?.takeIf { it.isNotEmpty() }
                        val displayName = user?.name?.trim()?.takeIf { it.isNotEmpty() }
                        val label = m.label?.trim()?.takeIf { it.isNotEmpty() }
                            ?: handle
                            ?: displayName
                            ?: return@mapNotNull null
                        PostMentionDto(
                            targetType = "USER",
                            targetId = uid,
                            label = label,
                            displayName = displayName,
                            handle = handle,
                            isActive = user != null && !user.isDeleted && !user.isBanned
                        )
                    }
                    kid != null -> {
                        val kitchen = kitchensById[kid]
                        val name = kitchen?.name?.trim()?.takeIf { it.isNotEmpty() }
                        val label = m.label?.trim()?.takeIf { it.isNotEmpty() }
                            ?: name
                            ?: return@mapNotNull null
                        PostMentionDto(
                            targetType = "KITCHEN",
                            targetId = kid,
                            label = label,
                            displayName = name,
                            handle = null,
                            isActive = kitchen != null && kitchen.isActive
                        )
                    }
                    else -> null
                }
            }
        }
    }
}
