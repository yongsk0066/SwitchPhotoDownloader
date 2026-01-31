package com.example.switchphotodownloader

import android.net.Uri
import app.cash.turbine.test
import com.example.switchphotodownloader.domain.PhotoDataSource
import com.example.switchphotodownloader.domain.WifiManager
import com.example.switchphotodownloader.wifi.WifiState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private lateinit var viewModel: MainViewModel
    private lateinit var wifiManager: WifiManager
    private lateinit var photoDataSource: PhotoDataSource

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        wifiManager = mockk(relaxed = true)
        photoDataSource = mockk(relaxed = true)

        every { wifiManager.observeWifiState() } returns flowOf(WifiState.NotConnected)
        coEvery { photoDataSource.getDownloadedPhotos() } returns emptyList()

        viewModel = MainViewModel(wifiManager, photoDataSource)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state should be NotConnected`() = runTest {
        advanceUntilIdle()

        viewModel.wifiState.test {
            assertEquals(WifiState.NotConnected, awaitItem())
        }
    }

    @Test
    fun `loadPhotos should fetch photos from data source`() = runTest {
        val mockPhotos = listOf(mockk<Uri>(), mockk<Uri>())
        coEvery { photoDataSource.getDownloadedPhotos() } returns mockPhotos

        viewModel.loadPhotos()
        advanceUntilIdle()

        viewModel.photos.test {
            assertEquals(mockPhotos, awaitItem())
        }

        coVerify { photoDataSource.getDownloadedPhotos() }
    }

    @Test
    fun `refreshWifiState should update wifi state`() = runTest {
        every { wifiManager.getCurrentState() } returns WifiState.SwitchConnected

        viewModel.refreshWifiState()
        advanceUntilIdle()

        viewModel.wifiState.test {
            assertEquals(WifiState.SwitchConnected, awaitItem())
        }

        verify { wifiManager.getCurrentState() }
    }

    @Test
    fun `onQrScanned with valid credentials should connect to switch`() = runTest {
        val ssid = "switch_abc123"
        val password = "test1234"
        val callbackSlot = slot<(Boolean) -> Unit>()

        every { wifiManager.connectToSwitch(any(), any(), capture(callbackSlot)) } answers {
            callbackSlot.captured.invoke(true)
        }

        viewModel.onQrScanned(ssid, password)
        advanceUntilIdle()

        viewModel.wifiState.test {
            assertEquals(WifiState.SwitchConnected, awaitItem())
        }

        verify { wifiManager.connectToSwitch(ssid, password, any()) }
    }

    @Test
    fun `onQrScanned with null ssid should show error message`() = runTest {
        viewModel.onQrScanned(null, "password")
        advanceUntilIdle()

        viewModel.message.test {
            assertEquals("유효하지 않은 QR 코드입니다", awaitItem())
        }
    }

    @Test
    fun `scanForPhotos should fetch switch images`() = runTest {
        val mockImageUrls = listOf("http://192.168.0.1/img/image1.jpg", "http://192.168.0.1/img/image2.jpg")
        coEvery { photoDataSource.fetchSwitchImageUrlsDebug() } returns Pair(mockImageUrls, "debug info")

        viewModel.scanForPhotos()
        advanceUntilIdle()

        viewModel.isScanning.test {
            assertFalse(awaitItem())
        }

        viewModel.switchImageUrls.test {
            assertEquals(mockImageUrls, awaitItem())
        }

        coVerify { photoDataSource.fetchSwitchImageUrlsDebug() }
    }

    @Test
    fun `downloadSwitchImages should download all images`() = runTest {
        val mockImageUrls = listOf("http://192.168.0.1/img/image1.jpg")
        coEvery { photoDataSource.fetchSwitchImageUrlsDebug() } returns Pair(mockImageUrls, "debug")
        coEvery { photoDataSource.downloadAndSavePhoto(any(), any()) } returns mockk()

        viewModel.scanForPhotos()
        advanceUntilIdle()

        viewModel.downloadSwitchImages()
        advanceUntilIdle()

        viewModel.isDownloading.test {
            assertFalse(awaitItem())
        }

        viewModel.switchImageUrls.test {
            assertTrue(awaitItem().isEmpty())
        }

        coVerify { photoDataSource.downloadAndSavePhoto(any(), any()) }
    }

    @Test
    fun `clearMessage should reset message state`() = runTest {
        viewModel.onQrScanned(null, "password")
        advanceUntilIdle()

        viewModel.clearMessage()
        advanceUntilIdle()

        viewModel.message.test {
            assertNull(awaitItem())
        }
    }

    @Test
    fun `connectToSwitch failure should show error message`() = runTest {
        val ssid = "switch_abc123"
        val password = "test1234"
        val callbackSlot = slot<(Boolean) -> Unit>()

        every { wifiManager.connectToSwitch(any(), any(), capture(callbackSlot)) } answers {
            callbackSlot.captured.invoke(false)
        }
        every { wifiManager.getCurrentState() } returns WifiState.NotConnected

        viewModel.connectToSwitch(ssid, password)
        advanceUntilIdle()

        viewModel.message.test {
            assertEquals("연결 실패 - 시스템 다이얼로그에서 연결을 눌러주세요", awaitItem())
        }

        viewModel.wifiState.test {
            assertEquals(WifiState.NotConnected, awaitItem())
        }
    }
}
