package com.tab5a.backend.menu.repository

import com.tab5a.backend.menu.model.MenuItemDailyBatch
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface MenuItemDailyBatchRepository : JpaRepository<MenuItemDailyBatch, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        SELECT batch FROM MenuItemDailyBatch batch
        WHERE batch.menuItemId = :menuItemId AND batch.businessDate = :businessDate
        """
    )
    fun findForUpdate(
        @Param("menuItemId") menuItemId: Long,
        @Param("businessDate") businessDate: LocalDate
    ): MenuItemDailyBatch?
}
