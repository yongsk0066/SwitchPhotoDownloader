package com.example.switchphotodownloader.util

object NetworkConstants {
    const val SWITCH_BASE_URL = "http://192.168.0.1"
    const val SWITCH_DATA_JSON_PATH = "/data.json"
    const val SWITCH_IMAGE_PATH = "/img/"
    const val SWITCH_SSID_PREFIX = "switch_"
    const val CONNECTION_TIMEOUT_MS = 10000
    const val READ_TIMEOUT_MS = 10000
    const val MIN_SCAN_DURATION_MS = 3000L
}

object StorageConstants {
    const val FOLDER_NAME = "SwitchPhotos"
    const val IMAGE_FILE_PREFIX = "switch_"
    const val IMAGE_FILE_EXTENSION = ".jpg"
    const val MIME_TYPE_JPEG = "image/jpeg"
}
