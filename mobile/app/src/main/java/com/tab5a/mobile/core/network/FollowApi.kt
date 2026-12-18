package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class FollowUserDto(
    val user: AuthorSummaryDto = AuthorSummaryDto(),
    val bio: String? = null,
    val isMe: Boolean = false,
    val followStatusByMe: String? = null,
    val followsMe: Boolean = false,
    val followedAt: String = ""
)

data class FollowUsersPageResponseDto(
    val content: List<FollowUserDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class FollowActionResponseDto(
    val followerId: Long = 0,
    val followingId: Long = 0,
    val status: String = ""
)

interface FollowApi {
    @GET("/api/profiles/{userId}/followers")
    suspend fun getFollowers(
        @Path("userId") userId: Long,
        @Query("q") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): FollowUsersPageResponseDto

    @GET("/api/profiles/{userId}/following")
    suspend fun getFollowing(
        @Path("userId") userId: Long,
        @Query("q") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): FollowUsersPageResponseDto

    @GET("/api/profiles/me/follow-requests")
    suspend fun getPendingFollowRequests(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): FollowUsersPageResponseDto

    @DELETE("/api/profiles/me/followers/{followerId}")
    suspend fun removeFollower(
        @Path("followerId") followerId: Long
    ): Response<Unit>

    // Mutation endpoints exposed by feat/TAB-333-community-feed (FollowController)
    @POST("/api/community/follows/{targetUserId}")
    suspend fun followUser(
        @Path("targetUserId") targetUserId: Long
    ): FollowActionResponseDto

    @DELETE("/api/community/follows/{targetUserId}")
    suspend fun unfollowUser(
        @Path("targetUserId") targetUserId: Long
    ): Response<Unit>

    @POST("/api/community/follows/requests/{followerId}/accept")
    suspend fun acceptFollowRequest(
        @Path("followerId") followerId: Long
    ): FollowActionResponseDto

    @POST("/api/community/follows/requests/{followerId}/reject")
    suspend fun rejectFollowRequest(
        @Path("followerId") followerId: Long
    ): Response<Unit>
}
