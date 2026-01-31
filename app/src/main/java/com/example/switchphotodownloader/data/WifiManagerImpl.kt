package com.example.switchphotodownloader.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager as AndroidWifiManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.switchphotodownloader.domain.WifiManager
import com.example.switchphotodownloader.util.NetworkConstants
import com.example.switchphotodownloader.wifi.WifiState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

class WifiManagerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : WifiManager {

    private val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as AndroidWifiManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    override fun getCurrentState(): WifiState {
        if (!wifiManager.isWifiEnabled) {
            Log.d(TAG, "WiFi is disabled")
            return WifiState.Disabled
        }

        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
            Log.d(TAG, "Not connected to WiFi")
            return WifiState.NotConnected
        }

        val currentSsid = getCurrentSsid()
        Log.d(TAG, "Current SSID: $currentSsid")

        return if (isSwitchNetwork()) {
            Log.d(TAG, "Detected Switch network")
            WifiState.SwitchConnected
        } else {
            Log.d(TAG, "Connected to other network")
            WifiState.OtherNetwork
        }
    }

    override fun observeWifiState(): Flow<WifiState> = callbackFlow {
        trySend(getCurrentState())

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(getCurrentState())
            }

            override fun onLost(network: Network) {
                trySend(getCurrentState())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                trySend(getCurrentState())
            }
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        connectivityManager.registerNetworkCallback(request, networkCallback)

        awaitClose {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }
    }

    @Suppress("DEPRECATION")
    override fun getCurrentSsid(): String? {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val wifiInfo = wifiManager.connectionInfo
        val ssid = wifiInfo?.ssid

        return ssid?.removeSurrounding("\"")
    }

    private fun isSwitchNetwork(): Boolean {
        val ssid = getCurrentSsid() ?: return false
        return ssid.lowercase().startsWith(NetworkConstants.SWITCH_SSID_PREFIX)
    }

    override fun bindToCurrentWifiNetwork(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            Log.d(TAG, "Binding process to WiFi network: $activeNetwork")
            return connectivityManager.bindProcessToNetwork(activeNetwork)
        }
        return false
    }

    override fun connectToSwitch(ssid: String, password: String, onResult: (Boolean) -> Unit) {
        Log.d(TAG, "Attempting to connect to Switch WiFi: $ssid")

        try {
            val specifier = android.net.wifi.WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .build()

            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(specifier)
                .build()

            connectivityManager.requestNetwork(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    Log.d(TAG, "Network available: $network")
                    connectivityManager.bindProcessToNetwork(network)
                    onResult(true)
                }

                override fun onUnavailable() {
                    Log.e(TAG, "Network unavailable")
                    onResult(false)
                }

                override fun onLost(network: Network) {
                    Log.e(TAG, "Network lost: $network")
                }

                override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                    Log.d(TAG, "Network blocked status changed: $blocked")
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to Switch WiFi", e)
            onResult(false)
        }
    }

    companion object {
        private const val TAG = "WifiManagerImpl"
    }
}
