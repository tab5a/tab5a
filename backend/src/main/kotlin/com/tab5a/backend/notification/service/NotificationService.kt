package com.tab5a.backend.notification.service

import com.tab5a.backend.notification.repository.DeviceTokenRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/** Sends a push to every device of one user and forgets the tokens FCM says are dead (ORD-06, TAB-327). */
@Service
class NotificationService(
    private val deviceTokenRepository: DeviceTokenRepository,
    private val pushSender: PushSender
) {
    private val log = LoggerFactory.getLogger(NotificationService::class.java)

    /** Never throws: a push that doesn't go out must not break anything else. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun send(userId: Long, message: PushMessage) {
        try {
            val tokens = deviceTokenRepository.findAllByUserId(userId).map { it.token }
            if (tokens.isEmpty()) return
            val dead = pushSender.send(tokens, message)
            if (dead.isNotEmpty()) deviceTokenRepository.deleteByTokenIn(dead)
        } catch (e: Exception) {
            log.warn("Push to user {} failed: {}", userId, e.message)
        }
    }
}
