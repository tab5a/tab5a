package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.CommunitySearchResultDto
import com.tab5a.mobile.core.network.PostResponse

enum class FeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following")
}

enum class FeedTopic(
    val label: String,
    val emoji: String,
    val categoryParam: String?,
    val sortParam: String = "LATEST"
) {
    TRENDING("Trending", "🔥", categoryParam = null, sortParam = "TRENDING"),
    RECIPES("Recipes", "🍝", categoryParam = "RECIPES"),
    KITCHEN_HACKS("Kitchen Hacks", "💡", categoryParam = "KITCHEN_HACKS"),
    REVIEWS("Alexandria Reviews", "⭐", categoryParam = "REVIEWS"),
    HEALTHY("Healthy", "🥗", categoryParam = "HEALTHY")
}

data class CommunityFeedUiState(
    val selectedTab: FeedTab = FeedTab.FOR_YOU,
    val selectedTopic: FeedTopic? = null, // null = All Latest
    val posts: List<PostResponse> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 0,
    val hasNext: Boolean = false,
    val errorMessage: String? = null,

    val followStatusByAuthorId: Map<Long, String> = emptyMap(),

    val activeCommentsPostId: Long? = null,
    val comments: List<CommentResponse> = emptyList(),
    val isCommentsLoading: Boolean = false,
    val isSendingComment: Boolean = false,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchType: String = "USER",
    val searchResults: List<CommunitySearchResultDto> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null

)