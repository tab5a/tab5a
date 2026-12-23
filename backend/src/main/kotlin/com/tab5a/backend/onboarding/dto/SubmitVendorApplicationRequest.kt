package com.tab5a.backend.onboarding.dto

import com.tab5a.backend.onboarding.model.CulinaryCategory
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

// vend-01 (TAB-160): request payload for submitting a vendor onboarding application
data class SubmitVendorApplicationRequest(
    @field:NotBlank(message = "Kitchen name is required")
    @field:Size(min = 2, max = 120, message = "Kitchen name must be between 2 and 120 characters")
    val kitchenName: String,

    @field:NotBlank(message = "Phone number is required")
    @field:Pattern(
        regexp = "^\\+201[0125][0-9]{8}$",
        message = "Phone number must be a valid Egyptian mobile number in +20 format (e.g., +201012345678)"
    )
    val phoneNumber: String,

    @field:NotBlank(message = "Neighborhood area is required")
    @field:Size(max = 100, message = "Neighborhood area must be at most 100 characters")
    val neighborhoodArea: String,

    @field:NotBlank(message = "Exact address is required")
    @field:Size(max = 255, message = "Exact address must be at most 255 characters")
    val exactAddress: String,

    val primaryCategory: CulinaryCategory,

    @field:Size(max = 180, message = "Kitchen bio must be at most 180 characters")
    val kitchenBio: String? = null,

    @field:AssertTrue(message = "You must accept the Partner Terms & Food Quality Standards")
    val acceptedTerms: Boolean = false,

    @field:NotBlank(message = "Please verify your phone number via WhatsApp before submitting")
    val phoneVerificationId: String = "",

    @field:NotBlank(message = "National ID front photo is required")
    val nationalIdFrontId: String = "",

    @field:NotBlank(message = "National ID back photo is required")
    val nationalIdBackId: String = "",

    @field:NotBlank(message = "Selfie holding your National ID is required")
    val selfieId: String = ""
)