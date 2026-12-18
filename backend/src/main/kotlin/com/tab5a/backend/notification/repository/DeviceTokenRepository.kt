package com.tab5a.backend.notification.repository

import com.tab5a.backend.notification.model.DeviceToken
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface DeviceTokenRepository : JpaRepository<DeviceToken, Long> {
    fun findByToken(token: String): DeviceToken?

    fun findAllByUserId(userId: Long): List<DeviceToken>

    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.token = :token AND d.userId = :userId")
    fun deleteByTokenAndUserId(@Param("token") token: String, @Param("userId") userId: Long): Int

    @Modifying
    @Query("DELETE FROM DeviceToken d WHERE d.token IN :tokens")
    fun deleteByTokenIn(@Param("tokens") tokens: Collection<String>): Int
}
