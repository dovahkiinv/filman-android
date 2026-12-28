package com.filman.player.core.di

import android.content.Context
import com.filman.player.core.data.api.AuthApi
import com.filman.player.core.data.api.ContentApi
import com.filman.player.core.data.api.TokenManager
import com.filman.player.core.data.preferences.SessionSlotStore
import com.filman.player.core.data.repository.AuthRepository
import com.filman.player.core.data.repository.ContentRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideAuthRepository(
        authApi: AuthApi,
        tokenManager: TokenManager,
        json: Json,
        @ApplicationContext context: Context,
        sessionSlotStore: SessionSlotStore
    ): AuthRepository = AuthRepository(authApi, tokenManager, json, context, sessionSlotStore)

    @Provides
    @Singleton
    fun provideContentRepository(
        contentApi: ContentApi,
        tokenManager: TokenManager,
        json: Json
    ): ContentRepository = ContentRepository(contentApi, tokenManager, json)
}
