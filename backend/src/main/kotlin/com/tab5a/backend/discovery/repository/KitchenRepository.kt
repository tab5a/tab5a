package com.tab5a.backend.discovery.repository

import com.tab5a.backend.discovery.model.Kitchen
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.Optional

interface KitchenRepository : JpaRepository<Kitchen, Long> {

    @Query(
        """
        SELECT k FROM Kitchen k
        WHERE k.isActive = TRUE
          AND (:category IS NULL OR LOWER(k.primaryCategory) = LOWER(:category))
          AND (
              :searchQuery IS NULL
              OR LOWER(k.name) LIKE LOWER(CONCAT('%', :searchQuery, '%'))
              OR EXISTS (
                  SELECT 1 FROM MenuItem m
                  WHERE m.vendorId = k.ownerUserId
                    AND m.deletedAt IS NULL
                    AND m.isAvailable = TRUE
                    AND LOWER(m.name) LIKE LOWER(CONCAT('%', :searchQuery, '%'))
              )
          )
        ORDER BY k.followerCount DESC, k.rating DESC, k.id ASC
        """
    )
    fun findPopularKitchens(
        @Param("category") category: String?,
        @Param("searchQuery") searchQuery: String?,
        pageable: Pageable
    ): Page<Kitchen>

    fun findByIdAndIsActiveTrue(id: Long): Optional<Kitchen>

    fun findByOwnerUserId(ownerUserId: Long): Kitchen?

    fun findAllByOwnerUserIdIn(ownerUserIds: Collection<Long>): List<Kitchen>

    fun findByNameContainingIgnoreCaseAndIsActiveTrue(
        name: String,
        pageable: Pageable
    ): List<Kitchen>
}
