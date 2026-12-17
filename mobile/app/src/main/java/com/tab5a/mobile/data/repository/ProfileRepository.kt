package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.PostsPageResponseDto
import com.tab5a.mobile.core.network.ProfileApi
import com.tab5a.mobile.core.network.UpdateProfilePrivacyRequestDto
import com.tab5a.mobile.core.network.UserProfileDto

open class ProfileRepository(
    private val profileApi: ProfileApi
) {
    open suspend fun getMyProfile(): UserProfileDto = profileApi.getMyProfile()

    open suspend fun getMyPosts(page: Int = 0, size: Int = 10): PostsPageResponseDto =
        profileApi.getMyPosts(page = page, size = size)

    open suspend fun getMySavedPosts(page: Int = 0, size: Int = 10): PostsPageResponseDto =
        profileApi.getMySavedPosts(page = page, size = size)

    open suspend fun updatePrivacy(isPrivate: Boolean): UserProfileDto =
        profileApi.updatePrivacy(UpdateProfilePrivacyRequestDto(isPrivate = isPrivate))
}
