package com.example.switchphotodownloader.di

import com.example.switchphotodownloader.data.PhotoDataSourceImpl
import com.example.switchphotodownloader.data.WifiManagerImpl
import com.example.switchphotodownloader.domain.PhotoDataSource
import com.example.switchphotodownloader.domain.WifiManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindPhotoDataSource(
        photoDataSourceImpl: PhotoDataSourceImpl
    ): PhotoDataSource

    @Binds
    @Singleton
    abstract fun bindWifiManager(
        wifiManagerImpl: WifiManagerImpl
    ): WifiManager
}
