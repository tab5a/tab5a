package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItem
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.Optional

interface MenuItemRepository : JpaRepository<MenuItem, Long> {
    fun findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId: Long): List<MenuItem>
    fun findByIdAndDeletedAtIsNull(id: Long): Optional<MenuItem>
    fun countByVendorIdAndDeletedAtIsNull(vendorId: Long): Long
    fun findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(vendorId: Long): List<MenuItem>

    @Query(
        value = """
            SELECT m FROM MenuItem m
            WHERE m.deletedAt IS NULL
              AND (
                :search IS NULL
                OR LOWER(m.name) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(m.category) LIKE LOWER(CONCAT('%', :search, '%'))
                OR EXISTS (
                    SELECT 1 FROM Kitchen k
                    WHERE k.ownerUserId = m.vendorId
                      AND LOWER(k.name) LIKE LOWER(CONCAT('%', :search, '%'))
                )
                OR EXISTS (
                    SELECT 1 FROM User u
                    WHERE u.id = m.vendorId
                      AND (LOWER(u.name) LIKE LOWER(CONCAT('%', :search, '%'))
                        OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')))
                )
              )
            """,
        countQuery = """
            SELECT COUNT(m) FROM MenuItem m
            WHERE m.deletedAt IS NULL
              AND (
                :search IS NULL
                OR LOWER(m.name) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(m.category) LIKE LOWER(CONCAT('%', :search, '%'))
                OR EXISTS (
                    SELECT 1 FROM Kitchen k
                    WHERE k.ownerUserId = m.vendorId
                      AND LOWER(k.name) LIKE LOWER(CONCAT('%', :search, '%'))
                )
                OR EXISTS (
                    SELECT 1 FROM User u
                    WHERE u.id = m.vendorId
                      AND (LOWER(u.name) LIKE LOWER(CONCAT('%', :search, '%'))
                        OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')))
                )
              )
            """
    )
    fun findActiveItemsForAdmin(
        @Param("search") search: String?,
        pageable: Pageable
    ): Page<MenuItem>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MenuItem m WHERE m.id = :id AND m.deletedAt IS NULL")
    fun findActiveByIdForUpdate(@Param("id") id: Long): Optional<MenuItem>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MenuItem m WHERE m.id IN :ids ORDER BY m.id")
    fun findAllByIdsForUpdate(@Param("ids") ids: Collection<Long>): List<MenuItem>
}
