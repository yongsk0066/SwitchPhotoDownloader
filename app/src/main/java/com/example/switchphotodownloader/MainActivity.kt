package com.example.switchphotodownloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.switchphotodownloader.ui.screen.main.MainScreen
import com.example.switchphotodownloader.ui.theme.SwitchPhotoDownloaderTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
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
