package com.tab5a.mobile.data.repository

import com.google.gson.Gson
import com.tab5a.mobile.core.network.KycDocumentUploadResponseDto
import com.tab5a.mobile.core.network.PhoneVerificationStatusResponseDto
import com.tab5a.mobile.core.network.StartPhoneVerificationRequestDto
import com.tab5a.mobile.core.network.StartPhoneVerificationResponseDto
import com.tab5a.mobile.core.network.SubmitVendorApplicationRequestDto
import com.tab5a.mobile.core.network.ValidationErrorResponseDto
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorOnboardingApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

class OnboardingApiException(
    val statusCode: Int,
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap()
) : RuntimeException(message)

// parses structured 400 validation payloads or standard Spring error JSON bodies
internal fun parseApiError(
    response: Response<*>,
    defaultMessage: String,
    gson: Gson = Gson()
): OnboardingApiException {
    val code = response.code()
    val rawBody = try {
        response.errorBody()?.string()
    } catch (_: Exception) {
        null
    }

    val parsed = rawBody?.takeIf { it.isNotBlank() }?.let { body ->
        try {
            gson.fromJson(body, ValidationErrorResponseDto::class.java)
        } catch (_: Exception) {
            null
        }
    }

    val fieldErrors = parsed?.fieldErrors.orEmpty()
    val message = when {
        fieldErrors.isNotEmpty() -> fieldErrors.values.first()
        !parsed?.message.isNullOrBlank() -> parsed!!.message!!
        !parsed?.error.isNullOrBlank() && code != 400 -> parsed!!.error!!
        code == 400 -> "Please check your input and try again."
        code == 401 -> "Your session has expired. Please sign in again."
        code == 403 -> "You do not have permission to perform this action."
        code == 404 -> "Requested application was not found."
        code == 409 -> "This action conflicts with the current application state."
        else -> "$defaultMessage ($code)"
    }

    return OnboardingApiException(
        statusCode = code,
        message = message,
        fieldErrors = fieldErrors
    )
}

open class VendorOnboardingRepository(
    private val api: VendorOnboardingApi
) {
    open suspend fun startPhoneVerification(phoneNumber: String): StartPhoneVerificationResponseDto {
        val response = api.startPhoneVerification(StartPhoneVerificationRequestDto(phoneNumber))
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        throw parseApiError(response, "Failed to start WhatsApp verification")
    }

    open suspend fun getPhoneVerificationStatus(challengeId: String): PhoneVerificationStatusResponseDto {
        val response = api.getPhoneVerificationStatus(challengeId)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        throw parseApiError(response, "Failed to check verification status")
    }

    open suspend fun simulatePhoneVerification(challengeId: String): PhoneVerificationStatusResponseDto {
        val response = api.simulatePhoneVerification(challengeId)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        throw parseApiError(response, "Failed to simulate WhatsApp verification")
    }

    open suspend fun uploadKycDocument(
        documentType: String,
        jpegBytes: ByteArray
    ): KycDocumentUploadResponseDto {
        val fileBody = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val fileName = "${documentType.lowercase()}.jpg"
        val filePart = MultipartBody.Part.createFormData("file", fileName, fileBody)
        val response = api.uploadKycDocument(documentType, filePart)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        throw parseApiError(response, "Failed to upload verification photo")
    }

    // vend-01: submit a new vendor onboarding application (201 Created)
    open suspend fun submitApplication(
        request: SubmitVendorApplicationRequestDto
    ): VendorApplicationResponseDto {
        val response = api.submitApplication(request)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        val err = parseApiError(response, "Failed to submit application")
        val friendlyMessage = when (err.statusCode) {
            403 -> "Only eligible customer accounts can submit a vendor application."
            409 -> if (err.message == "This action conflicts with the current application state.") {
                "You already have a pending vendor application."
            } else {
                err.message
            }
            else -> err.message
        }
        throw OnboardingApiException(err.statusCode, friendlyMessage, err.fieldErrors)
    }

    // vend-03: fetch latest application; returns null when backend responds 404 (not applied yet)
    open suspend fun getMyLatestApplication(): VendorApplicationResponseDto? {
        val response = api.getMyLatestApplication()
        if (response.isSuccessful) {
            return response.body()
        }
        if (response.code() == 404) {
            return null
        }
        throw parseApiError(response, "Failed to load application status")
    }

    // vend-03: withdraw a PENDING application owned by the authenticated user
    open suspend fun withdrawApplication(applicationId: Long): VendorApplicationResponseDto {
        val response = api.withdrawApplication(applicationId)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        val err = parseApiError(response, "Failed to withdraw application")
        val friendlyMessage = when (err.statusCode) {
            403 -> "You do not have permission to withdraw this application."
            409 -> "Only pending applications can be withdrawn."
            else -> err.message
        }
        throw OnboardingApiException(err.statusCode, friendlyMessage, err.fieldErrors)
    }
}