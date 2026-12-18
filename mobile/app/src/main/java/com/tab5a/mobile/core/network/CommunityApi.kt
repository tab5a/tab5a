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
    suspend fun toggleLike(@Path("postId") postId: Long): Response<LikeToggleResponse>

    @POST("api/community/posts/{postId}/bookmark")
    suspend fun toggleBookmark(@Path("postId") postId: Long): Response<BookmarkToggleResponse>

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

    @DELETE("api/community/comments/{commentId}")
    suspend fun deleteComment(@Path("commentId") commentId: Long): Response<Unit>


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


    @GET("api/community/follow-requests/pending")
    suspend fun getPendingFollowRequests(): Response<List<FollowRequestResponse>>

    @POST("api/community/follows/requests/{followerId}/accept")
    suspend fun acceptFollowRequest(@Path("followerId") followerId: Long): Response<FollowActionResponse>

    @POST("api/community/follows/requests/{followerId}/reject")
    suspend fun rejectFollowRequest(@Path("followerId") followerId: Long): Response<Unit>

    @GET("api/community/feed/search")
    suspend fun searchCommunity(
        @Query("q") query: String,
        @Query("type") type: String = "USER"
    ): Response<List<CommunitySearchResultDto>>

}



data class PagedFeedResponse(
    val content: List<PostResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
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
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),
    val mentionedUsers: List<MentionSummaryDto> = emptyList(),
    val mentionedKitchens: List<MentionSummaryDto> = emptyList(),
    val createdAt: String,
    val isLikedByMe: Boolean = false,
    val isBookmarked: Boolean = false,
    val followStatus: String? = null,
    val topComment: CommentResponse? = null
)

data class PostAuthorResponse(
    val id: Long,
    val name: String,
    val profileImageUrl: String?,
    val isVerified: Boolean,
    val isPrivate: Boolean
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
    val createdAt: String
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
    val content: String
)

data class LikeToggleResponse(
    val liked: Boolean,
    val likesCount: Int
)

data class BookmarkToggleResponse(
    val bookmarked: Boolean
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
    val caption: String? = null,
    val isPublic: Boolean? = null,
    val prepTimeBadge: String? = null,
    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,
    val images: List<PostImageInput> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList()
)

data class UpdatePostRequest(
    val category: String,
    val caption: String? = null,
    val isPublic: Boolean? = null,
    val prepTimeBadge: String? = null,
    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,
    val images: List<PostImageInput> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList()
)

data class FollowRequestResponse(
    val follower: PostAuthorResponse,
    val createdAt: String
)

data class CommunitySearchResultDto(
    val id: Long,
    val name: String,
    val avatarUrl: String?,
    val type: String
)

data class MentionSummaryDto(
    val id: Long,
    val name: String
)


