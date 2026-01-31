package com.example.switchphotodownloader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.switchphotodownloader.gallery.PhotoGallery
import com.example.switchphotodownloader.ui.theme.SwitchPhotoDownloaderTheme
import com.example.switchphotodownloader.wifi.WifiState
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwitchPhotoDownloaderTheme {
                MainScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val wifiState by viewModel.wifiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val isDownloading by viewModel.isDownloading.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            viewModel.loadPhotos()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES)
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

        // 상태 메시지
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

        val buttonSize = ButtonDefaults.LargeContainerHeight

        // 하단 버튼
        Button(
            onClick = {
                when (wifiState) {
                    is WifiState.Disabled -> {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }
                    is WifiState.NotConnected,
                    is WifiState.OtherNetwork -> {
                        val scanner = GmsBarcodeScanning.getClient(context)
                        scanner.startScan()
                            .addOnSuccessListener { barcode ->
                                val wifi = barcode.wifi
                                viewModel.onQrScanned(wifi?.ssid, wifi?.password)
                            }
                            .addOnCanceledListener { }
                            .addOnFailureListener { }
                    }
                    is WifiState.SwitchConnected -> {
                        viewModel.downloadPhotosFromSwitch()
                    }
                    is WifiState.Connecting -> { }
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .height(buttonSize),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(buttonSize),
            enabled = wifiState !is WifiState.Connecting && !isDownloading
        ) {
            val sizeAnimationSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

            AnimatedContent(
                targetState = if (isDownloading) "downloading" else wifiState,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut() using SizeTransform { _, _ -> sizeAnimationSpec }
                },
                label = "ButtonContentTransition"
            ) { state ->
                when {
                    state == "downloading" -> {
                        DownloadingButtonContent(buttonSize = buttonSize)
                    }
                    state is WifiState -> {
                        ButtonContent(wifiState = state, buttonSize = buttonSize)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadingButtonContent(buttonSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize)),
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
        Text(
            text = "Downloading...",
            style = ButtonDefaults.textStyleFor(buttonSize),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ButtonContent(wifiState: WifiState, buttonSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (wifiState) {
            is WifiState.Disabled -> {
                Icon(
                    painter = painterResource(id = R.drawable.wifi_off),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Enable WiFi",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
            is WifiState.NotConnected -> {
                Icon(
                    painter = painterResource(id = R.drawable.qr_code_scanner),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Scan QR",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
            is WifiState.OtherNetwork -> {
                Icon(
                    painter = painterResource(id = R.drawable.wifi_find),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Connect Switch WiFi",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
            is WifiState.Connecting -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize)),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Connecting...",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
            is WifiState.SwitchConnected -> {
                Icon(
                    painter = painterResource(id = R.drawable.wifi),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Download",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
