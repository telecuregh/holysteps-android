package com.holysteps.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Live network-reachability signal, used to drive [AppState.isOffline] so the
 * Firebase social screens (and AI chat) can show an honest "offline — will
 * sync" state instead of a spinner that never resolves.
 *
 * "Online" means the device currently has a network Android itself has
 * validated as internet-capable (NET_CAPABILITY_VALIDATED) — not a guarantee
 * any specific backend (Firestore, the AI provider) is reachable, but the
 * best signal available without spending a network round-trip of our own on
 * every check.
 */
object ConnectivityObserver {

    fun isOnlineNow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        // Not "validated" alone: behind a VPN, Private DNS or some Wi-Fi the check never passes although the internet
        // works, and the app then showed "Offline" and blocked duels and chat. A real outage still fails the request.
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Emits the current state immediately, then again on every change, until collection stops. */
    fun observe(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            // No ConnectivityManager available (shouldn't happen on a real device) —
            // assume online rather than permanently stranding the UI in offline mode.
            trySend(true)
            awaitClose {}
            return@callbackFlow
        }

        // Track every network that can reach the internet, not just "the active one": while Wi-Fi hands over to mobile
        // data (or a VPN starts) Android briefly reports no active network, and the old check could stick on Offline.
        val up = java.util.concurrent.ConcurrentHashMap.newKeySet<Network>()
        fun publish() = trySend(up.isNotEmpty() || isOnlineNow(context))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { up.add(network); publish() }
            override fun onLost(network: Network) { up.remove(network); publish() }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) up.add(network) else up.remove(network)
                publish()
            }
            override fun onUnavailable() { publish() }
        }

        trySend(isOnlineNow(context))

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)

        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
