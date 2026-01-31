package com.example.switchphotodownloader.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.switchphotodownloader.data.api.SwitchPhotoApi
import com.example.switchphotodownloader.domain.PhotoDataSource
import com.example.switchphotodownloader.util.NetworkConstants
import com.example.switchphotodownloader.util.StorageConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

class PhotoDataSourceImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
    private val switchPhotoApi: SwitchPhotoApi
) : PhotoDataSource {

    override suspend fun getDownloadedPhotos(): List<Uri> = withContext(ioDispatcher) {
        val photos = mutableListOf<Uri>()

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED
        )

        val selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%${StorageConstants.FOLDER_NAME}%")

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

    override suspend fun downloadAndSavePhoto(imageUrl: String, fileName: String): Uri? =
        withContext(ioDispatcher) {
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

    private fun saveImageToGallery(inputStream: InputStream, fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, StorageConstants.MIME_TYPE_JPEG)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/${StorageConstants.FOLDER_NAME}"
            )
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

    override suspend fun fetchSwitchImageUrls(): List<String> =
        withContext(ioDispatcher) {
            fetchSwitchImageUrlsDebug().first
        }

    override suspend fun fetchSwitchImageUrlsDebug(): Pair<List<String>, String> =
        withContext(ioDispatcher) {
            Log.d(TAG, "Fetching Switch images from: ${NetworkConstants.SWITCH_BASE_URL}")

            try {
                val response = switchPhotoApi.getSwitchPhotos()
                val fileNames = response.fileNames

                Log.d(TAG, "Total files found: ${fileNames.size}")

                val imageUrls = fileNames
                    .filter { it.endsWith(".jpg", ignoreCase = true) || it.endsWith(".mp4", ignoreCase = true) }
                    .map { fileName ->
                        val fullUrl = "${NetworkConstants.SWITCH_BASE_URL}${NetworkConstants.SWITCH_IMAGE_PATH}$fileName"
                        Log.d(TAG, "Found image: $fullUrl")
                        fullUrl
                    }

                Log.d(TAG, "Total images found: ${imageUrls.size}")

                val debugInfo = "파일 ${fileNames.size}개, 이미지 ${imageUrls.size}개"
                Pair(imageUrls, debugInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching Switch images", e)
                Pair(emptyList(), "에러: ${e.message}")
            }
        }

    companion object {
        private const val TAG = "PhotoDataSourceImpl"
    }
}
