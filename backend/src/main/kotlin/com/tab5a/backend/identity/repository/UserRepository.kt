package com.tab5a.backend.identity.repository

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface UserRepository : JpaRepository<User, Long> {
    fun findByFirebaseUid(firebaseUid: String): Optional<User>
    fun findByEmail(email: String): Optional<User>
    fun findByEmailIgnoreCase(email: String): Optional<User>
    fun existsByEmail(email: String): Boolean
    fun existsByHandleAndIdNot(handle: String, id: Long): Boolean
    fun countByRoleAndIsBannedFalseAndDeletedAtIsNull(role: Role): Long

    @Query("SELECT u.id FROM User u WHERE LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%'))")
    fun findIdsByNameContainingIgnoreCase(@Param("query") query: String): List<Long>

    @Query(
        """
        SELECT u FROM User u
        WHERE (:search IS NULL
            OR LOWER(u.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')))
          AND (:isBanned IS NULL OR u.isBanned = :isBanned)
        """
    )
    fun searchAdminDirectory(
        @Param("search") search: String?,
        @Param("isBanned") isBanned: Boolean?,
        pageable: Pageable
    ): Page<User>

    @Query(
        """
        SELECT u FROM User u
        WHERE u.deletedAt IS NULL
          AND u.isBanned = false
          AND u.role <> com.tab5a.backend.identity.model.Role.ADMIN
          AND (
              :pattern IS NULL
              OR LOWER(u.name) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!'
          )
        ORDER BY u.isVerified DESC, u.followersCount DESC, u.id ASC
        """
    )
    fun searchCommunityUsers(
        @Param("pattern") pattern: String?,
        pageable: Pageable
    ): Page<User>
}
