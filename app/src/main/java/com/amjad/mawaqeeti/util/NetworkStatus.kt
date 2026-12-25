package com.amjad.mawaqeeti.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/** [UNCONFIRMED] is a network of which Android does not (yet) know that it leads to the internet. */
internal enum class Connection { NONE, UNCONFIRMED, INTERNET }

@Singleton
class NetworkStatus @Inject constructor(@ApplicationContext context: Context) {

    private val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val connection: Flow<Connection> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(Connection.UNCONFIRMED) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(connectionOf(capabilities))
            }
            override fun onLost(network: Network) { trySend(Connection.NONE) }
        }
        val network = manager.activeNetwork
        trySend(if (network == null) Connection.NONE else connectionOf(manager.getNetworkCapabilities(network)))
        // Some TV firmware refuses the callback; then the first value stands
        val registered = runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
        awaitClose { if (registered) runCatching { manager.unregisterNetworkCallback(callback) } }
    }

    /** Whether the device has internet. A router without internet does not count. */
    val online: Flow<Boolean> = onlineFlow(connection, ::canReachTimes)

    private fun connectionOf(capabilities: NetworkCapabilities?): Connection =
        if (capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) Connection.INTERNET
        else Connection.UNCONFIRMED

    /** Any answer will do. The login page of a hotel fails here, because it cannot answer for this address. */
    private suspend fun canReachTimes(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val request = URL("https://api.aladhan.com/").openConnection() as HttpURLConnection
            try {
                request.requestMethod = "HEAD"
                request.connectTimeout = 5_000
                request.readTimeout = 5_000
                request.responseCode > 0
            } finally {
                request.disconnect()
            }
        }.getOrDefault(false)
    }
}

/**
 * Android confirms a network by asking Google, which is blocked in some countries. So [canReachTimes]
 * is asked about the others, again and again, because nothing tells when their internet is back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun onlineFlow(
    connection: Flow<Connection>,
    canReachTimes: suspend () -> Boolean,
    firstPauseMs: Long = 2_000,
    pauseMs: Long = 60_000
): Flow<Boolean> = flow {
    var isFirst = true
    emitAll(connection.distinctUntilChanged().transformLatest { now ->
        // Checking takes seconds, and the screen waits for a first value
        if (now != Connection.UNCONFIRMED || isFirst) emit(now != Connection.NONE)
        isFirst = false
        if (now == Connection.UNCONFIRMED) {
            // Android is usually faster
            delay(firstPauseMs)
            while (true) {
                emit(canReachTimes())
                delay(pauseMs)
            }
        }
    })
}.distinctUntilChanged()
