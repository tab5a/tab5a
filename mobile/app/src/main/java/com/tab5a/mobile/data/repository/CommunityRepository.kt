package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.BookmarkToggleResponse
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.CommunityApi
import com.tab5a.mobile.core.network.CreateCommentRequest
import com.tab5a.mobile.core.network.CreatePostRequest
import com.tab5a.mobile.core.network.FollowActionResponse
import com.tab5a.mobile.core.network.FollowRequestResponse
import com.tab5a.mobile.core.network.LikeToggleResponse
import com.tab5a.mobile.core.network.PagedCommentsResponse
import com.tab5a.mobile.core.network.PagedFeedResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.UpdatePostRequest
import com.tab5a.mobile.core.network.UploadedPostImageResponse
import okhttp3.MultipartBody
import retrofit2.Response
import com.tab5a.mobile.core.network.CommunitySearchResultDto

class CommunityRepository(
    private val api: CommunityApi = ApiClient.communityApi
) {

    suspend fun getForYouFeed(
        category: String? = null,
        sort: String = "LATEST",
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getForYouFeed(category = category, sort = sort, page = page, size = size)
    }

    suspend fun getFollowingFeed(
        category: String? = null,
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getFollowingFeed(category = category, page = page, size = size)
    }


    suspend fun uploadPostImages(
        files: List<MultipartBody.Part>
    ): Result<List<UploadedPostImageResponse>> = safeApiCall {
        api.uploadPostImages(files)
    }

    suspend fun createPost(request: CreatePostRequest): Result<PostResponse> = safeApiCall {
        api.createPost(request)
    }

    suspend fun getPostById(postId: Long): Result<PostResponse> = safeApiCall {
        api.getPostById(postId)
    }

    suspend fun updatePost(postId: Long, request: UpdatePostRequest): Result<PostResponse> = safeApiCall {
        api.updatePost(postId, request)
    }

    suspend fun deletePost(postId: Long): Result<Unit> = safeUnitApiCall {
        api.deletePost(postId)
    }

    suspend fun toggleLike(postId: Long): Result<LikeToggleResponse> = safeApiCall {
        api.toggleLike(postId)
    }

    suspend fun toggleBookmark(postId: Long): Result<BookmarkToggleResponse> = safeApiCall {
        api.toggleBookmark(postId)
    }

    suspend fun getBookmarkedPosts(
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getBookmarkedPosts(page = page, size = size)
    }

    suspend fun getPostComments(
        postId: Long,
        page: Int = 0,
        size: Int = 20
    ): Result<PagedCommentsResponse> = safeApiCall {
        api.getPostComments(postId = postId, page = page, size = size)
    }

    suspend fun addComment(postId: Long, content: String): Result<CommentResponse> = safeApiCall {
        api.addComment(postId, CreateCommentRequest(content))
    }

    suspend fun deleteComment(commentId: Long): Result<Unit> = safeUnitApiCall {
        api.deleteComment(commentId)
    }

    suspend fun followUser(targetUserId: Long): Result<FollowActionResponse> = safeApiCall {
        api.followUser(targetUserId)
    }

    suspend fun unfollowUser(targetUserId: Long): Result<Unit> = safeUnitApiCall {
        api.unfollowUser(targetUserId)
    }

    suspend fun getPendingFollowRequests(): Result<List<FollowRequestResponse>> = safeApiCall {
        api.getPendingFollowRequests()
    }

    suspend fun acceptFollowRequest(followerId: Long): Result<Unit> = safeApiCall {
        api.acceptFollowRequest(followerId)
    }.map { }

    suspend fun rejectFollowRequest(followerId: Long): Result<Unit> = safeUnitApiCall {
        api.rejectFollowRequest(followerId)
    }

    private suspend fun <T> safeApiCall(call: suspend () -> Response<T>): Result<T> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("Empty response body (${response.code()})"))
                }
            } else {
                val errorMsg = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                    ?: "Request failed with code ${response.code()}"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun safeUnitApiCall(call: suspend () -> Response<Unit>): Result<Unit> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                val errorMsg = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                    ?: "Request failed with code ${response.code()}"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchCommunity(
        query: String,
        type: String = "USER"
    ): Result<List<CommunitySearchResultDto>> = safeApiCall {
        api.searchCommunity(query = query, type = type)
    }

}