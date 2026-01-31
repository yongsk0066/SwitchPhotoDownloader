package com.example.switchphotodownloader.ui.screen.main

import com.example.switchphotodownloader.wifi.WifiState

sealed class ButtonState {
    data object Downloading : ButtonState()
    data object Scanning : ButtonState()
    data class ImagesFound(val count: Int) : ButtonState()
    data class WifiState(val state: com.example.switchphotodownloader.wifi.WifiState) : ButtonState()
}
