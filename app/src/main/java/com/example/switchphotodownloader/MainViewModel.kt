package com.example.switchphotodownloader

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.switchphotodownloader.domain.PhotoDataSource
import com.example.switchphotodownloader.domain.WifiManager
import com.example.switchphotodownloader.util.NetworkConstants
import com.example.switchphotodownloader.util.StorageConstants
import com.example.switchphotodownloader.wifi.WifiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val wifiManager: WifiManager,
    private val photoDataSource: PhotoDataSource
) : ViewModel() {

    private val _wifiState = MutableStateFlow<WifiState>(WifiState.NotConnected)
    val wifiState: StateFlow<WifiState> = _wifiState.asStateFlow()

    // QR 스캔 결과 (SSID, Password)
    private val _switchCredentials = MutableStateFlow<Pair<String, String>?>(null)
    val switchCredentials: StateFlow<Pair<String, String>?> = _switchCredentials.asStateFlow()

    // 메시지 (에러, 상태 등)
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    // 다운로드된 사진 목록
    private val _photos = MutableStateFlow<List<Uri>>(emptyList())
    val photos: StateFlow<List<Uri>> = _photos.asStateFlow()

    // 다운로드 진행 상태
    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    // 다운로드 진행률 (현재/전체)
    private val _downloadProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val downloadProgress: StateFlow<Pair<Int, Int>?> = _downloadProgress.asStateFlow()

    // Switch에서 발견된 이미지 URL 목록
    private val _switchImageUrls = MutableStateFlow<List<String>>(emptyList())
    val switchImageUrls: StateFlow<List<String>> = _switchImageUrls.asStateFlow()

    // 이미지 스캔 중 상태
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Switch에 수동으로 연결했는지 여부 (observer가 상태를 덮어쓰지 못하게 함)
    private var isManuallyConnectedToSwitch = false

    init {
        observeWifiState()
        loadPhotos()
    }

    private fun observeWifiState() {
        viewModelScope.launch {
            wifiManager.observeWifiState().collect { state ->
                Log.d(TAG, "WiFi state observed: $state, currentState=${_wifiState.value}, isManuallyConnected=$isManuallyConnectedToSwitch")

                // Connecting 중이면 상태 변경 무시
                if (_wifiState.value is WifiState.Connecting) {
                    Log.d(TAG, "Ignoring state change - currently connecting")
                    return@collect
                }

                // 스캔 중이거나 이미지가 있으면 상태 변경 무시 (연결 유지)
                if (_isScanning.value || _switchImageUrls.value.isNotEmpty()) {
                    Log.d(TAG, "Ignoring state change - scanning or has images")
                    return@collect
                }

                // 수동으로 Switch에 연결한 경우, observer가 상태를 변경하지 못하게 함
                // 단, WiFi가 완전히 꺼지거나 연결이 끊긴 경우는 예외
                if (isManuallyConnectedToSwitch) {
                    if (state is WifiState.Disabled || state is WifiState.NotConnected) {
                        // 실제로 연결이 끊긴 경우에만 상태 업데이트
                        Log.d(TAG, "WiFi disconnected - resetting state")
                        isManuallyConnectedToSwitch = false
                        _switchImageUrls.value = emptyList()
                        _wifiState.value = state
                    }
                    // 그 외의 경우는 무시
                    return@collect
                }

                _wifiState.value = state
            }
        }
    }

    /**
     * 저장된 사진 목록 로드
     */
    fun loadPhotos() {
        viewModelScope.launch {
            _photos.value = photoDataSource.getDownloadedPhotos()
        }
    }

    /**
     * Wi-Fi 상태 새로고침
     */
    fun refreshWifiState() {
        _wifiState.value = wifiManager.getCurrentState()
    }

    /**
     * QR 스캔 성공 시 호출
     */
    fun onQrScanned(ssid: String?, password: String?) {
        Log.d(TAG, "QR Scanned - SSID: $ssid, Password: ${password?.let { "***" }}")
        if (ssid != null && password != null) {
            _switchCredentials.value = Pair(ssid, password)
            // Activity 전환이 완료될 때까지 잠시 대기 후 연결 시도
            // (foreground app 체크를 통과하기 위해)
            _wifiState.value = WifiState.Connecting // delay 전에 미리 설정
            viewModelScope.launch {
                delay(500) // 500ms 대기
                connectToSwitch(ssid, password)
            }
        } else {
            _message.value = "유효하지 않은 QR 코드입니다"
        }
    }

    /**
     * Switch Wi-Fi에 연결
     */
    fun connectToSwitch(ssid: String, password: String) {
        Log.d(TAG, "Connecting to Switch WiFi: $ssid")
        _wifiState.value = WifiState.Connecting
        _message.value = "시스템 다이얼로그에서 '연결'을 눌러주세요"

        wifiManager.connectToSwitch(ssid, password) { success ->
            Log.d(TAG, "Connection result: $success")
            if (success) {
                isManuallyConnectedToSwitch = true
                _wifiState.value = WifiState.SwitchConnected
                _message.value = "Switch에 연결되었습니다"
                scanForPhotos()
            } else {
                isManuallyConnectedToSwitch = false
                _wifiState.value = wifiManager.getCurrentState()
                _message.value = "연결 실패 - 시스템 다이얼로그에서 연결을 눌러주세요"
            }
        }
    }

    companion object {
        private const val TAG = "MainViewModel"
    }

    /**
     * Switch에서 이미지 스캔 (최소 3초 로딩)
     */
    fun scanForPhotos() {
        if (_isScanning.value) return

        viewModelScope.launch {
            _isScanning.value = true
            _switchImageUrls.value = emptyList()
            _message.value = "${NetworkConstants.SWITCH_BASE_URL}에서 이미지 검색 중..."

            if (!isManuallyConnectedToSwitch) {
                val bound = wifiManager.bindToCurrentWifiNetwork()
                Log.d(TAG, "Bound to WiFi network: $bound")
                if (!bound) {
                    Log.w(TAG, "Failed to bind to WiFi network")
                }
            }

            val startTime = System.currentTimeMillis()

            try {
                Log.d(TAG, "Starting image scan...")
                val result = photoDataSource.fetchSwitchImageUrlsDebug()
                val imageUrls = result.first
                val debugInfo = result.second
                Log.d(TAG, "Scan complete. Found ${imageUrls.size} images")

                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed < NetworkConstants.MIN_SCAN_DURATION_MS) {
                    delay(NetworkConstants.MIN_SCAN_DURATION_MS - elapsed)
                }

                _switchImageUrls.value = imageUrls

                if (imageUrls.isNotEmpty()) {
                    _message.value = "${imageUrls.size}개 이미지가 발견되었습니다"
                } else {
                    _message.value = "이미지 없음. 디버그: $debugInfo"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Scan failed", e)
                _message.value = "스캔 실패: ${e.message}"
            } finally {
                _isScanning.value = false
            }
        }
    }

    /**
     * 발견된 Switch 이미지 다운로드
     */
    fun downloadSwitchImages() {
        val imageUrls = _switchImageUrls.value
        if (imageUrls.isEmpty() || _isDownloading.value) return

        viewModelScope.launch {
            _isDownloading.value = true
            _downloadProgress.value = Pair(0, imageUrls.size)

            try {
                imageUrls.forEachIndexed { index, url ->
                    val fileName = "${StorageConstants.IMAGE_FILE_PREFIX}${System.currentTimeMillis()}_$index${StorageConstants.IMAGE_FILE_EXTENSION}"
                    photoDataSource.downloadAndSavePhoto(url, fileName)
                    _downloadProgress.value = Pair(index + 1, imageUrls.size)
                }

                _message.value = "${imageUrls.size}장의 사진을 다운로드했습니다"
                _switchImageUrls.value = emptyList()

                // 사진 목록 새로고침
                loadPhotos()

            } catch (e: Exception) {
                _message.value = "다운로드 실패: ${e.message}"
            } finally {
                _isDownloading.value = false
                _downloadProgress.value = null
            }
        }
    }

    /**
     * 메시지 초기화
     */
    fun clearMessage() {
        _message.value = null
    }
}
