package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.UpdateKitchenHoursRequest
import com.tab5a.backend.discovery.dto.UpdateVendorKitchenSettingsRequest
import com.tab5a.backend.discovery.dto.VendorKitchenSettingsResponse
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.menu.service.DailyBatchService
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant

// kit-06: vendor kitchen profile, location, delivery pricing, and opening hours service
@Service
class VendorKitchenSettingsService(
    private val kitchenRepository: KitchenRepository,
    private val dailyBatchService: DailyBatchService,
    private val imageValidationService: ImageValidationService,
    private val imageProcessingService: ImageProcessingService,
    private val imageStorageService: ImageStorageService
) {
    companion object {
        private val EGYPT_PHONE_REGEX = Regex("^01[0125][0-9]{8}$")
        private val MIN_DELIVERY_KM = BigDecimal("1")
        private val MAX_DELIVERY_KM = BigDecimal("50")
        private val MIN_LAT = BigDecimal("-90")
        private val MAX_LAT = BigDecimal("90")
        private val MIN_LNG = BigDecimal("-180")
        private val MAX_LNG = BigDecimal("180")
    }

    @Transactional(readOnly = true)
    fun getSettings(vendorUserId: Long): VendorKitchenSettingsResponse {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found")
        return toResponse(kitchen)
    }

    @Transactional
    fun updateSettings(
        vendorUserId: Long,
        request: UpdateVendorKitchenSettingsRequest
    ): VendorKitchenSettingsResponse {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found")

        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 120) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Kitchen name must be 1 to 120 characters")
        }

        val trimmedArea = request.neighborhoodArea.trim()
        if (trimmedArea.isEmpty() || trimmedArea.length > 100) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Neighborhood area must be 1 to 100 characters")
        }

        val trimmedBio = request.bio?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedBio != null && trimmedBio.length > 180) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Bio must be at most 180 characters")
        }

        val trimmedPhone = request.phoneNumber.trim()
        if (!EGYPT_PHONE_REGEX.matches(trimmedPhone)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Phone must be a valid Egyptian mobile number")
        }

        val trimmedImageUrl = request.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedImageUrl != null && trimmedImageUrl.length > 500) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Image URL must be at most 500 characters")
        }

        validateLocation(request.latitude, request.longitude)
        validateDelivery(request)

        if ((request.opensAt == null) != (request.closesAt == null)) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Set both opening and closing times, or leave both empty"
            )
        }
        if (request.acceptedPaymentMethods.isEmpty()) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Select at least one accepted payment method"
            )
        }

        val currentStoredKey = kitchen.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        val currentResolvedUrl = currentStoredKey?.let { imageStorageService.resolveUrl(it) }
        val nextImageUrl = when {
            trimmedImageUrl != null &&
                currentStoredKey != null &&
                isManagedKitchenKey(currentStoredKey) &&
                trimmedImageUrl == currentResolvedUrl -> currentStoredKey
            else -> trimmedImageUrl
        }
        val replacedManagedKey = currentStoredKey
            ?.takeIf { isManagedKitchenKey(it) && it != nextImageUrl }

        kitchen.name = trimmedName
        kitchen.bio = trimmedBio
        kitchen.phoneNumber = trimmedPhone
        kitchen.neighborhoodArea = trimmedArea
        kitchen.imageUrl = nextImageUrl
        kitchen.latitude = request.latitude
        kitchen.longitude = request.longitude
        kitchen.baseDeliveryFee = request.baseDeliveryFee
        kitchen.deliveryFeePerKm = request.deliveryFeePerKm
        kitchen.maxDeliveryKm = request.maxDeliveryKm
        kitchen.prepTimeMinutes = request.prepTimeMinutes
        kitchen.opensAt = request.opensAt
        kitchen.closesAt = request.closesAt
        kitchen.acceptedPaymentMethods = request.acceptedPaymentMethods.toMutableSet()
        kitchen.updatedAt = Instant.now()

        if (replacedManagedKey != null) {
            scheduleDeleteAfterCommit(replacedManagedKey)
        }
        val saved = kitchenRepository.save(kitchen)
        if (replacedManagedKey != null && !TransactionSynchronizationManager.isSynchronizationActive()) {
            imageStorageService.deleteImagesSafely(replacedManagedKey)
        }
        dailyBatchService.noteKitchenBecameAvailable(vendorUserId, kitchen.updatedAt)
        return toResponse(saved)
    }

    @Transactional
    fun uploadPhoto(vendorUserId: Long, file: MultipartFile): VendorKitchenSettingsResponse {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found")

        val validated = imageValidationService.validate(file)
        // Preserve aspect ratio (up to 1080px) so the Home KitchenCard banner stays crisp while circular views center-crop.
        val processed = imageProcessingService.processImage(validated.bytes)
        val previousKey = kitchen.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        val previousManagedKey = previousKey?.takeIf { isManagedKitchenKey(it) }
        val newKey = imageStorageService.uploadKitchenImage(vendorUserId, processed)

        val saved = if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        if (previousManagedKey != null && previousManagedKey != newKey) {
                            imageStorageService.deleteImagesSafely(previousManagedKey)
                        }
                    }

                    override fun afterCompletion(status: Int) {
                        if (status != TransactionSynchronization.STATUS_COMMITTED) {
                            imageStorageService.deleteImagesSafely(newKey)
                        }
                    }
                }
            )
            kitchen.imageUrl = newKey
            kitchen.updatedAt = Instant.now()
            kitchenRepository.save(kitchen)
        } else {
            val persisted = try {
                kitchen.imageUrl = newKey
                kitchen.updatedAt = Instant.now()
                kitchenRepository.save(kitchen)
            } catch (ex: RuntimeException) {
                imageStorageService.deleteImagesSafely(newKey)
                throw ex
            }
            if (previousManagedKey != null && previousManagedKey != newKey) {
                imageStorageService.deleteImagesSafely(previousManagedKey)
            }
            persisted
        }

        return toResponse(saved)
    }

    @Transactional
    fun removePhoto(vendorUserId: Long): VendorKitchenSettingsResponse {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found")

        val previousKey = kitchen.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        val previousManagedKey = previousKey?.takeIf { isManagedKitchenKey(it) }
        if (previousKey == null) {
            return toResponse(kitchen)
        }

        kitchen.imageUrl = null
        kitchen.updatedAt = Instant.now()
        val saved = if (TransactionSynchronizationManager.isSynchronizationActive()) {
            if (previousManagedKey != null) {
                scheduleDeleteAfterCommit(previousManagedKey)
            }
            kitchenRepository.save(kitchen)
        } else {
            val persisted = kitchenRepository.save(kitchen)
            if (previousManagedKey != null) {
                imageStorageService.deleteImagesSafely(previousManagedKey)
            }
            persisted
        }

        return toResponse(saved)
    }

    private fun isManagedKitchenKey(key: String): Boolean =
        key.startsWith("${ImageStorageService.PREFIX_KITCHEN_IMAGES}/")

    private fun scheduleDeleteAfterCommit(key: String) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() {
                    imageStorageService.deleteImagesSafely(key)
                }
            }
        )
    }

    @Transactional
    fun updateHours(
        vendorUserId: Long,
        request: UpdateKitchenHoursRequest
    ): VendorKitchenSettingsResponse {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found")
        if ((request.opensAt == null) != (request.closesAt == null)) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Set both opening and closing times, or leave both empty"
            )
        }
        kitchen.opensAt = request.opensAt
        kitchen.closesAt = request.closesAt
        kitchen.updatedAt = Instant.now()
        val saved = kitchenRepository.save(kitchen)
        dailyBatchService.noteKitchenBecameAvailable(vendorUserId, kitchen.updatedAt)
        return toResponse(saved)
    }

    private fun validateLocation(latitude: BigDecimal?, longitude: BigDecimal?) {
        if ((latitude == null) != (longitude == null)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Latitude and longitude must both be provided")
        }
        if (latitude != null && (latitude < MIN_LAT || latitude > MAX_LAT)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Latitude must be between -90 and 90")
        }
        if (longitude != null && (longitude < MIN_LNG || longitude > MAX_LNG)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Longitude must be between -180 and 180")
        }
    }

    private fun validateDelivery(request: UpdateVendorKitchenSettingsRequest) {
        if (request.baseDeliveryFee < BigDecimal.ZERO || request.deliveryFeePerKm < BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Delivery fees must be 0 or greater")
        }
        if (request.maxDeliveryKm < MIN_DELIVERY_KM || request.maxDeliveryKm > MAX_DELIVERY_KM) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Max delivery distance must be between 1 and 50 km")
        }
        if (request.prepTimeMinutes !in 5..180) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Prep time must be between 5 and 180 minutes")
        }
    }

    private fun toResponse(kitchen: Kitchen) = VendorKitchenSettingsResponse(
        id = kitchen.id,
        name = kitchen.name,
        bio = kitchen.bio,
        phoneNumber = kitchen.phoneNumber,
        neighborhoodArea = kitchen.neighborhoodArea,
        imageUrl = imageStorageService.resolveUrl(kitchen.imageUrl),
        latitude = kitchen.latitude,
        longitude = kitchen.longitude,
        baseDeliveryFee = kitchen.baseDeliveryFee,
        deliveryFeePerKm = kitchen.deliveryFeePerKm,
        maxDeliveryKm = kitchen.maxDeliveryKm,
        prepTimeMinutes = kitchen.prepTimeMinutes,
        opensAt = kitchen.opensAt,
        closesAt = kitchen.closesAt,
        acceptedPaymentMethods = kitchen.acceptedPaymentMethods.toSet()
    )
}
