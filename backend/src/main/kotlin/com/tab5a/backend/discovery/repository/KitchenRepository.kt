package com.tab5a.backend.discovery.repository

import com.tab5a.backend.discovery.model.Kitchen
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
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

    @Query(
        """
        SELECT k FROM Kitchen k
        WHERE k.isActive = TRUE
          AND (
              :pattern IS NULL
              OR LOWER(k.name) LIKE :pattern ESCAPE '!'
              OR LOWER(k.neighborhoodArea) LIKE :pattern ESCAPE '!'
          )
        ORDER BY k.followerCount DESC, k.rating DESC, k.id ASC
        """
    )
    fun searchCommunityKitchens(
        @Param("pattern") pattern: String?,
        pageable: Pageable
    ): Page<Kitchen>

    @Modifying
    @Query("UPDATE Kitchen k SET k.followerCount = k.followerCount + 1 WHERE k.ownerUserId = :ownerUserId")
    fun incrementFollowerCount(@Param("ownerUserId") ownerUserId: Long): Int

    @Modifying
    @Query(
        "UPDATE Kitchen k SET k.followerCount = CASE WHEN k.followerCount > 0 THEN k.followerCount - 1 ELSE 0 END WHERE k.ownerUserId = :ownerUserId"
    )
    fun decrementFollowerCount(@Param("ownerUserId") ownerUserId: Long): Int
}
