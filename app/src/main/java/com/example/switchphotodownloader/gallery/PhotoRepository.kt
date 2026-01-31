package com.example.switchphotodownloader.gallery

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 사진 저장 및 로딩을 담당하는 Repository
 */
class PhotoRepository(private val context: Context) {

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
        fetchSwitchImageUrlsDebug(baseUrl).first
    }

    /**
     * Switch에서 이미지 목록 가져오기 (디버그 정보 포함)
     * Nintendo Switch는 /data.json에서 이미지 목록을 제공
     */
    suspend fun fetchSwitchImageUrlsDebug(baseUrl: String = "http://192.168.0.1"): Pair<List<String>, String> = withContext(Dispatchers.IO) {
        Log.d(TAG, "Fetching Switch images from: $baseUrl")

        try {
            // Nintendo Switch는 data.json으로 이미지 목록 제공
            val url = URL("$baseUrl/data.json")
            Log.d(TAG, "Connecting to: ${url}")

            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            Log.d(TAG, "Response code: $responseCode")

            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.e(TAG, "HTTP error: $responseCode")
                connection.disconnect()
                return@withContext Pair(emptyList(), "HTTP $responseCode")
            }

            val json = connection.inputStream.bufferedReader().readText()
            connection.disconnect()

            Log.d(TAG, "JSON length: ${json.length}")
            Log.d(TAG, "JSON content (first 500 chars): ${json.take(500)}")

            // JSON에서 FileNames 배열의 파일명 추출
            // 형식: {"FileNames":["xxx.jpg","yyy.jpg",...]}
            val fileNamesPattern = """"FileNames"\s*:\s*\[([^\]]+)\]""".toRegex()
            val fileNamesMatch = fileNamesPattern.find(json)

            val images = if (fileNamesMatch != null) {
                val fileNamesArray = fileNamesMatch.groupValues[1]
                // 배열 내 각 파일명 추출
                val filePattern = """"([^"]+\.(?:jpg|mp4))"""".toRegex(RegexOption.IGNORE_CASE)
                filePattern.findAll(fileNamesArray).map { matchResult ->
                    val fileName = matchResult.groupValues[1]
                    val fullUrl = "$baseUrl/img/$fileName"
                    Log.d(TAG, "Found image: $fullUrl")
                    fullUrl
                }.toList()
            } else {
                emptyList()
            }

            Log.d(TAG, "Total images found: ${images.size}")

            val debugInfo = "JSON ${json.length}자, 이미지 ${images.size}개. 내용: ${json.take(200)}"
            Pair(images, debugInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching Switch images", e)
            Pair(emptyList(), "에러: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "PhotoRepository"
        const val FOLDER_NAME = "SwitchPhotos"
    }
}
