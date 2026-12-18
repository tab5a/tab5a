package com.tab5a.mobile.core.push

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** ORD-06 (TAB-328 / TAB-329): new FCM tokens and pushes that arrive while the app is running. */
class Tab5aMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        if (FirebaseAuth.getInstance().currentUser != null) PushTokens.send(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data[OrderNotifications.EXTRA_TYPE]
        val orderId = message.data[OrderNotifications.EXTRA_ORDER_ID]
        // open screens re-fetch; the push itself is never shown as data
        OrderPushEvents.parse(type, orderId)?.let(OrderPushEvents::emit)
        val notification = message.notification
        OrderNotifications.show(
            context = this,
            channelId = notification?.channelId,
            title = notification?.title,
            body = notification?.body,
            type = type,
            orderId = orderId
        )
    }
}
