package com.tab5a.backend.notification.service

import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.AndroidConfig
import com.google.firebase.messaging.AndroidNotification
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.MessagingErrorCode
import com.google.firebase.messaging.MulticastMessage
import com.google.firebase.messaging.Notification
import org.springframework.stereotype.Component

/** What a push says and which Android channel it rings on. */
data class PushMessage(
    val title: String,
    val body: String,
    /** `vendor_orders` (loud) or `order_updates`. */
    val channelId: String,
    /** Tells the app what changed; the app re-fetches from the API and never trusts this as data. */
    val data: Map<String, String>
)

/** Sends one push to some devices and says which tokens FCM no longer accepts. Mocked in tests. */
interface PushSender {
    fun send(tokens: List<String>, message: PushMessage): List<String>
}

/** Firebase Cloud Messaging, through the `firebase-admin` app the backend already starts for sign-in. */
@Component
class FcmPushSender(
    private val firebaseApp: FirebaseApp
) : PushSender {

    override fun send(tokens: List<String>, message: PushMessage): List<String> {
        if (tokens.isEmpty()) return emptyList()
        val invalid = mutableListOf<String>()
        tokens.chunked(MAX_TOKENS_PER_CALL).forEach { batch ->
            val multicast = MulticastMessage.builder()
                .addAllTokens(batch)
                .putAllData(message.data)
                .setNotification(Notification.builder().setTitle(message.title).setBody(message.body).build())
                .setAndroidConfig(
                    AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(AndroidNotification.builder().setChannelId(message.channelId).build())
                        .build()
                )
                .build()
            val response = FirebaseMessaging.getInstance(firebaseApp).sendEachForMulticast(multicast)
            response.responses.forEachIndexed { index, result ->
                val code = result.exception?.messagingErrorCode
                if (!result.isSuccessful && code in DEAD_TOKEN_CODES) invalid += batch[index]
            }
        }
        return invalid
    }

    companion object {
        private const val MAX_TOKENS_PER_CALL = 500
        private val DEAD_TOKEN_CODES = setOf(
            MessagingErrorCode.UNREGISTERED,
            MessagingErrorCode.INVALID_ARGUMENT,
            MessagingErrorCode.SENDER_ID_MISMATCH
        )
    }
}
