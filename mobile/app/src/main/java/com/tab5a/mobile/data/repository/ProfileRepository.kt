package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.HandleAvailabilityDto
import com.tab5a.mobile.core.network.PostsPageResponseDto
import com.tab5a.mobile.core.network.ProfileApi
import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.core.network.UpdateProfilePrivacyRequestDto
import com.tab5a.mobile.core.network.UpdateProfileRequestDto
import com.tab5a.mobile.core.network.UserProfileDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

open class ProfileRepository(
    private val profileApi: ProfileApi
) {
    open suspend fun getMyProfile(): UserProfileDto = profileApi.getMyProfile()

    open suspend fun updateMyProfile(request: UpdateProfileRequestDto): UserProfileDto =
        profileApi.updateMyProfile(request)

    open suspend fun checkHandleAvailability(handle: String): HandleAvailabilityDto =
        profileApi.checkHandleAvailability(handle)

    open suspend fun uploadAvatar(bytes: ByteArray, fileName: String, mimeType: String): UserProfileDto {
        val body = bytes.toRequestBody(mimeType.toMediaType())
        val part = MultipartBody.Part.createFormData("file", fileName, body)
        return profileApi.uploadAvatar(part)
    }

    open suspend fun removeAvatar(): UserProfileDto = profileApi.removeAvatar()

    open suspend fun getMyPosts(page: Int = 0, size: Int = 10): PostsPageResponseDto =
        profileApi.getMyPosts(page = page, size = size)

    open suspend fun getMySavedPosts(page: Int = 0, size: Int = 10): PostsPageResponseDto =
        profileApi.getMySavedPosts(page = page, size = size)

    open suspend fun updatePrivacy(isPrivate: Boolean): UserProfileDto =
        profileApi.updatePrivacy(UpdateProfilePrivacyRequestDto(isPrivate = isPrivate))

    open suspend fun getPublicProfile(userId: Long): PublicProfileDto =
        profileApi.getPublicProfile(userId)

    open suspend fun getUserPosts(userId: Long, page: Int = 0, size: Int = 10): PostsPageResponseDto =
        profileApi.getUserPosts(userId = userId, page = page, size = size)
}
