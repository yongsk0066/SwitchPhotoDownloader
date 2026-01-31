package com.example.switchphotodownloader.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Wi-Fi 상태를 관리하고 감지하는 클래스
 */
class WifiStateManager(private val context: Context) {

    private val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /**
     * 현재 Wi-Fi 상태를 반환
     */
    fun getCurrentState(): WifiState {
        // Wi-Fi가 꺼져있는지 확인
        if (!wifiManager.isWifiEnabled) {
            Log.d(TAG, "WiFi is disabled")
            return WifiState.Disabled
        }

        // 현재 연결된 네트워크 확인
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        // Wi-Fi에 연결되어 있는지 확인
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
            Log.d(TAG, "Not connected to WiFi")
            return WifiState.NotConnected
        }

        val currentSsid = getCurrentSsid()
        Log.d(TAG, "Current SSID: $currentSsid")

        // Switch Wi-Fi인지 확인
        return if (isSwitchNetwork()) {
            Log.d(TAG, "Detected Switch network")
            WifiState.SwitchConnected
        } else {
            Log.d(TAG, "Connected to other network")
            WifiState.OtherNetwork
        }
    }

    /**
     * Wi-Fi 상태 변화를 Flow로 관찰
     */
    fun observeWifiState(): Flow<WifiState> = callbackFlow {
        // 초기 상태 전송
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

    /**
     * 현재 연결된 WiFi의 SSID 가져오기
     */
    @Suppress("DEPRECATION")
    fun getCurrentSsid(): String? {
        // 위치 권한이 필요함
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val wifiInfo = wifiManager.connectionInfo
        val ssid = wifiInfo?.ssid

        // SSID는 따옴표로 감싸져 있을 수 있음
        return ssid?.removeSurrounding("\"")
    }

    /**
     * Switch 네트워크인지 확인 (SSID가 "switch_"로 시작하는지)
     */
    private fun isSwitchNetwork(): Boolean {
        val ssid = getCurrentSsid() ?: return false

        // Switch WiFi SSID는 "switch_" 로 시작함 (대소문자 무시)
        return ssid.lowercase().startsWith("switch_")
    }

    /**
     * 현재 WiFi 네트워크에 프로세스 바인딩 (수동 연결 시 사용)
     */
    fun bindToCurrentWifiNetwork(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            Log.d(TAG, "Binding process to WiFi network: $activeNetwork")
            return connectivityManager.bindProcessToNetwork(activeNetwork)
        }
        return false
    }

    /**
     * Switch 네트워크에 연결 시도
     */
    fun connectToSwitch(ssid: String, password: String, onResult: (Boolean) -> Unit) {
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
                    // 이 네트워크를 통해 요청하도록 바인딩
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
        private const val TAG = "WifiStateManager"
    }
}
