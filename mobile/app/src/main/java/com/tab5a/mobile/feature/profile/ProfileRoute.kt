package com.tab5a.mobile.feature.profile

import androidx.compose.runtime.saveable.listSaver

enum class FollowListTab {
    FOLLOWERS,
    FOLLOWING,
    REQUESTS
}

sealed class ProfileRoute {
    data object EditProfile : ProfileRoute()

    data class FollowList(
        val userId: Long,
        val initialTab: FollowListTab,
        val displayName: String,
        val handle: String?,
        val isOwnProfile: Boolean,
        val isPrivate: Boolean,
        val followersCount: Int,
        val followingCount: Int
    ) : ProfileRoute()

    data class PublicProfile(
        val userId: Long
    ) : ProfileRoute()
}

private const val TYPE_EDIT = "edit"
private const val TYPE_FOLLOW = "follow"
private const val TYPE_PUBLIC = "public"
private const val FIELD_SEP = "\u001F"

val ProfileRouteStackSaver = listSaver<List<ProfileRoute>, String>(
    save = { stack ->
        stack.map { route ->
            when (route) {
                ProfileRoute.EditProfile -> TYPE_EDIT
                is ProfileRoute.FollowList -> listOf(
                    TYPE_FOLLOW,
                    route.userId.toString(),
                    route.initialTab.name,
                    route.displayName.replace(FIELD_SEP, " "),
                    route.handle.orEmpty().replace(FIELD_SEP, ""),
                    route.isOwnProfile.toString(),
                    route.isPrivate.toString(),
                    route.followersCount.toString(),
                    route.followingCount.toString()
                ).joinToString(FIELD_SEP)
                is ProfileRoute.PublicProfile -> "$TYPE_PUBLIC$FIELD_SEP${route.userId}"
            }
        }
    },
    restore = { encoded ->
        encoded.mapNotNull { entry ->
            val parts = entry.split(FIELD_SEP)
            when (parts.firstOrNull()) {
                TYPE_EDIT -> ProfileRoute.EditProfile
                TYPE_FOLLOW -> {
                    if (parts.size < 9) return@mapNotNull null
                    val userId = parts[1].toLongOrNull() ?: return@mapNotNull null
                    val tab = runCatching { FollowListTab.valueOf(parts[2]) }.getOrDefault(FollowListTab.FOLLOWERS)
                    ProfileRoute.FollowList(
                        userId = userId,
                        initialTab = tab,
                        displayName = parts[3],
                        handle = parts[4].takeIf { it.isNotEmpty() },
                        isOwnProfile = parts[5].toBooleanStrictOrNull() ?: false,
                        isPrivate = parts[6].toBooleanStrictOrNull() ?: false,
                        followersCount = parts[7].toIntOrNull() ?: 0,
                        followingCount = parts[8].toIntOrNull() ?: 0
                    )
                }
                TYPE_PUBLIC -> {
                    val userId = parts.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                    ProfileRoute.PublicProfile(userId)
                }
                else -> null
            }
        }
    }
)
