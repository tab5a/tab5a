package com.tab5a.mobile.core.network

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface CommunityApi {


    @GET("api/community/feed/for-you")
    suspend fun getForYouFeed(
        @Query("category") category: String? = null,
        @Query("sort") sort: String = "LATEST",
        @Query("audience") audience: String = "ALL",
        @Query("q") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): Response<PagedFeedResponse>

    @GET("api/community/feed/following")
    suspend fun getFollowingFeed(
        @Query("category") category: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): Response<PagedFeedResponse>


    @POST("api/community/posts/{postId}/like")
    suspend fun likePost(@Path("postId") postId: Long): Response<LikeToggleResponse>

    @DELETE("api/community/posts/{postId}/like")
    suspend fun unlikePost(@Path("postId") postId: Long): Response<LikeToggleResponse>

    @POST("api/community/posts/{postId}/bookmark")
    suspend fun bookmarkPost(@Path("postId") postId: Long): Response<BookmarkToggleResponse>

    @DELETE("api/community/posts/{postId}/bookmark")
    suspend fun unbookmarkPost(@Path("postId") postId: Long): Response<BookmarkToggleResponse>

    @POST("api/community/posts/{postId}/repost")
    suspend fun repostPost(@Path("postId") postId: Long): Response<RepostStatusResponse>

    @DELETE("api/community/posts/{postId}/repost")
    suspend fun unrepostPost(@Path("postId") postId: Long): Response<RepostStatusResponse>

    @GET("api/community/search/users")
    suspend fun searchUsers(
        @Query("q") query: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 15
    ): Response<CommunityUsersPageResponse>

    @GET("api/community/search/kitchens")
    suspend fun searchKitchens(
        @Query("q") query: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 15
    ): Response<CommunityKitchensPageResponse>

    @GET("api/community/search/mentions")
    suspend fun searchMentions(
        @Query("q") query: String,
        @Query("limit") limit: Int = 8
    ): Response<List<MentionSuggestionDto>>

    @GET("api/community/posts/{postId}/comments")
    suspend fun getPostComments(
        @Path("postId") postId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): Response<PagedCommentsResponse>

    @POST("api/community/posts/{postId}/comments")
    suspend fun addComment(
        @Path("postId") postId: Long,
        @Body request: CreateCommentRequest
    ): Response<CommentResponse>

    @PUT("api/community/posts/{postId}/comments/{commentId}")
    suspend fun editPostComment(
        @Path("postId") postId: Long,
        @Path("commentId") commentId: Long,
        @Body request: UpdateCommentRequest
    ): Response<CommentResponse>

    @DELETE("api/community/posts/{postId}/comments/{commentId}")
    suspend fun deletePostComment(
        @Path("postId") postId: Long,
        @Path("commentId") commentId: Long
    ): Response<DeleteCommentResponse>

    @DELETE("api/community/comments/{commentId}")
    suspend fun deleteComment(@Path("commentId") commentId: Long): Response<DeleteCommentResponse>


    @POST("api/community/follows/{targetUserId}")
    suspend fun followUser(@Path("targetUserId") targetUserId: Long): Response<FollowActionResponse>

    @DELETE("api/community/follows/{targetUserId}")
    suspend fun unfollowUser(@Path("targetUserId") targetUserId: Long): Response<Unit>


    @Multipart
    @POST("api/community/posts/images")
    suspend fun uploadPostImages(
        @Part files: List<MultipartBody.Part>
    ): Response<List<UploadedPostImageResponse>>

    @POST("api/community/posts")
    suspend fun createPost(@Body request: CreatePostRequest): Response<PostResponse>

    @GET("api/community/posts/{postId}")
    suspend fun getPostById(@Path("postId") postId: Long): Response<PostResponse>

    @PUT("api/community/posts/{postId}")
    suspend fun updatePost(
        @Path("postId") postId: Long,
        @Body request: UpdatePostRequest
    ): Response<PostResponse>

    @DELETE("api/community/posts/{postId}")
    suspend fun deletePost(@Path("postId") postId: Long): Response<Unit>

    @GET("api/community/bookmarks")
    suspend fun getBookmarkedPosts(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): Response<PagedFeedResponse>


    @GET("api/profiles/me/follow-requests")
    suspend fun getPendingFollowRequests(): Response<List<FollowRequestResponse>>

    @POST("api/community/follows/requests/{followerId}/accept")
    suspend fun acceptFollowRequest(@Path("followerId") followerId: Long): Response<Unit>

    @POST("api/community/follows/requests/{followerId}/reject")
    suspend fun rejectFollowRequest(@Path("followerId") followerId: Long): Response<Unit>

}



data class PagedFeedResponse(
    val content: List<PostResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class PostMentionDto(
    val targetType: String = "USER", // "USER" or "KITCHEN"
    val targetId: Long = 0,
    val label: String = "",
    val displayName: String? = null,
    val handle: String? = null,
    val isActive: Boolean = true
)

data class PostMentionRequestDto(
    val targetType: String,
    val targetId: Long,
    val label: String? = null
)

data class MentionSuggestionDto(
    val targetType: String = "USER",
    val targetId: Long = 0,
    val displayName: String = "",
    val handle: String? = null,
    val insertLabel: String = "",
    val imageUrl: String? = null,
    val isVerified: Boolean = false,
    val ownedKitchenName: String? = null,
    val neighborhoodArea: String? = null
)

data class QuotedPostSummaryDto(
    val id: Long = 0,
    val authorId: Long = 0,
    val author: PostAuthorResponse? = null,
    val category: String = "",
    val title: String? = null,
    val caption: String? = null,
    val isPublic: Boolean = true,
    val thumbnailUrl: String? = null,
    val imageCount: Int = 0,
    val mentions: List<PostMentionDto> = emptyList(),
    val createdAt: String = "",
    val editedAt: String? = null,
    val isEdited: Boolean = false
)

data class PostResponse(
    val id: Long,
    val author: PostAuthorResponse,
    val category: String,
    val caption: String?,
    val isPublic: Boolean,
    val prepTimeBadge: String?,
    val kitchenId: Long?,
    val isRecommended: Boolean?,
    val likesCount: Int,
    val commentsCount: Int,
    val images: List<PostImageResponse>,
    val mentionedUserIds: List<Long>,
    val mentionedKitchenIds: List<Long>,
    val mentions: List<PostMentionDto> = emptyList(),
    val createdAt: String,
    val editedAt: String? = null,
    val isEdited: Boolean = false,
    val isLikedByMe: Boolean = false,
    val isBookmarked: Boolean = false,
    val topComment: CommentResponse? = null,
    val authorFollowStatus: String? = null,
    val title: String? = null,
    val repostsCount: Int = 0,
    val quotesCount: Int = 0,
    val isRepostedByMe: Boolean = false,
    val hasQuotedPost: Boolean = false,
    val quotedPost: QuotedPostSummaryDto? = null,
    val repostedBy: PostAuthorResponse? = null,
    val repostedAt: String? = null,
    val feedItemKey: String? = null
) {
    val stableKey: String get() = feedItemKey ?: "post_$id"
    val totalSharesCount: Int get() = repostsCount + quotesCount
}

data class PostAuthorResponse(
    val id: Long,
    val name: String,
    val profileImageUrl: String?,
    val isVerified: Boolean,
    val isPrivate: Boolean,
    val ownedKitchen: OwnedKitchenSummaryDto? = null,
    val handle: String? = null
)

data class PostImageResponse(
    val id: Long,
    val imageKey: String,
    val thumbnailKey: String?,
    val imageUrl: String?,
    val thumbnailUrl: String?,
    val displayOrder: Int
)

data class CommentResponse(
    val id: Long,
    val postId: Long,
    val author: PostAuthorResponse,
    val content: String,
    val createdAt: String,
    val parentCommentId: Long? = null,
    val replyToUserId: Long? = null,
    val replyToAuthorName: String? = null,
    val replyToAuthorHandle: String? = null,
    val editedAt: String? = null,
    val isEdited: Boolean = false,
    val replyCount: Int = 0,
    val replies: List<CommentResponse> = emptyList()
)

data class PagedCommentsResponse(
    val content: List<CommentResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class CreateCommentRequest(
    val content: String,
    val parentCommentId: Long? = null
)

data class UpdateCommentRequest(
    val content: String
)

data class DeleteCommentResponse(
    val deletedCommentId: Long = 0,
    val deletedCount: Int = 1,
    val commentsCount: Int = 0
)

data class LikeToggleResponse(
    val liked: Boolean,
    val likesCount: Int
)

data class BookmarkToggleResponse(
    val bookmarked: Boolean
)

data class RepostStatusResponse(
    val postId: Long = 0,
    val reposted: Boolean = false,
    val repostsCount: Int = 0,
    val quotesCount: Int = 0
)

data class CommunityUserSearchItemDto(
    val id: Long = 0,
    val name: String = "",
    val handle: String? = null,
    val bio: String? = null,
    val profileImageUrl: String? = null,
    val isVerified: Boolean = false,
    val isPrivate: Boolean = false,
    val ownedKitchen: OwnedKitchenSummaryDto? = null,
    val followersCount: Int = 0,
    val isMe: Boolean = false,
    val followStatusByMe: String? = null
)

data class CommunityUsersPageResponse(
    val content: List<CommunityUserSearchItemDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 15,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class CommunityKitchenSearchItemDto(
    val id: Long = 0,
    val ownerUserId: Long = 0,
    val name: String = "",
    val neighborhoodArea: String = "",
    val primaryCategory: String = "",
    val bio: String? = null,
    val imageUrl: String? = null,
    val rating: Double = 0.0,
    val ratingCount: Int = 0,
    val followerCount: Int = 0,
    val isVerified: Boolean = false,
    val isOwnKitchen: Boolean = false,
    val followStatusByMe: String? = null
)

data class CommunityKitchensPageResponse(
    val content: List<CommunityKitchenSearchItemDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 15,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class FollowActionResponse(
    val status: String
)

data class UploadedPostImageResponse(
    val imageKey: String,
    val thumbnailKey: String?,
    val imageUrl: String?,
    val thumbnailUrl: String?
)

data class PostImageInput(
    val imageKey: String,
    val thumbnailKey: String? = null
)

data class CreatePostRequest(
    val category: String,
    val title: String? = null,
    val caption: String? = null,
    val isPublic: Boolean? = null,
    val prepTimeBadge: String? = null,
    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,
    val images: List<PostImageInput> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),
    val mentions: List<PostMentionRequestDto>? = null,
    val quotedPostId: Long? = null
)

data class UpdatePostRequest(
    val category: String,
    val title: String? = null,
    val caption: String? = null,
    val isPublic: Boolean? = null,
    val prepTimeBadge: String? = null,
    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,
    val images: List<PostImageInput> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),
    val mentions: List<PostMentionRequestDto>? = null,
    val quotedPostId: Long? = null
)

data class FollowRequestResponse(
    val follower: PostAuthorResponse,
    val createdAt: String
)
