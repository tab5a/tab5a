package com.tab5a.backend.menu.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderItemRepository
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.KitchenAvailability
import com.tab5a.backend.menu.model.DailyBatchSnapshot
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemDailyBatch
import com.tab5a.backend.menu.repository.MenuItemDailyBatchRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class MenuItemBatchState(
    val menuItem: MenuItem,
    val batch: DailyBatchSnapshot
)

/** Owns per-Cairo-day capacity, order reservations and the batch timestamps exposed by menu APIs. */
@Service
class DailyBatchService(
    private val menuItemRepository: MenuItemRepository,
    private val dailyBatchRepository: MenuItemDailyBatchRepository,
    private val orderItemRepository: OrderItemRepository,
    private val kitchenRepository: KitchenRepository
) {
    @Transactional
    fun getCurrentStates(items: Collection<MenuItem>, now: Instant = Instant.now()): Map<Long, DailyBatchSnapshot> {
        if (items.isEmpty()) return emptyMap()
        val ids = items.map { it.id }.distinct().sorted()
        val lockedItems = menuItemRepository.findAllByIdsForUpdate(ids).associateBy { it.id }
        return ids.mapNotNull { id ->
            val item = lockedItems[id] ?: return@mapNotNull null
            id to refreshCurrentBatch(item, now).second
        }.toMap()
    }

    /** Called after menu items have been locked in ascending ID order by the checkout transaction. */
    @Transactional
    fun reserveForCheckout(
        items: Collection<MenuItem>,
        portionsByMenuItemId: Map<Long, Int>,
        now: Instant = Instant.now()
    ): Map<Long, MenuItemBatchState> {
        val date = now.atZone(BUSINESS_ZONE).toLocalDate()
        val result = linkedMapOf<Long, MenuItemBatchState>()
        items.sortedBy { it.id }.forEach { item ->
            val requested = portionsByMenuItemId[item.id] ?: return@forEach
            if (requested < 1) return@forEach

            if (item.deletedAt != null) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "${item.name} is no longer available")
            }
            if (!item.isAvailable || item.isSoldOut) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "${item.name} is currently sold out or unavailable")
            }
            item.maxQuantityPerOrder?.let { maximum ->
                if (requested > maximum) {
                    throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Only $maximum portions per order allowed for ${item.name}")
                }
            }

            val (batch, current) = refreshCurrentBatch(item, now)
            val limit = item.dailyBatchLimit
            val nextReserved = current.portionsOrderedToday + requested
            if (limit != null && nextReserved > limit) {
                val remaining = (limit - current.portionsOrderedToday).coerceAtLeast(0)
                throw ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only $remaining portions left today for ${item.name}"
                )
            }

            batch.dailyLimit = limit
            batch.reservedPortions = nextReserved
            if (limit != null && nextReserved >= limit) {
                batch.selloutTime = now
            }
            batch.updatedAt = now
            dailyBatchRepository.save(batch)
            result[item.id] = MenuItemBatchState(item, snapshot(batch))
        }
        return result
    }

    /** Validates a vendor's mid-day limit change against portions already reserved today. */
    @Transactional
    fun updateCurrentLimit(item: MenuItem, newLimit: Int?, now: Instant = Instant.now()) {
        val date = now.atZone(BUSINESS_ZONE).toLocalDate()
        val existing = dailyBatchRepository.findForUpdate(item.id, date)
        if (existing == null && newLimit == null) return

        val batch = existing ?: newBatch(item, date, now)
        val activeOrders = activeOrders(item.id, date)
        val reserved = activeOrders.sumOf { it.quantity }
        if (newLimit != null && newLimit < reserved) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Daily limit cannot be lower than the $reserved portions already ordered or reserved today"
            )
        }

        batch.dailyLimit = newLimit
        batch.reservedPortions = reserved
        batch.selloutTime = selloutTime(activeOrders, newLimit)
        if (batch.batchStartTime == null) {
            batch.batchStartTime = candidateBatchStart(item, kitchenRepository.findByOwnerUserId(item.vendorId), date, now)
        }
        batch.updatedAt = now
        dailyBatchRepository.save(batch)
    }

    /** Records when a vendor changes a manually unavailable dish back to orderable. */
    @Transactional
    fun noteItemBecameAvailable(item: MenuItem, now: Instant = Instant.now()) {
        if (!item.isAvailable || item.isSoldOut) return
        val date = now.atZone(BUSINESS_ZONE).toLocalDate()
        val kitchen = kitchenRepository.findByOwnerUserId(item.vendorId)
        val scheduledStart = candidateBatchStart(item, kitchen, date, now) ?: return
        val previous = dailyBatchRepository.findForUpdate(item.id, date)
        val hadStarted = previous?.batchStartTime?.isBefore(now) == true || previous?.batchStartTime == now
        val (batch, _) = refreshCurrentBatch(item, now)
        if (!hadStarted) {
            batch.batchStartTime = maxOf(scheduledStart, now)
            batch.updatedAt = now
            dailyBatchRepository.save(batch)
        }
    }

    /** A kitchen reopening can make all of its otherwise available dishes orderable at this instant. */
    @Transactional
    fun noteKitchenBecameAvailable(vendorUserId: Long, now: Instant = Instant.now()) {
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId) ?: return
        if (!kitchen.isActive || KitchenAvailability.evaluate(kitchen, now).status != KitchenAvailabilityStatus.OPEN) return
        val items = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorUserId)
        if (items.isEmpty()) return
        val lockedItems = menuItemRepository.findAllByIdsForUpdate(items.map { it.id }.sorted())
        val date = now.atZone(BUSINESS_ZONE).toLocalDate()

        lockedItems.filter { it.isAvailable && !it.isSoldOut }.forEach { item ->
            val existing = dailyBatchRepository.findForUpdate(item.id, date)
            val batch = existing ?: MenuItemDailyBatch(
                menuItemId = item.id,
                businessDate = date,
                dailyLimit = item.dailyBatchLimit,
                createdAt = now,
                updatedAt = now
            )
            if (existing?.batchStartTime == null || existing.batchStartTime!!.isAfter(now)) {
                batch.batchStartTime = now
            }
            val orders = activeOrders(item.id, date)
            batch.dailyLimit = item.dailyBatchLimit
            batch.reservedPortions = orders.sumOf { it.quantity }
            batch.selloutTime = selloutTime(orders, item.dailyBatchLimit)
            batch.updatedAt = now
            dailyBatchRepository.save(batch)
        }
    }

    /** Reconciles a cancelled order from its own business date; a repeated cancel cannot release twice. */
    @Transactional
    fun reconcileCancelledOrder(order: Order, now: Instant = Instant.now()) {
        val itemIds = order.items.map { it.menuItemId }.distinct().sorted()
        if (itemIds.isEmpty()) return
        val items = menuItemRepository.findAllByIdsForUpdate(itemIds).associateBy { it.id }
        val businessDate = order.createdAt.atZone(BUSINESS_ZONE).toLocalDate()
        itemIds.forEach { itemId ->
            val item = items[itemId] ?: return@forEach
            val batch = dailyBatchRepository.findForUpdate(itemId, businessDate)
                ?: newBatch(item, businessDate, now).also(dailyBatchRepository::save)
            val activeOrders = activeOrders(itemId, businessDate)
            batch.reservedPortions = activeOrders.sumOf { it.quantity }
            batch.selloutTime = selloutTime(activeOrders, batch.dailyLimit)
            batch.updatedAt = now
            dailyBatchRepository.save(batch)
        }
    }

    private fun refreshCurrentBatch(item: MenuItem, now: Instant): Pair<MenuItemDailyBatch, DailyBatchSnapshot> {
        val date = now.atZone(BUSINESS_ZONE).toLocalDate()
        val batch = dailyBatchRepository.findForUpdate(item.id, date) ?: newBatch(item, date, now)
        val orders = activeOrders(item.id, date)
        val kitchen = kitchenRepository.findByOwnerUserId(item.vendorId)
        val candidateStart = candidateBatchStart(item, kitchen, date, now)

        batch.dailyLimit = item.dailyBatchLimit
        batch.reservedPortions = orders.sumOf { it.quantity }
        batch.selloutTime = selloutTime(orders, item.dailyBatchLimit)
        val existingStart = batch.batchStartTime
        if (existingStart == null || existingStart.isAfter(now)) {
            batch.batchStartTime = candidateStart
        }
        batch.updatedAt = now
        dailyBatchRepository.save(batch)
        return batch to snapshot(batch)
    }

    private fun newBatch(item: MenuItem, date: LocalDate, now: Instant): MenuItemDailyBatch {
        val kitchen = kitchenRepository.findByOwnerUserId(item.vendorId)
        return MenuItemDailyBatch(
            menuItemId = item.id,
            businessDate = date,
            dailyLimit = item.dailyBatchLimit,
            batchStartTime = candidateBatchStart(item, kitchen, date, now),
            createdAt = now,
            updatedAt = now
        )
    }

    private fun activeOrders(menuItemId: Long, date: LocalDate) = orderItemRepository.findActiveDailyPortions(
        menuItemId = menuItemId,
        from = date.atStartOfDay(BUSINESS_ZONE).toInstant(),
        until = date.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant(),
        activeStatuses = ACTIVE_ORDER_STATUSES
    )

    private fun selloutTime(
        orders: List<com.tab5a.backend.checkout.repository.DailyPortionOrderProjection>,
        limit: Int?
    ): Instant? {
        if (limit == null) return null
        var total = 0
        for (order in orders) {
            total += order.quantity
            if (total >= limit) return order.orderCreatedAt
        }
        return null
    }

    private fun candidateBatchStart(item: MenuItem, kitchen: Kitchen?, date: LocalDate, now: Instant): Instant? {
        if (!item.isAvailable || item.isSoldOut || kitchen?.isActive == false) return null
        if (kitchen?.availabilityStatus == KitchenAvailabilityStatus.CLOSED) return null

        val localNow = now.atZone(BUSINESS_ZONE)
        val opening = kitchen?.opensAt
        val closing = kitchen?.closesAt
        val startLocal = if (opening == null || closing == null || opening == closing) {
            date.atStartOfDay()
        } else when {
            opening < closing -> date.atTime(opening)
            localNow.toLocalTime() >= opening -> date.atTime(opening)
            localNow.toLocalTime() < closing -> date.atStartOfDay()
            else -> date.atTime(opening)
        }
        var start = startLocal.atZone(BUSINESS_ZONE).toInstant()
        if (item.createdAt.isAfter(start)) start = item.createdAt
        kitchen?.busyUntil?.takeIf { it.isAfter(start) }?.let { start = it }
        if (start.atZone(BUSINESS_ZONE).toLocalDate() != date) return null

        // If today's next opening has not arrived yet, preserve the scheduled start timestamp.
        if (kitchen != null && opening != null && closing != null &&
            !KitchenAvailability.isWithinHours(opening, closing, localNow.toLocalTime()) &&
            start.isBefore(now) && localNow.toLocalTime() > closing
        ) return null

        return start
    }

    private fun snapshot(batch: MenuItemDailyBatch) = DailyBatchSnapshot(
        dailyBatchLimit = batch.dailyLimit,
        portionsOrderedToday = batch.reservedPortions,
        remainingDailyPortions = batch.dailyLimit?.let { (it - batch.reservedPortions).coerceAtLeast(0) },
        batchStartTime = batch.batchStartTime,
        selloutTime = batch.selloutTime
    )

    companion object {
        val BUSINESS_ZONE: ZoneId = KitchenAvailability.ZONE
        private val ACTIVE_ORDER_STATUSES = listOf(
            OrderStatus.PENDING,
            OrderStatus.PLACED,
            OrderStatus.PREPARING,
            OrderStatus.READY,
            OrderStatus.OUT_FOR_DELIVERY,
            OrderStatus.CONFIRMED,
            OrderStatus.PAID,
            OrderStatus.DELIVERED
        )
    }
}
