package com.tab5a.mobile.core.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.DeviceTokenRequestDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** ORD-06 (TAB-328): tells the backend which phone to push to, and stops pushes after logout. */
object PushTokens {
    private const val TAG = "PushTokens"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** After login: send this phone's current token. Fails quietly; the app works without pushes. */
    fun registerCurrent() {
        scope.launch {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                send(token)
            }.onFailure { Log.w(TAG, "Couldn't register for pushes: ${it.message}") }
        }
    }

    /** FCM gave this phone a new token while someone is signed in. */
    fun send(token: String) {
        scope.launch {
            runCatching { ApiClient.deviceTokenApi.register(DeviceTokenRequestDto(token)) }
                .onFailure { Log.w(TAG, "Couldn't save the push token: ${it.message}") }
        }
    }

    /**
     * On logout, while the user is still signed in: the backend forgets this phone, then FCM drops the token so
     * the next account on this phone gets a fresh one. Gives up after a few seconds so logout never hangs offline.
     */
    suspend fun unregister() {
        withTimeoutOrNull(UNREGISTER_TIMEOUT_MS) {
            runCatching {
                val messaging = FirebaseMessaging.getInstance()
                val token = messaging.token.await()
                runCatching { ApiClient.deviceTokenApi.unregister(DeviceTokenRequestDto(token)) }
                messaging.deleteToken().await()
            }.onFailure { Log.w(TAG, "Couldn't drop the push token: ${it.message}") }
        }
    }

    private const val UNREGISTER_TIMEOUT_MS = 4_000L
}
