package com.tab5a.backend.identity.repository

import com.tab5a.backend.identity.model.AuditLog
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface AuditLogRepository : JpaRepository<AuditLog, Long> {
    fun findAllByOrderByCreatedAtDescIdDesc(pageable: Pageable): Page<AuditLog>
}