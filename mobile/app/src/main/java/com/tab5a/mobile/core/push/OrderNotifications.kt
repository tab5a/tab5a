package com.tab5a.mobile.core.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tab5a.mobile.MainActivity
import com.tab5a.mobile.R

/** ORD-06 (TAB-328): the two order channels and the notification shown while the app is in the foreground. */
object OrderNotifications {
    /** New orders for the kitchen: loud, with its own chime. */
    const val VENDOR_CHANNEL = "vendor_orders"
    /** Updates for the customer. */
    const val CUSTOMER_CHANNEL = "order_updates"

    const val EXTRA_TYPE = "type"
    const val EXTRA_ORDER_ID = "orderId"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val chime = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.new_order_chime}")
        val vendor = NotificationChannel(VENDOR_CHANNEL, "New orders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "A customer placed an order with your kitchen"
            setSound(
                chime,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
        }
        val customer = NotificationChannel(CUSTOMER_CHANNEL, "Order updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Your order was accepted, is on its way, or changed"
        }
        manager.createNotificationChannels(listOf(vendor, customer))
    }

    /** Shows a push that arrived in the foreground (in the background Android shows it from the payload). */
    fun show(context: Context, channelId: String?, title: String?, body: String?, type: String?, orderId: String?) {
        if (title.isNullOrBlank()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val channel = if (channelId == VENDOR_CHANNEL) VENDOR_CHANNEL else CUSTOMER_CHANNEL
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_ORDER_ID, orderId)
        }
        val requestCode = orderId?.toIntOrNull() ?: 0
        val pending = PendingIntent.getActivity(
            context, requestCode, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_receipt_long)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (channel == VENDOR_CHANNEL) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(requestCode, notification) }
    }
}
