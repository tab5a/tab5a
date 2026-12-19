package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.BookmarkToggleResponse
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.CommunityApi
import com.tab5a.mobile.core.network.CommunityKitchensPageResponse
import com.tab5a.mobile.core.network.CommunityUsersPageResponse
import com.tab5a.mobile.core.network.CreateCommentRequest
import com.tab5a.mobile.core.network.CreatePostRequest
import com.tab5a.mobile.core.network.DeleteCommentResponse
import com.tab5a.mobile.core.network.FollowActionResponse
import com.tab5a.mobile.core.network.FollowRequestResponse
import com.tab5a.mobile.core.network.LikeToggleResponse
import com.tab5a.mobile.core.network.MentionSuggestionDto
import com.tab5a.mobile.core.network.PagedCommentsResponse
import com.tab5a.mobile.core.network.PagedFeedResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.RepostStatusResponse
import com.tab5a.mobile.core.network.UpdateCommentRequest
import com.tab5a.mobile.core.network.UpdatePostRequest
import com.tab5a.mobile.core.network.UploadedPostImageResponse
import kotlinx.coroutines.CancellationException
import okhttp3.MultipartBody
import retrofit2.Response

class ApiHttpException(val code: Int, message: String) : Exception(message)

open class CommunityRepository(
    private val api: CommunityApi = ApiClient.communityApi
) {

    open suspend fun getForYouFeed(
        category: String? = null,
        sort: String = "LATEST",
        audience: String = "ALL",
        query: String? = null,
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getForYouFeed(
            category = category,
            sort = sort,
            audience = audience,
            query = query?.trim()?.takeIf { it.isNotEmpty() },
            page = page,
            size = size
        )
    }

    open suspend fun getFollowingFeed(
        category: String? = null,
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getFollowingFeed(category = category, page = page, size = size)
    }

    open suspend fun searchUsers(
        query: String,
        page: Int = 0,
        size: Int = 15
    ): Result<CommunityUsersPageResponse> = safeApiCall {
        api.searchUsers(query = query.trim(), page = page, size = size)
    }

    open suspend fun searchKitchens(
        query: String,
        page: Int = 0,
        size: Int = 15
    ): Result<CommunityKitchensPageResponse> = safeApiCall {
        api.searchKitchens(query = query.trim(), page = page, size = size)
    }

    open suspend fun searchMentions(
        query: String,
        limit: Int = 8
    ): Result<List<MentionSuggestionDto>> = safeApiCall {
        api.searchMentions(query = query.trim(), limit = limit)
    }


    suspend fun uploadPostImages(
        files: List<MultipartBody.Part>
    ): Result<List<UploadedPostImageResponse>> = safeApiCall {
        api.uploadPostImages(files)
    }

    open suspend fun createPost(request: CreatePostRequest): Result<PostResponse> = safeApiCall {
        api.createPost(request)
    }

    open suspend fun getPostById(postId: Long): Result<PostResponse> = safeApiCall {
        api.getPostById(postId)
    }

    open suspend fun updatePost(postId: Long, request: UpdatePostRequest): Result<PostResponse> = safeApiCall {
        api.updatePost(postId, request)
    }

    open suspend fun deletePost(postId: Long): Result<Unit> = safeUnitApiCall {
        api.deletePost(postId)
    }

    open suspend fun likePost(postId: Long): Result<LikeToggleResponse> = safeApiCall {
        api.likePost(postId)
    }

    open suspend fun unlikePost(postId: Long): Result<LikeToggleResponse> = safeApiCall {
        api.unlikePost(postId)
    }

    open suspend fun bookmarkPost(postId: Long): Result<BookmarkToggleResponse> = safeApiCall {
        api.bookmarkPost(postId)
    }

    open suspend fun unbookmarkPost(postId: Long): Result<BookmarkToggleResponse> = safeApiCall {
        api.unbookmarkPost(postId)
    }

    open suspend fun repostPost(postId: Long): Result<RepostStatusResponse> = safeApiCall {
        api.repostPost(postId)
    }

    open suspend fun unrepostPost(postId: Long): Result<RepostStatusResponse> = safeApiCall {
        api.unrepostPost(postId)
    }

    suspend fun getBookmarkedPosts(
        page: Int = 0,
        size: Int = 10
    ): Result<PagedFeedResponse> = safeApiCall {
        api.getBookmarkedPosts(page = page, size = size)
    }

    open suspend fun getPostComments(
        postId: Long,
        page: Int = 0,
        size: Int = 20
    ): Result<PagedCommentsResponse> = safeApiCall {
        api.getPostComments(postId = postId, page = page, size = size)
    }

    open suspend fun addComment(
        postId: Long,
        content: String,
        parentCommentId: Long? = null
    ): Result<CommentResponse> = safeApiCall {
        api.addComment(postId, CreateCommentRequest(content = content, parentCommentId = parentCommentId))
    }

    open suspend fun editPostComment(
        postId: Long,
        commentId: Long,
        content: String
    ): Result<CommentResponse> = safeApiCall {
        api.editPostComment(postId, commentId, UpdateCommentRequest(content = content))
    }

    open suspend fun deletePostComment(postId: Long, commentId: Long): Result<DeleteCommentResponse> = safeApiCall {
        api.deletePostComment(postId, commentId)
    }

    open suspend fun deleteComment(commentId: Long): Result<DeleteCommentResponse> = safeApiCall {
        api.deleteComment(commentId)
    }

    open suspend fun followUser(targetUserId: Long): Result<FollowActionResponse> = safeApiCall {
        api.followUser(targetUserId)
    }

    open suspend fun unfollowUser(targetUserId: Long): Result<Unit> = safeUnitApiCall {
        api.unfollowUser(targetUserId)
    }

    suspend fun getPendingFollowRequests(): Result<List<FollowRequestResponse>> = safeApiCall {
        api.getPendingFollowRequests()
    }

    suspend fun acceptFollowRequest(followerId: Long): Result<Unit> = safeUnitApiCall {
        api.acceptFollowRequest(followerId)
    }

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
                val raw = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                val parsed = raw?.let {
                    Regex("\"(?:message|error)\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
                }
                Result.failure(ApiHttpException(response.code(), parsed ?: raw ?: "Request failed with code ${response.code()}"))
            }
        } catch (e: CancellationException) {
            throw e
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
                val raw = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                val parsed = raw?.let {
                    Regex("\"(?:message|error)\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1)
                }
                Result.failure(ApiHttpException(response.code(), parsed ?: raw ?: "Request failed with code ${response.code()}"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}