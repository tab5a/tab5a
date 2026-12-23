package com.tab5a.backend.identity.dto

import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.AuditLog
import java.time.Instant

data class AuditLogResponse(
    val id: Long,
    val actorId: Long,
    val action: AuditAction,
    val targetUserId: Long?,
    val targetMenuItemId: Long?,
    val reason: String?,
    val createdAt: Instant
) {
    companion object {
        fun from(auditLog: AuditLog): AuditLogResponse {
            return AuditLogResponse(
                id = auditLog.id ?: throw IllegalStateException("AuditLog id must not be null"),
                actorId = auditLog.actorId,
                action = auditLog.action,
                targetUserId = auditLog.targetUserId,
                targetMenuItemId = auditLog.targetMenuItemId,
                reason = auditLog.reason,
                createdAt = auditLog.createdAt
            )
        }
    }
}
