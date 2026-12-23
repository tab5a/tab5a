package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.CommunityKitchenSearchItemDto
import com.tab5a.mobile.core.network.CommunityUserSearchItemDto
import com.tab5a.mobile.core.network.PostResponse

/** Default browse-mode tabs (when Community search is collapsed). */
enum class FeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following")
}

/** Search-mode tabs (when Community search is expanded). */
enum class CommunitySearchTab(val label: String) {
    USERS("Users"),
    KITCHENS("Kitchens")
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
    REVIEWS("Reviews", "⭐", categoryParam = "REVIEWS"),
    HEALTHY("Healthy", "🥗", categoryParam = "HEALTHY")
}

data class CommunityFeedUiState(
    // Browse mode (preserved independently while searching)
    val selectedTab: FeedTab = FeedTab.FOR_YOU,
    val selectedTopic: FeedTopic? = null,
    val posts: List<PostResponse> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 0,
    val hasNext: Boolean = false,
    val feedLoadError: String? = null,

    // Search mode (independent of browse mode)
    val searchTab: CommunitySearchTab = CommunitySearchTab.USERS,
    val searchQuery: String = "",
    val userResults: List<CommunityUserSearchItemDto> = emptyList(),
    val kitchenResults: List<CommunityKitchenSearchItemDto> = emptyList(),
    val usersPage: Int = 0,
    val usersHasNext: Boolean = false,
    val kitchensPage: Int = 0,
    val kitchensHasNext: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingMoreSearch: Boolean = false,
    val searchError: String? = null,

    // Shared interaction & follow state
    val followStatusByAuthorId: Map<Long, String> = emptyMap(),
    val pendingFollowAuthorIds: Set<Long> = emptySet(),
    val pendingLikePostIds: Set<Long> = emptySet(),
    val pendingBookmarkPostIds: Set<Long> = emptySet(),
    val pendingRepostPostIds: Set<Long> = emptySet(),

    val errorMessage: String? = null,
    val toastMessage: String? = null
)
