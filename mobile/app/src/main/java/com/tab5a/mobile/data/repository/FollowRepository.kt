package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.FollowActionResponseDto
import com.tab5a.mobile.core.network.FollowApi
import com.tab5a.mobile.core.network.FollowUsersPageResponseDto
import retrofit2.HttpException

open class FollowRepository(
    private val followApi: FollowApi
) {
    open suspend fun getFollowers(
        userId: Long,
        query: String? = null,
        page: Int = 0,
        size: Int = 20
    ): FollowUsersPageResponseDto =
        followApi.getFollowers(userId = userId, query = query, page = page, size = size)

    open suspend fun getFollowing(
        userId: Long,
        query: String? = null,
        page: Int = 0,
        size: Int = 20
    ): FollowUsersPageResponseDto =
        followApi.getFollowing(userId = userId, query = query, page = page, size = size)

    open suspend fun getPendingFollowRequests(
        page: Int = 0,
        size: Int = 20
    ): FollowUsersPageResponseDto =
        followApi.getPendingFollowRequests(page = page, size = size)

    open suspend fun removeFollower(followerId: Long) {
        val response = followApi.removeFollower(followerId)
        if (!response.isSuccessful) throw HttpException(response)
    }

    open suspend fun followUser(targetUserId: Long): FollowActionResponseDto =
        followApi.followUser(targetUserId)

    open suspend fun unfollowUser(targetUserId: Long) {
        val response = followApi.unfollowUser(targetUserId)
        if (!response.isSuccessful) throw HttpException(response)
    }

    open suspend fun acceptFollowRequest(followerId: Long): FollowActionResponseDto =
        followApi.acceptFollowRequest(followerId)

    open suspend fun rejectFollowRequest(followerId: Long) {
        val response = followApi.rejectFollowRequest(followerId)
        if (!response.isSuccessful) throw HttpException(response)
    }
}
