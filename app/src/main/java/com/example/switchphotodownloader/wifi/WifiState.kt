package com.example.switchphotodownloader.wifi

/**
 * Wi-Fi 연결 상태를 나타내는 sealed class
 */
sealed class WifiState {
    /** Wi-Fi 꺼짐 */
    object Disabled : WifiState()

    /** Wi-Fi 켜짐, 아무것도 연결 안됨 */
    object NotConnected : WifiState()

    /** 다른 Wi-Fi 연결됨 (Switch 아님) */
    object OtherNetwork : WifiState()

    /** Switch Wi-Fi 연결 중 */
    object Connecting : WifiState()

    /** Switch Wi-Fi 연결됨 */
    object SwitchConnected : WifiState()
}
