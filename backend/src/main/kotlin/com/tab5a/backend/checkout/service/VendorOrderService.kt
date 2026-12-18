package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.VendorOrderItemResponse
import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant

/** ORD-02 (TAB-313): what the signed-in vendor sees in their live order queue. */
@Service
class VendorOrderService(
    private val orderRepository: OrderRepository,
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val userRepository: UserRepository,
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** New orders first (soonest accept deadline first), then the rest by when they're due. */
    @Transactional(readOnly = true)
    fun getActiveOrders(vendorUserId: Long): List<VendorOrderResponse> {
        val orders = orderRepository.findVendorQueue(vendorUserId, clock.instant(), IN_PROGRESS)
            .sortedWith(
                compareBy<Order>(
                    { if (it.status == OrderStatus.PLACED) 0 else 1 },
                    { (if (it.status == OrderStatus.PLACED) it.acceptDeadline else it.promisedAt) ?: Instant.MAX },
                    { it.id }
                )
            )
        return toResponses(vendorUserId, orders)
    }

    /** One of this vendor's orders, in any status; 404 for anyone else's. */
    @Transactional(readOnly = true)
    fun getOrder(vendorUserId: Long, orderId: Long): VendorOrderResponse {
        val order = orderRepository.findByIdAndVendorId(orderId, vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        return toResponse(vendorUserId, order)
    }

    /** The card for one order the caller already loaded (used after accept / reject). */
    fun toResponse(vendorUserId: Long, order: Order): VendorOrderResponse = toResponses(vendorUserId, listOf(order)).single()

    private fun toResponses(vendorUserId: Long, orders: List<Order>): List<VendorOrderResponse> {
        if (orders.isEmpty()) return emptyList()
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId)
        val allergensByItemId = menuItemRepository.findAllById(orders.flatMap { o -> o.items.map { it.menuItemId } }.toSet())
            .associate { it.id to it.allergens.sortedBy { tag -> tag.name } }
        val customerNames = userRepository.findAllById(orders.map { it.userId }.toSet())
            .associate { it.id to it.name }

        return orders.map { order ->
            val distanceKm = kitchen?.let { deliveryQuoteCalculator.quote(it, order.deliveryLat, order.deliveryLng).distanceKm }
            VendorOrderResponse(
                id = order.id,
                status = order.status,
                sentToKitchenAt = order.sentToKitchenAt,
                acceptDeadline = order.acceptDeadline,
                promisedAt = order.promisedAt,
                items = order.items.map { item ->
                    VendorOrderItemResponse(
                        name = item.menuItemName,
                        quantity = item.quantity,
                        optionsText = item.optionsText,
                        allergens = allergensByItemId[item.menuItemId].orEmpty()
                    )
                },
                notes = order.notes,
                fulfillmentType = order.fulfillmentType,
                address = order.address,
                buildingFloor = order.buildingFloor,
                distanceKm = distanceKm,
                customerName = customerNames[order.userId]?.takeIf { it.isNotBlank() } ?: "Customer",
                customerPhone = order.phone,
                paymentMethodId = order.paymentMethodId,
                paymentStatus = order.paymentStatus,
                subtotal = order.subtotal,
                deliveryFee = order.deliveryFee,
                total = order.total,
                collectAmount = order.total.takeIf {
                    order.paymentStatus != PaymentStatus.PAID && order.paymentStatus != PaymentStatus.REFUNDED
                },
                defaultPrepTimeMinutes = kitchen?.prepTimeMinutes
            )
        }
    }

    companion object {
        val IN_PROGRESS = setOf(OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY)
    }
}
