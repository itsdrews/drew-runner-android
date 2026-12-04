package com.drew.speed.di

import com.drew.speed.BuildConfig
import com.drew.speed.data.di.ApiUrl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @ApiUrl
    fun apiUrl(): String = BuildConfig.API_URL

    /** Relógio injetável: os ViewModels decidem "passado" e "próximo" a partir dele, e os testes o fixam. */
    @Provides
    fun clock(): Clock = Clock.systemDefaultZone()
}
