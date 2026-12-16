package com.tab5a.backend.identity.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "audit_log")
class AuditLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "actor_id", nullable = false, updatable = false)
    val actorId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, updatable = false, length = 50)
    val action: AuditAction,

    @Column(name = "target_user_id", updatable = false)
    val targetUserId: Long? = null,

    @Column(name = "target_menu_item_id", updatable = false)
    val targetMenuItemId: Long? = null,

    @Column(name = "reason", updatable = false, length = 500)
    val reason: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
