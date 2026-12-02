package com.example.tacnalaptop_servicios_web.ui.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var listener: ((Boolean) -> Unit)? = null
    private var generation = 0

    fun start(onStatusChanged: (Boolean) -> Unit) {
        stop()
        listener = onStatusChanged
        val currentGeneration = generation
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = publish(currentGeneration)

            override fun onLost(network: Network) = publish(currentGeneration)

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) = publish(currentGeneration)
        }
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        callback = networkCallback
        publish(currentGeneration)
    }

    fun stop() {
        generation += 1
        listener = null
        callback?.let(connectivityManager::unregisterNetworkCallback)
        callback = null
    }

    private fun publish(expectedGeneration: Int) {
        mainHandler.post {
            if (generation == expectedGeneration) {
                listener?.invoke(hasValidatedInternet())
            }
        }
    }

    private fun hasValidatedInternet(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
