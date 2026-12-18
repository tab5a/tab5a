package com.tab5a.backend.donation.dto

import com.tab5a.backend.donation.model.DonationHandoffMode
import com.tab5a.backend.donation.model.DonationRecipientType
import com.tab5a.backend.donation.model.DonationStatus
import com.tab5a.backend.donation.model.DonationUnit
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

data class SaveDonationRequest(
    val menuDishId: Long? = null,

    @field:NotBlank(message = "Dish or meal title is required")
    @field:Size(max = 140, message = "Title must be at most 140 characters")
    val title: String,

    @field:Min(value = 1, message = "Quantity must be at least 1")
    val quantity: Int,

    @field:NotNull(message = "Unit is required")
    val unit: DonationUnit,

    @field:Size(max = 500, message = "Notes must be at most 500 characters")
    val notes: String? = null,

    @field:Size(max = 10, message = "At most 10 tags are allowed")
    val tags: Set<String> = emptySet(),

    @field:NotNull(message = "Recipient type is required")
    val recipientType: DonationRecipientType,

    val partnerId: Long? = null,

    @field:NotNull(message = "Pickup start time is required")
    val pickupStart: Instant,

    @field:NotNull(message = "Pickup end time is required")
    val pickupEnd: Instant,

    @field:NotNull(message = "Handoff mode is required")
    val handoffMode: DonationHandoffMode,

    val safetyConfirmed: Boolean,

    val clearPhoto: Boolean = false
)

data class CharityPartnerResponse(
    val id: Long,
    val name: String,
    val branchArea: String,
    val city: String,
    val contactPhone: String?,
    val isVerified: Boolean,
    val distanceKm: BigDecimal?
)

data class DonationBatchResponse(
    val id: Long,
    val menuDishId: Long?,
    val title: String,
    val photoUrl: String?,
    val thumbnailUrl: String?,
    val quantity: Int,
    val unit: DonationUnit,
    val estimatedMeals: Int,
    val notes: String?,
    val tags: List<String>,
    val recipientType: DonationRecipientType,
    val partnerId: Long?,
    val recipientName: String,
    val recipientVerified: Boolean,
    val pickupStart: Instant,
    val pickupEnd: Instant,
    val handoffMode: DonationHandoffMode,
    val safetyConfirmed: Boolean,
    val status: DonationStatus,
    val volunteerName: String?,
    val volunteerPhone: String?,
    val volunteerEtaMinutes: Int?,
    val completedAt: Instant?,
    val cancelledAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class DonationPageResponse(
    val donations: List<DonationBatchResponse>,
    val page: Int,
    val size: Int,
    val hasNext: Boolean,
    val totalElements: Long,
    val activeCount: Long,
    val scheduledCount: Long,
    val completedCount: Long
)

data class DonationImpactResponse(
    val mealsDonated: Long,
    val familiesFed: Long,
    val activeToday: Long,
    val completedBatches: Long,
    val formulaNote: String = "1 portion/box = 1 meal, 1 family tray = 5 meals, 1 family = 4 meals"
)
