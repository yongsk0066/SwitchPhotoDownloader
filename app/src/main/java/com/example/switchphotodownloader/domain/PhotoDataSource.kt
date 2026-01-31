package com.example.switchphotodownloader.domain

import android.net.Uri

interface PhotoDataSource {
    suspend fun getDownloadedPhotos(): List<Uri>
    
    suspend fun downloadAndSavePhoto(imageUrl: String, fileName: String): Uri?
    
    suspend fun fetchSwitchImageUrls(): List<String>
    
    suspend fun fetchSwitchImageUrlsDebug(): Pair<List<String>, String>
}
