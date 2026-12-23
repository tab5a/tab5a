package com.tab5a.backend.donation.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.discovery.service.KitchenAvailability
import com.tab5a.backend.donation.dto.CharityPartnerResponse
import com.tab5a.backend.donation.dto.DonationBatchResponse
import com.tab5a.backend.donation.dto.DonationImpactResponse
import com.tab5a.backend.donation.dto.DonationPageResponse
import com.tab5a.backend.donation.dto.SaveDonationRequest
import com.tab5a.backend.donation.model.CharityPartner
import com.tab5a.backend.donation.model.DonationBatch
import com.tab5a.backend.donation.model.DonationRecipientType
import com.tab5a.backend.donation.model.DonationStatus
import com.tab5a.backend.donation.repository.CharityPartnerRepository
import com.tab5a.backend.donation.repository.DonationBatchRepository
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageException
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ValidatedImage
import com.tab5a.backend.menu.dto.UploadedImageUrls
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

@Service
class DonationService(
    private val donationBatchRepository: DonationBatchRepository,
    private val charityPartnerRepository: CharityPartnerRepository,
    private val menuItemRepository: MenuItemRepository,
    private val kitchenRepository: KitchenRepository,
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    private val imageProcessingService: ImageProcessingService,
    private val imageStorageService: ImageStorageService,
    private val clock: Clock = Clock.systemUTC()
) {
    @Transactional(readOnly = true)
    fun listDonations(
        vendorId: Long,
        statusGroup: String,
        page: Int,
        size: Int
    ): DonationPageResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val pageable = PageRequest.of(safePage, safeSize)
        val group = statusGroup.trim().uppercase(Locale.ROOT).ifEmpty { "ACTIVE" }

        val result = when (group) {
            "ACTIVE" -> donationBatchRepository.findUpcomingByVendorAndStatusIn(vendorId, ACTIVE_STATUSES, pageable)
            "SCHEDULED" -> donationBatchRepository.findUpcomingByVendorAndStatusIn(vendorId, setOf(DonationStatus.SCHEDULED), pageable)
            "COMPLETED" -> donationBatchRepository.findHistoryByVendorAndStatusIn(vendorId, COMPLETED_HISTORY_STATUSES, pageable)
            else -> throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "statusGroup must be ACTIVE, SCHEDULED, or COMPLETED"
            )
        }

        val partnersById = charityPartnerRepository
            .findAllById(result.content.mapNotNull { it.partnerId }.toSet())
            .associateBy { it.id }

        val activeCount = donationBatchRepository.countByVendorIdAndStatusIn(vendorId, ACTIVE_STATUSES)
        val scheduledCount = donationBatchRepository.countByVendorIdAndStatusIn(vendorId, setOf(DonationStatus.SCHEDULED))
        val completedCount = donationBatchRepository.countByVendorIdAndStatusIn(vendorId, setOf(DonationStatus.COMPLETED))

        return DonationPageResponse(
            donations = result.content.map { toResponse(it, it.partnerId?.let(partnersById::get)) },
            page = result.number,
            size = result.size,
            hasNext = result.hasNext(),
            totalElements = result.totalElements,
            activeCount = activeCount,
            scheduledCount = scheduledCount,
            completedCount = completedCount
        )
    }

    /**
     * Impact conversion formula:
     * - PORTIONS = 1 meal, BOXES = 1 meal, TRAYS (family tray) = 5 meals.
     * - familiesFed = ceil(mealsDonated / 4) across COMPLETED batches only.
     * - activeToday = SCHEDULED / AWAITING_PICKUP / COURIER_ASSIGNED overlapping today (Africa/Cairo).
     */
    @Transactional(readOnly = true)
    fun getImpact(vendorId: Long): DonationImpactResponse {
        val completed = donationBatchRepository.findAllByVendorIdAndStatus(vendorId, DonationStatus.COMPLETED)
        val mealsDonated = completed.sumOf { it.estimatedMeals().toLong() }
        val familiesFed = if (mealsDonated == 0L) 0L else (mealsDonated + MEALS_PER_FAMILY - 1) / MEALS_PER_FAMILY

        val zone = KitchenAvailability.ZONE
        val today = LocalDate.now(clock.withZone(zone))
        val dayStart = today.atStartOfDay(zone).toInstant()
        val dayEndExclusive = today.plusDays(1).atStartOfDay(zone).toInstant()
        val activeToday = donationBatchRepository.countActiveOverlappingDay(
            vendorId = vendorId,
            activeStatuses = OPEN_STATUSES,
            dayStart = dayStart,
            dayEndExclusive = dayEndExclusive
        )

        return DonationImpactResponse(
            mealsDonated = mealsDonated,
            familiesFed = familiesFed,
            activeToday = activeToday,
            completedBatches = completed.size.toLong()
        )
    }

    @Transactional(readOnly = true)
    fun listCharityPartners(vendorId: Long): List<CharityPartnerResponse> {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorId)
        val partners = charityPartnerRepository.findAllByIsActiveTrueAndIsVerifiedTrueOrderByNameAsc()
        return partners
            .map { partner -> partner to computeDistanceKm(kitchen, partner) }
            .sortedWith(compareBy<Pair<CharityPartner, BigDecimal?>>({ it.second == null }, { it.second }, { it.first.name.lowercase() }))
            .map { (partner, distance) ->
                CharityPartnerResponse(
                    id = partner.id,
                    name = partner.name,
                    branchArea = partner.branchArea,
                    city = partner.city,
                    contactPhone = partner.contactPhone,
                    isVerified = partner.isVerified,
                    distanceKm = distance
                )
            }
    }

    @Transactional
    fun createDonation(vendorId: Long, request: SaveDonationRequest): DonationBatchResponse {
        val now = clock.instant()
        validateRequest(request, now, validatePickupNotInPast = true)

        val menuItem = request.menuDishId?.let { requireOwnedMenuDish(vendorId, it) }
        val kitchen = kitchenRepository.findByOwnerUserId(vendorId)
        val partner = resolvePartner(kitchen, request.recipientType, request.partnerId)
        val cleanedTags = sanitizeTags(request.tags)

        val batch = DonationBatch(
            vendorId = vendorId,
            menuDishId = menuItem?.id,
            title = request.title.trim(),
            photoKey = menuItem?.imageKey?.takeIf { it.isNotBlank() },
            thumbnailKey = menuItem?.thumbnailKey?.takeIf { it.isNotBlank() },
            quantity = request.quantity,
            unit = request.unit,
            notes = request.notes?.trim()?.takeIf { it.isNotEmpty() },
            tags = cleanedTags.toMutableSet(),
            partnerId = partner?.id,
            recipientType = request.recipientType,
            pickupStart = request.pickupStart,
            pickupEnd = request.pickupEnd,
            handoffMode = request.handoffMode,
            safetyConfirmed = true,
            status = initialStatusFor(request.pickupStart, now),
            createdAt = now,
            updatedAt = now
        )
        val saved = donationBatchRepository.save(batch)
        return toResponse(saved, partner)
    }

    @Transactional
    fun updateDonation(vendorId: Long, donationId: Long, request: SaveDonationRequest): DonationBatchResponse {
        val now = clock.instant()
        val batch = donationBatchRepository.findByIdAndVendorIdForUpdate(donationId, vendorId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Donation batch not found")
        if (!batch.status.isEditable) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "This donation can no longer be edited")
        }

        val windowChanged = batch.pickupStart != request.pickupStart || batch.pickupEnd != request.pickupEnd
        validateRequest(request, now, validatePickupNotInPast = windowChanged)

        val menuItem = request.menuDishId?.let { requireOwnedMenuDish(vendorId, it) }
        val kitchen = kitchenRepository.findByOwnerUserId(vendorId)
        val partner = resolvePartner(kitchen, request.recipientType, request.partnerId)
        val cleanedTags = sanitizeTags(request.tags)

        var oldOwnPhotoKey: String? = null
        var oldOwnThumbKey: String? = null
        if (request.clearPhoto) {
            oldOwnPhotoKey = ownDonationKeyOrNull(batch.photoKey)
            oldOwnThumbKey = ownDonationKeyOrNull(batch.thumbnailKey)
            batch.photoKey = null
            batch.thumbnailKey = null
        } else if (menuItem != null && menuItem.id != batch.menuDishId && ownDonationKeyOrNull(batch.photoKey) == null) {
            batch.photoKey = menuItem.imageKey?.takeIf { it.isNotBlank() }
            batch.thumbnailKey = menuItem.thumbnailKey?.takeIf { it.isNotBlank() }
        }

        batch.menuDishId = menuItem?.id
        batch.title = request.title.trim()
        batch.quantity = request.quantity
        batch.unit = request.unit
        batch.notes = request.notes?.trim()?.takeIf { it.isNotEmpty() }
        batch.tags = cleanedTags.toMutableSet()
        batch.partnerId = partner?.id
        batch.recipientType = request.recipientType
        batch.pickupStart = request.pickupStart
        batch.pickupEnd = request.pickupEnd
        batch.handoffMode = request.handoffMode
        if (batch.status != DonationStatus.COURIER_ASSIGNED && windowChanged) {
            batch.status = initialStatusFor(request.pickupStart, now)
        }
        batch.updatedAt = now

        val saved = donationBatchRepository.save(batch)
        deleteOwnImagesAfterCommit(oldOwnPhotoKey, oldOwnThumbKey)
        return toResponse(saved, partner)
    }

    @Transactional
    fun uploadPhoto(vendorId: Long, donationId: Long, validatedImage: ValidatedImage): UploadedImageUrls {
        val batch = donationBatchRepository.findByIdAndVendorIdForUpdate(donationId, vendorId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Donation batch not found")
        if (!batch.status.isEditable) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Cannot change photo for a completed or cancelled donation")
        }

        val oldOwnPhotoKey = ownDonationKeyOrNull(batch.photoKey)
        val oldOwnThumbKey = ownDonationKeyOrNull(batch.thumbnailKey)

        val processed = imageProcessingService.processImage(validatedImage.bytes)
        val keys = imageStorageService.uploadDonationImage(vendorId, processed)
        deleteOnRollback(keys.imageKey, keys.thumbnailKey)

        batch.photoKey = keys.imageKey
        batch.thumbnailKey = keys.thumbnailKey
        batch.updatedAt = clock.instant()
        donationBatchRepository.save(batch)

        deleteOwnImagesAfterCommit(oldOwnPhotoKey, oldOwnThumbKey)

        val imageUrl = imageStorageService.resolveUrl(keys.imageKey)
            ?: throw ImageStorageException("Failed to resolve donation photo URL")
        val thumbnailUrl = imageStorageService.resolveUrl(keys.thumbnailKey)
            ?: throw ImageStorageException("Failed to resolve donation thumbnail URL")
        return UploadedImageUrls(imageUrl = imageUrl, thumbnailUrl = thumbnailUrl)
    }

    @Transactional
    fun markHandedOver(vendorId: Long, donationId: Long): DonationBatchResponse {
        val batch = donationBatchRepository.findByIdAndVendorIdForUpdate(donationId, vendorId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Donation batch not found")
        if (!batch.status.isEditable) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Donation is already ${batch.status.name.lowercase()}")
        }
        val now = clock.instant()
        batch.status = DonationStatus.COMPLETED
        batch.completedAt = now
        batch.updatedAt = now
        val saved = donationBatchRepository.save(batch)
        val partner = saved.partnerId?.let { charityPartnerRepository.findById(it).orElse(null) }
        return toResponse(saved, partner)
    }

    @Transactional
    fun cancelDonation(vendorId: Long, donationId: Long): DonationBatchResponse {
        val batch = donationBatchRepository.findByIdAndVendorIdForUpdate(donationId, vendorId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Donation batch not found")
        if (!batch.status.isEditable) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Donation is already ${batch.status.name.lowercase()}")
        }
        val now = clock.instant()
        batch.status = DonationStatus.CANCELLED
        batch.cancelledAt = now
        batch.updatedAt = now
        val saved = donationBatchRepository.save(batch)
        val partner = saved.partnerId?.let { charityPartnerRepository.findById(it).orElse(null) }
        return toResponse(saved, partner)
    }

    private fun validateRequest(
        request: SaveDonationRequest,
        now: Instant,
        validatePickupNotInPast: Boolean
    ) {
        if (request.title.trim().isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Dish or meal title is required")
        }
        if (request.quantity < 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be at least 1")
        }
        if (!request.safetyConfirmed) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Please confirm the meals were freshly prepared today and safely sealed"
            )
        }
        if (!request.pickupEnd.isAfter(request.pickupStart)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Pickup end time must be after start time")
        }
        if (validatePickupNotInPast) {
            val earliestAllowedStart = now.minus(PAST_START_GRACE)
            if (request.pickupStart.isBefore(earliestAllowedStart) || !request.pickupEnd.isAfter(now)) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Pickup window cannot be in the past")
            }
        }
        if (request.tags.size > MAX_TAGS) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "At most $MAX_TAGS tags are allowed")
        }
    }

    private fun requireOwnedMenuDish(vendorId: Long, menuDishId: Long) =
        menuItemRepository.findByIdAndDeletedAtIsNull(menuDishId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Selected menu dish not found") }
            .also { item ->
                if (item.vendorId != vendorId) {
                    throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own the selected menu dish")
                }
            }

    private fun resolvePartner(
        kitchen: Kitchen?,
        recipientType: DonationRecipientType,
        partnerId: Long?
    ): CharityPartner? = when (recipientType) {
        DonationRecipientType.LOCAL_NEIGHBORS -> null
        DonationRecipientType.SPECIFIC_PARTNER -> {
            val id = partnerId
                ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a charity partner")
            charityPartnerRepository.findByIdAndIsActiveTrueAndIsVerifiedTrue(id)
                ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Selected charity partner was not found")
        }
        DonationRecipientType.NEAREST_CHARITY -> {
            val partners = charityPartnerRepository.findAllByIsActiveTrueAndIsVerifiedTrueOrderByNameAsc()
            if (partners.isEmpty()) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "No verified charity partners are currently available")
            }
            partners.minWith(
                compareBy<CharityPartner>(
                    { computeDistanceKm(kitchen, it) == null },
                    { computeDistanceKm(kitchen, it) },
                    { it.name.lowercase() }
                )
            )
        }
    }

    private fun computeDistanceKm(kitchen: Kitchen?, partner: CharityPartner): BigDecimal? {
        val kLat = kitchen?.latitude ?: return null
        val kLng = kitchen.longitude ?: return null
        val pLat = partner.latitude ?: return null
        val pLng = partner.longitude ?: return null
        val straight = deliveryQuoteCalculator.haversineKm(
            kLat.toDouble(), kLng.toDouble(), pLat.toDouble(), pLng.toDouble()
        )
        return BigDecimal(straight * DeliveryQuoteCalculator.ROAD_FACTOR).setScale(1, RoundingMode.HALF_UP)
    }

    private fun sanitizeTags(raw: Set<String>): List<String> =
        raw.asSequence()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .map { it.take(MAX_TAG_LENGTH) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(MAX_TAGS)
            .toList()

    private fun initialStatusFor(pickupStart: Instant, now: Instant): DonationStatus {
        val zone = KitchenAvailability.ZONE
        val startDate = pickupStart.atZone(zone).toLocalDate()
        val today = now.atZone(zone).toLocalDate()
        return if (startDate.isAfter(today) || pickupStart.isAfter(now.plus(IMMEDIATE_WINDOW))) {
            DonationStatus.SCHEDULED
        } else {
            DonationStatus.AWAITING_PICKUP
        }
    }

    private fun ownDonationKeyOrNull(key: String?): String? =
        key?.takeIf { it.startsWith("${ImageStorageService.PREFIX_DONATIONS}/") }

    private fun deleteOwnImagesAfterCommit(vararg keys: String?) {
        val nonBlank = keys.filterNotNull().filter { it.isNotBlank() }.toTypedArray()
        if (nonBlank.isEmpty()) return
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    imageStorageService.deleteImagesSafely(*nonBlank)
                }
            })
        } else {
            imageStorageService.deleteImagesSafely(*nonBlank)
        }
    }

    private fun deleteOnRollback(vararg keys: String?) {
        val nonBlank = keys.filterNotNull().filter { it.isNotBlank() }.toTypedArray()
        if (nonBlank.isEmpty() || !TransactionSynchronizationManager.isSynchronizationActive()) return
        TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
            override fun afterCompletion(status: Int) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    imageStorageService.deleteImagesSafely(*nonBlank)
                }
            }
        })
    }

    private fun toResponse(batch: DonationBatch, partner: CharityPartner?): DonationBatchResponse {
        val (recipientName, verified) = when {
            batch.recipientType == DonationRecipientType.LOCAL_NEIGHBORS -> "Verified Local Neighbors" to true
            partner != null -> "${partner.name} – ${partner.branchArea}" to partner.isVerified
            else -> "Verified Charity Partner" to true
        }
        return DonationBatchResponse(
            id = batch.id,
            menuDishId = batch.menuDishId,
            title = batch.title,
            photoUrl = imageStorageService.resolveUrl(batch.photoKey),
            thumbnailUrl = imageStorageService.resolveUrl(batch.thumbnailKey),
            quantity = batch.quantity,
            unit = batch.unit,
            estimatedMeals = batch.estimatedMeals(),
            notes = batch.notes,
            tags = batch.tags.sorted(),
            recipientType = batch.recipientType,
            partnerId = batch.partnerId,
            recipientName = recipientName,
            recipientVerified = verified,
            pickupStart = batch.pickupStart,
            pickupEnd = batch.pickupEnd,
            handoffMode = batch.handoffMode,
            safetyConfirmed = batch.safetyConfirmed,
            status = batch.status,
            volunteerName = batch.volunteerName,
            volunteerPhone = batch.volunteerPhone,
            volunteerEtaMinutes = batch.volunteerEtaMinutes,
            completedAt = batch.completedAt,
            cancelledAt = batch.cancelledAt,
            createdAt = batch.createdAt,
            updatedAt = batch.updatedAt
        )
    }

    companion object {
        val ACTIVE_STATUSES = setOf(DonationStatus.AWAITING_PICKUP, DonationStatus.COURIER_ASSIGNED)
        val OPEN_STATUSES = setOf(DonationStatus.SCHEDULED, DonationStatus.AWAITING_PICKUP, DonationStatus.COURIER_ASSIGNED)
        val COMPLETED_HISTORY_STATUSES = setOf(DonationStatus.COMPLETED, DonationStatus.CANCELLED)
        const val MEALS_PER_FAMILY = 4L
        const val MAX_PAGE_SIZE = 50
        const val MAX_TAGS = 10
        const val MAX_TAG_LENGTH = 40
        private val IMMEDIATE_WINDOW = Duration.ofHours(2)
        private val PAST_START_GRACE = Duration.ofMinutes(15)
    }
}
