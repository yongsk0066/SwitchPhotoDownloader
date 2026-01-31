package com.example.switchphotodownloader.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET

interface SwitchPhotoApi {
    @GET("data.json")
    suspend fun getSwitchPhotos(): SwitchPhotoResponse
}

@JsonClass(generateAdapter = true)
data class SwitchPhotoResponse(
    @param:Json(name = "FileNames")
    val fileNames: List<String>
)
