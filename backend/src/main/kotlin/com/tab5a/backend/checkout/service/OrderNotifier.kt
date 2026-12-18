package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order

/**
 * Who hears about an order's progress (ORD-03/04, pushes in ORD-06): the vendor about a new order, the customer
 * about accepted (with ETA), rejected / expired, ETA changes, out for delivery, delivered and a vendor cancel.
 * Called inside the order's transaction; the push itself only goes out once that transaction commits.
 */
interface OrderNotifier {
    fun newOrderForVendor(order: Order)
    fun accepted(order: Order)
    fun rejected(order: Order)
    fun expired(order: Order)
    /** ORD-04: ready, out for delivery, delivered, refused or cancelled by the vendor. */
    fun statusChanged(order: Order)
    /** ORD-04: the vendor added time; the customer gets the new promised time. */
    fun etaChanged(order: Order)
}
