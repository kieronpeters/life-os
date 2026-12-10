package com.lifeos.hub.core.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Connectivity as the sync engine and UI see it. */
interface NetworkMonitor {
    val online: StateFlow<Boolean>
    fun isOnline(): Boolean
}

/** Always-online fake used by tests and previews. */
class AlwaysOnlineMonitor : NetworkMonitor {
    private val state = MutableStateFlow(true)
    override val online: StateFlow<Boolean> = state.asStateFlow()
    override fun isOnline(): Boolean = true
}

/** ConnectivityManager-backed implementation with a default-network callback. */
class AndroidNetworkMonitor(context: Context) : NetworkMonitor {

    private val connectivity =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val state = MutableStateFlow(readInitial())
    override val online: StateFlow<Boolean> = state.asStateFlow()

    init {
        val manager = connectivity
        if (manager != null) {
            runCatching {
                manager.registerDefaultNetworkCallback(
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            state.value = true
                        }

                        override fun onLost(network: Network) {
                            state.value = false
                        }

                        override fun onCapabilitiesChanged(
                            network: Network,
                            networkCapabilities: NetworkCapabilities,
                        ) {
                            state.value = networkCapabilities.hasCapability(
                                NetworkCapabilities.NET_CAPABILITY_INTERNET,
                            )
                        }
                    },
                )
            }
        }
    }

    override fun isOnline(): Boolean = state.value

    private fun readInitial(): Boolean {
        val manager = connectivity ?: return true
        val active = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
