package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.AuditLog
import com.tab5a.backend.identity.repository.AuditLogRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class AuditLogService(
    private val auditLogRepository: AuditLogRepository
) {

    @Transactional
    fun record(
        actorId: Long,
        action: AuditAction,
        targetUserId: Long? = null,
        targetMenuItemId: Long? = null,
        reason: String? = null,
        createdAt: Instant = Instant.now()
    ): AuditLog {
        val entry = AuditLog(
            actorId = actorId,
            action = action,
            targetUserId = targetUserId,
            targetMenuItemId = targetMenuItemId,
            reason = reason,
            createdAt = createdAt
        )
        return auditLogRepository.save(entry)
    }

    @Transactional(readOnly = true)
    fun getAuditLogs(pageable: Pageable): Page<AuditLog> {
        return auditLogRepository.findAllByOrderByCreatedAtDescIdDesc(pageable)
    }
}
