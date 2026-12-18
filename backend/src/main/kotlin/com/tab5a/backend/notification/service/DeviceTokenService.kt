package com.tab5a.backend.notification.service

import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.notification.model.DeviceToken
import com.tab5a.backend.notification.repository.DeviceTokenRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** Saves and removes the signed-in user's device tokens (ORD-06, TAB-326). */
@Service
class DeviceTokenService(
    private val deviceTokenRepository: DeviceTokenRepository,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** Saves [token] for [userId], or moves it there if another account used this phone before. */
    @Transactional
    fun register(userId: Long, token: String?) {
        val clean = clean(token)
        val existing = deviceTokenRepository.findByToken(clean)
        if (existing == null) {
            deviceTokenRepository.save(DeviceToken(userId = userId, token = clean, updatedAt = clock.instant()))
        } else {
            existing.userId = userId
            existing.updatedAt = clock.instant()
            deviceTokenRepository.save(existing)
        }
    }

    /** Removes [token] if it's this user's; someone else's token is left alone. */
    @Transactional
    fun unregister(userId: Long, token: String?) {
        deviceTokenRepository.deleteByTokenAndUserId(clean(token), userId)
    }

    private fun clean(token: String?): String {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty() || clean.length > MAX_TOKEN_LENGTH) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "INVALID_DEVICE_TOKEN", "Device token is missing or too long")
        }
        return clean
    }

    companion object {
        const val MAX_TOKEN_LENGTH = 512
    }
}
