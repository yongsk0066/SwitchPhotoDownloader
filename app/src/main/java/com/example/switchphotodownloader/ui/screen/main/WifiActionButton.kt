package com.example.switchphotodownloader.ui.screen.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.switchphotodownloader.R
import com.example.switchphotodownloader.wifi.WifiState

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WifiActionButton(
    wifiState: WifiState,
    isDownloading: Boolean,
    isScanning: Boolean,
    imageCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val buttonSize = ButtonDefaults.LargeContainerHeight

    val buttonState = when {
        isDownloading -> ButtonState.Downloading
        isScanning -> ButtonState.Scanning
        wifiState is WifiState.SwitchConnected && imageCount > 0 ->
            ButtonState.ImagesFound(imageCount)
        else -> ButtonState.WifiState(wifiState)
    }

    Button(
        onClick = onClick,
        modifier = modifier.height(buttonSize),
        shapes = ButtonDefaults.shapes(),
        contentPadding = ButtonDefaults.contentPaddingFor(buttonSize),
        enabled = !isDownloading
    ) {
        val sizeAnimationSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()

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
                    WifiStateButtonContent(wifiState = state.state, buttonSize = buttonSize)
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
private fun WifiStateButtonContent(wifiState: WifiState, buttonSize: Dp) {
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
