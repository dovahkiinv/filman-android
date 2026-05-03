package com.filman.player.core.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest

@Singleton
class ConnectivityMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    companion object {
        private const val OFFLINE_CONFIRMATION_DELAY_MS = 1_500L
    }

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeIsConnected(): Flow<Boolean> =
        callbackFlow {
            trySend(isCurrentlyOnline())

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    trySend(isCurrentlyOnline())
                }

                override fun onLost(network: Network) {
                    trySend(isCurrentlyOnline())
                }

                override fun onUnavailable() {
                    trySend(isCurrentlyOnline())
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    trySend(isCurrentlyOnline())
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connectivityManager.registerDefaultNetworkCallback(callback)
            } else {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                connectivityManager.registerNetworkCallback(request, callback)
            }

            awaitClose {
                runCatching {
                    connectivityManager.unregisterNetworkCallback(callback)
                }
            }
        }.mapLatest { isConnected ->
            if (isConnected) {
                true
            } else {
                // Screen wake/unlock can briefly report offline before validation settles again.
                delay(OFFLINE_CONFIRMATION_DELAY_MS)
                isCurrentlyOnline()
            }
        }.distinctUntilChanged()

    @Suppress("DEPRECATION")
    fun isCurrentlyOnline(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val activeNetwork = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            connectivityManager.activeNetworkInfo?.isConnected == true
        }
    }
}
