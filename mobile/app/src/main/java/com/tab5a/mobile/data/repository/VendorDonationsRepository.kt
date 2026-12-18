package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.CharityPartnerDto
import com.tab5a.mobile.core.network.DonationBatchDto
import com.tab5a.mobile.core.network.DonationImpactDto
import com.tab5a.mobile.core.network.DonationPageDto
import com.tab5a.mobile.core.network.ImageValidationResponseDto
import com.tab5a.mobile.core.network.SaveDonationRequestDto
import com.tab5a.mobile.core.network.VendorDonationsApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

open class VendorDonationsRepository(
    private val api: VendorDonationsApi
) {
    open suspend fun listDonations(
        statusGroup: String,
        page: Int = 0,
        size: Int = 20
    ): DonationPageDto = api.listDonations(statusGroup, page, size)

    open suspend fun getImpact(): DonationImpactDto = api.getImpact()

    open suspend fun listCharityPartners(): List<CharityPartnerDto> = api.listCharityPartners()

    open suspend fun createDonation(request: SaveDonationRequestDto): DonationBatchDto =
        api.createDonation(request)

    open suspend fun updateDonation(id: Long, request: SaveDonationRequestDto): DonationBatchDto =
        api.updateDonation(id, request)

    open suspend fun uploadPhoto(id: Long, bytes: ByteArray, mimeType: String): ImageValidationResponseDto {
        val fileName = if (mimeType == "image/png") "donation.png" else "donation.jpg"
        val part = MultipartBody.Part.createFormData("file", fileName, bytes.toRequestBody(mimeType.toMediaType()))
        return api.uploadPhoto(id, part)
    }

    open suspend fun markHandedOver(id: Long): DonationBatchDto = api.markHandedOver(id)

    open suspend fun cancelDonation(id: Long): DonationBatchDto = api.cancelDonation(id)
}
