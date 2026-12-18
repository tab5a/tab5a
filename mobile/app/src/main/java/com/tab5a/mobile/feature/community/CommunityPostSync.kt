package com.tab5a.mobile.feature.community

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Lightweight in-process event bus keeping post engagement, reposts, bookmarks,
 * comments, and follow states synchronized across Community, Post Detail,
 * Profile (My Posts & Saved Posts), Public Profile, and Kitchen Details.
 */
object CommunityPostSync {

    private val _events = MutableSharedFlow<PostSyncEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<PostSyncEvent> = _events.asSharedFlow()

    fun emit(event: PostSyncEvent) {
        _events.tryEmit(event)
    }
}

sealed interface PostSyncEvent {
    data class InteractionUpdated(
        val postId: Long,
        val isLikedByMe: Boolean? = null,
        val likesCount: Int? = null,
        val isBookmarked: Boolean? = null,
        val isRepostedByMe: Boolean? = null,
        val repostsCount: Int? = null,
        val quotesCount: Int? = null,
        val commentsCountDelta: Int? = null,
        val commentsCount: Int? = null
    ) : PostSyncEvent

    data class FollowUpdated(
        val userId: Long,
        val status: String?
    ) : PostSyncEvent

    data object PostCreated : PostSyncEvent
    data class PostDeleted(val postId: Long) : PostSyncEvent
}

/** Canonical deep-link URL matching AndroidManifest's `tab5a://community/posts` filter. */
fun canonicalPostUrl(postId: Long): String = "tab5a://community/posts/$postId"
