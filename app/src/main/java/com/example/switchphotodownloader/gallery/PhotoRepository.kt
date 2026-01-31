package com.example.switchphotodownloader.gallery

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 사진 저장 및 로딩을 담당하는 Repository
 */
class PhotoRepository(private val context: Context) {

    companion object {
        const val FOLDER_NAME = "SwitchPhotos"
    }

    /**
     * 다운로드된 사진 목록 가져오기 (최신순)
     */
    suspend fun getDownloadedPhotos(): List<Uri> = withContext(Dispatchers.IO) {
        val photos = mutableListOf<Uri>()

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED
        )

        // SwitchPhotos 폴더의 이미지만 가져오기
        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%$FOLDER_NAME%")

        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val contentUri = Uri.withAppendedPath(collection, id.toString())
                photos.add(contentUri)
            }
        }

        photos
    }

    /**
     * URL에서 이미지 다운로드하여 저장
     */
    suspend fun downloadAndSavePhoto(imageUrl: String, fileName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val url = URL(imageUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.connect()

            val inputStream = connection.inputStream

            val savedUri = saveImageToGallery(inputStream, fileName)

            connection.disconnect()
            savedUri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * InputStream을 갤러리에 저장
     */
    private fun saveImageToGallery(inputStream: InputStream, fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$FOLDER_NAME")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val imageUri = context.contentResolver.insert(collection, contentValues)

        imageUri?.let { uri ->
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                inputStream.copyTo(outputStream)
            }

            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, contentValues, null, null)
        }

        return imageUri
    }

    /**
     * Switch에서 이미지 목록 가져오기 (index.html 파싱)
     */
    suspend fun fetchSwitchImageUrls(baseUrl: String = "http://192.168.0.1"): List<String> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$baseUrl/index.html")
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            val html = connection.inputStream.bufferedReader().readText()
            connection.disconnect()

            // img 태그에서 src 추출
            val imgPattern = """<img[^>]+src=["']([^"']+)["']""".toRegex()
            imgPattern.findAll(html).map { matchResult ->
                val src = matchResult.groupValues[1]
                if (src.startsWith("http")) src else "$baseUrl/$src"
            }.toList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
