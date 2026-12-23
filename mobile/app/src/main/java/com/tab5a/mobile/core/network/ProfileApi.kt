package com.tab5a.mobile.core.network

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

data class OwnedKitchenSummaryDto(
    val id: Long? = null,
    val name: String = "",
    val neighborhoodArea: String? = null,
    val imageUrl: String? = null,
    val isActive: Boolean = false
)

data class AuthorSummaryDto(
    val id: Long = 0,
    val name: String = "",
    val handle: String? = null,
    val role: String = "CUSTOMER",
    val profileImageUrl: String? = null,
    val isVerified: Boolean = false,
    val ownedKitchen: OwnedKitchenSummaryDto? = null
)

data class UserProfileDto(
    val id: Long = 0,
    val name: String = "",
    val handle: String? = null,
    val email: String = "",
    val role: String = "CUSTOMER",
    val bio: String? = null,
    val location: String? = null,
    val profileImageUrl: String? = null,
    val isPrivate: Boolean = false,
    val isVerified: Boolean = false,
    val postsCount: Long = 0,
    val savedPostsCount: Long = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val ownedKitchen: OwnedKitchenSummaryDto? = null,
    val createdAt: String = ""
)

data class PublicProfileDto(
    val id: Long = 0,
    val name: String = "",
    val handle: String? = null,
    val role: String = "CUSTOMER",
    val bio: String? = null,
    val location: String? = null,
    val profileImageUrl: String? = null,
    val isPrivate: Boolean = false,
    val isVerified: Boolean = false,
    val postsCount: Long = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val ownedKitchen: OwnedKitchenSummaryDto? = null,
    val createdAt: String = "",
    val isMe: Boolean = false,
    val followStatusByMe: String? = null,
    val followsMe: Boolean = false,
    val canViewContent: Boolean = true
)

data class UpdateProfileRequestDto(
    val name: String? = null,
    val handle: String? = null,
    val bio: String? = null,
    val location: String? = null
)

data class HandleAvailabilityDto(
    val handle: String = "",
    val available: Boolean = false,
    val reason: String? = null
)

data class PostImageDto(
    val id: Long = 0,
    val imageKey: String = "",
    val thumbnailKey: String? = null,
    val imageUrl: String? = null,
    val thumbnailUrl: String? = null,
    val displayOrder: Int = 0
)

data class CommunityPostDto(
    val id: Long = 0,
    val authorId: Long = 0,
    val author: AuthorSummaryDto? = null,
    val category: String = "",
    val title: String? = null,
    val caption: String? = null,
    val isPublic: Boolean = true,
    val prepTimeBadge: String? = null,
    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    @SerializedName("isLikedByMe")
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
    val images: List<PostImageDto> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),
    val mentions: List<PostMentionDto> = emptyList(),
    val createdAt: String = "",
    val editedAt: String? = null,
    val isEdited: Boolean = false,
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

data class PostsPageResponseDto(
    val content: List<CommunityPostDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 10,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class CommunityCommentDto(
    val id: Long = 0,
    val postId: Long = 0,
    val authorId: Long = 0,
    val author: AuthorSummaryDto = AuthorSummaryDto(),
    val content: String = "",
    val createdAt: String = ""
)

data class UpdateProfilePrivacyRequestDto(
    val isPrivate: Boolean
)

interface ProfileApi {
    @GET("/api/profiles/me")
    suspend fun getMyProfile(): UserProfileDto

    @PATCH("/api/profiles/me")
    suspend fun updateMyProfile(
        @Body request: UpdateProfileRequestDto
    ): UserProfileDto

    @GET("/api/profiles/handle-availability")
    suspend fun checkHandleAvailability(
        @Query("handle") handle: String
    ): HandleAvailabilityDto

    @Multipart
    @PUT("/api/profiles/me/avatar")
    suspend fun uploadAvatar(
        @Part file: MultipartBody.Part
    ): UserProfileDto

    @DELETE("/api/profiles/me/avatar")
    suspend fun removeAvatar(): UserProfileDto

    @GET("/api/profiles/me/posts")
    suspend fun getMyPosts(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PostsPageResponseDto

    @GET("/api/profiles/me/saved-posts")
    suspend fun getMySavedPosts(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PostsPageResponseDto

    @PATCH("/api/profiles/me/privacy")
    suspend fun updatePrivacy(
        @Body request: UpdateProfilePrivacyRequestDto
    ): UserProfileDto

    @GET("/api/profiles/{userId}")
    suspend fun getPublicProfile(
        @Path("userId") userId: Long
    ): PublicProfileDto

    @GET("/api/profiles/{userId}/posts")
    suspend fun getUserPosts(
        @Path("userId") userId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 10
    ): PostsPageResponseDto
}
