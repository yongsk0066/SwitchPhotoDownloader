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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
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
    val switchImageUrls by viewModel.switchImageUrls.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    // 다이얼로그 표시 상태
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

        // Switch 이미지 다이얼로그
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

        // 하단 버튼
        Button(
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
                .height(buttonSize),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(buttonSize),
            enabled = !isDownloading
        ) {
            val sizeAnimationSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

            // 버튼 상태 결정
            val buttonState = when {
                isDownloading -> ButtonState.Downloading
                isScanning -> ButtonState.Scanning
                wifiState is WifiState.SwitchConnected && switchImageUrls.isNotEmpty() ->
                    ButtonState.ImagesFound(switchImageUrls.size)
                else -> ButtonState.WifiState(wifiState)
            }

            AnimatedContent(
                targetState = buttonState,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut() using SizeTransform { _, _ -> sizeAnimationSpec }
                },
                label = "ButtonContentTransition"
            ) { state ->
                when (state) {
                    is ButtonState.Downloading -> {
                        DownloadingButtonContent(buttonSize = buttonSize)
                    }
                    is ButtonState.Scanning -> {
                        ScanningButtonContent(buttonSize = buttonSize)
                    }
                    is ButtonState.ImagesFound -> {
                        ImagesFoundButtonContent(
                            imageCount = state.count,
                            buttonSize = buttonSize
                        )
                    }
                    is ButtonState.WifiState -> {
                        ButtonContent(wifiState = state.state, buttonSize = buttonSize)
                    }
                }
            }
        }
    }
}

/**
 * 버튼 상태 sealed class
 */
private sealed class ButtonState {
    data object Downloading : ButtonState()
    data object Scanning : ButtonState()
    data class ImagesFound(val count: Int) : ButtonState()
    data class WifiState(val state: com.example.switchphotodownloader.wifi.WifiState) : ButtonState()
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
private fun ScanningButtonContent(buttonSize: Dp) {
    ContainedLoadingIndicator(
        modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImagesFoundButtonContent(imageCount: Int, buttonSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(id = R.drawable.check_circle),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
        )
        Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
        Text(
            text = "${imageCount}개 이미지가 발견되었습니다",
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
            is WifiState.NotConnected,
            is WifiState.OtherNetwork -> {
                Icon(
                    painter = painterResource(id = R.drawable.qr_code_scanner),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(buttonSize)))
                Text(
                    text = "Connect Switch Wifi",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
            is WifiState.Connecting -> {
                ContainedLoadingIndicator(
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(buttonSize))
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
                    text = "스캔하기",
                    style = ButtonDefaults.textStyleFor(buttonSize),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwitchPhotosDialog(
    imageUrls: List<String>,
    isDownloading: Boolean,
    downloadProgress: Pair<Int, Int>?,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    val context = LocalContext.current

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Switch 이미지",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${imageUrls.size}개의 이미지가 발견되었습니다",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 이미지 그리드 (2열)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(imageUrls) { url ->
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(url)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 버튼들
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 취소 버튼
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("취소")
                    }

                    // 다운로드 버튼
                    Button(
                        onClick = onDownload,
                        modifier = Modifier.weight(1f),
                        enabled = !isDownloading
                    ) {
                        if (isDownloading && downloadProgress != null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${downloadProgress.first}/${downloadProgress.second}")
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.download),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("다운로드")
                        }
                    }
                }
            }
        }
    }
}
