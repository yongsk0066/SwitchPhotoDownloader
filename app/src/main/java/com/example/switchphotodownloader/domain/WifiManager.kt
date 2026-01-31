package com.example.switchphotodownloader.domain

import com.example.switchphotodownloader.wifi.WifiState
import kotlinx.coroutines.flow.Flow

interface WifiManager {
    fun getCurrentState(): WifiState
    
    fun observeWifiState(): Flow<WifiState>
    
    fun getCurrentSsid(): String?
    
    fun bindToCurrentWifiNetwork(): Boolean
    
    fun connectToSwitch(ssid: String, password: String, onResult: (Boolean) -> Unit)
}
