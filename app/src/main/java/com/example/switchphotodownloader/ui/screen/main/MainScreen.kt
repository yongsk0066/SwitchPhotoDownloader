package com.example.switchphotodownloader.ui.screen.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.switchphotodownloader.MainViewModel
import com.example.switchphotodownloader.ui.gallery.PhotoGallery
import com.example.switchphotodownloader.wifi.WifiState
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val wifiState by viewModel.wifiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val isDownloading by viewModel.isDownloading.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val switchImageUrls by viewModel.switchImageUrls.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    var showSwitchPhotosDialog by remember { mutableStateOf(false) }

    var hasMediaPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasMediaPermission = permissions[Manifest.permission.READ_MEDIA_IMAGES] ?: false
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        if (hasMediaPermission) {
            viewModel.loadPhotos()
        }
        if (hasLocationPermission) {
            viewModel.refreshWifiState()
        }
    }

    LaunchedEffect(Unit) {
        val permissionsToRequest = mutableListOf<String>()
        if (!hasMediaPermission) {
            permissionsToRequest.add(Manifest.permission.READ_MEDIA_IMAGES)
        }
        if (!hasLocationPermission) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        PhotoGallery(
            photos = photos,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 4.dp,
                end = 4.dp,
                top = 4.dp,
                bottom = 120.dp
            )
        )

        if (message != null || downloadProgress != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            ) {
                val displayText = downloadProgress?.let { (current, total) ->
                    "다운로드 중... ($current/$total)"
                } ?: message ?: ""

                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        if (showSwitchPhotosDialog && switchImageUrls.isNotEmpty()) {
            SwitchPhotosDialog(
                imageUrls = switchImageUrls,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                onDismiss = { showSwitchPhotosDialog = false },
                onDownload = {
                    viewModel.downloadSwitchImages()
                    showSwitchPhotosDialog = false
                }
            )
        }

        WifiActionButton(
            wifiState = wifiState,
            isDownloading = isDownloading,
            isScanning = isScanning,
            imageCount = switchImageUrls.size,
            onClick = {
                when {
                    wifiState is WifiState.Disabled -> {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }
                    wifiState is WifiState.NotConnected || wifiState is WifiState.OtherNetwork -> {
                        val scanner = GmsBarcodeScanning.getClient(context)
                        scanner.startScan()
                            .addOnSuccessListener { barcode ->
                                val wifi = barcode.wifi
                                viewModel.onQrScanned(wifi?.ssid, wifi?.password)
                            }
                            .addOnCanceledListener { }
                            .addOnFailureListener { }
                    }
                    wifiState is WifiState.SwitchConnected && switchImageUrls.isNotEmpty() -> {
                        showSwitchPhotosDialog = true
                    }
                    wifiState is WifiState.SwitchConnected && !isScanning -> {
                        viewModel.scanForPhotos()
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
        )
    }
}
