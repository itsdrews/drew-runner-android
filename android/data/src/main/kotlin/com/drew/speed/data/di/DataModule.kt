package com.drew.speed.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.apollographql.apollo.ApolloClient
import com.drew.speed.data.health.HealthConnectRepository
import com.drew.speed.data.network.AuthInterceptor
import com.drew.speed.data.repository.AuthRepositoryImpl
import com.drew.speed.data.repository.WorkoutRepositoryImpl
import com.drew.speed.data.session.EncryptedSessionStorage
import com.drew.speed.data.session.KeystoreTokenCipher
import com.drew.speed.data.session.SessionStorage
import com.drew.speed.data.session.TokenCipher
import com.drew.speed.domain.repository.AuthRepository
import com.drew.speed.domain.repository.HealthRepository
import com.drew.speed.domain.repository.WorkoutRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/** URL do endpoint GraphQL. Fornecida pelo módulo `app` a partir do `BuildConfig`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiUrl

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindings {
    @Binds abstract fun authRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds abstract fun workoutRepository(impl: WorkoutRepositoryImpl): WorkoutRepository

    @Binds abstract fun healthRepository(impl: HealthConnectRepository): HealthRepository

    @Binds abstract fun sessionStorage(impl: EncryptedSessionStorage): SessionStorage

    @Binds abstract fun tokenCipher(impl: KeystoreTokenCipher): TokenCipher
}

@Module
@InstallIn(SingletonComponent::class)
object DataProviders {
    @Provides
    @Singleton
    fun apolloClient(@ApiUrl url: String, authInterceptor: AuthInterceptor): ApolloClient = ApolloClient.Builder()
        .serverUrl(url)
        .addInterceptor(authInterceptor)
        .build()

    @Provides
    @Singleton
    fun sessionDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("session") }
}
