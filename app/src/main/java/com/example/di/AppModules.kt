package com.example.di

import android.content.Context
import com.example.data.auth.GoogleAuthUiClient
import com.example.data.local.ArchiefDatabase
import com.example.data.local.AssistantDao
import com.example.data.local.CachedOaiRecordDao
import com.example.data.local.EventLogDao
import com.example.data.local.ForumDao
import com.example.data.local.ModerationDao
import com.example.data.local.NewsDao
import com.example.data.local.OaiEndpointDao
import com.example.data.local.PidHealthCacheDao
import com.example.data.local.PreferencesManager
import com.example.data.local.RagChunkDao
import com.example.data.local.RecentlyViewedDao
import com.example.data.local.SavedItemDao
import com.example.data.local.SyncMetadataDao
import com.example.data.remote.api.ArchiefRetrofitFactory
import com.example.data.remote.api.OaiPmhApiService
import com.example.data.remote.api.PidProbeApiService
import com.example.data.remote.api.RssFeedApiService
import com.example.data.repository.FirestoreRepository
import com.example.util.NetworkMonitor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    @Named("standard")
    fun provideStandardOkHttpClient(): OkHttpClient =
        ArchiefRetrofitFactory.createStandardOkHttpClient()

    @Provides
    @Singleton
    @Named("pid_no_redirect")
    fun providePidNoRedirectOkHttpClient(): OkHttpClient =
        ArchiefRetrofitFactory.createPidProbeOkHttpClient()

    @Provides
    @Singleton
    fun provideOaiPmhApiService(
        @Named("standard") client: OkHttpClient
    ): OaiPmhApiService = ArchiefRetrofitFactory.createOaiPmhApi(client)

    @Provides
    @Singleton
    fun provideRssFeedApiService(
        @Named("standard") client: OkHttpClient
    ): RssFeedApiService = ArchiefRetrofitFactory.createRssFeedApi(client)

    @Provides
    @Singleton
    fun providePidProbeApiService(
        @Named("pid_no_redirect") client: OkHttpClient
    ): PidProbeApiService = ArchiefRetrofitFactory.createPidProbeApi(client)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideArchiefDatabase(
        @ApplicationContext context: Context
    ): ArchiefDatabase = ArchiefDatabase.getDatabase(context)

    @Provides
    fun provideSavedItemDao(db: ArchiefDatabase): SavedItemDao = db.savedItemDao()

    @Provides
    fun provideNewsDao(db: ArchiefDatabase): NewsDao = db.newsDao()

    @Provides
    fun provideCachedOaiRecordDao(db: ArchiefDatabase): CachedOaiRecordDao = db.cachedOaiRecordDao()

    @Provides
    fun provideSyncMetadataDao(db: ArchiefDatabase): SyncMetadataDao = db.syncMetadataDao()

    @Provides
    fun providePidHealthCacheDao(db: ArchiefDatabase): PidHealthCacheDao = db.pidHealthCacheDao()

    @Provides
    fun provideRagChunkDao(db: ArchiefDatabase): RagChunkDao = db.ragChunkDao()

    @Provides
    fun provideModerationDao(db: ArchiefDatabase): ModerationDao = db.moderationDao()

    @Provides
    fun provideForumDao(db: ArchiefDatabase): ForumDao = db.forumDao()

    @Provides
    fun provideAssistantDao(db: ArchiefDatabase): AssistantDao = db.assistantDao()

    @Provides
    fun provideRecentlyViewedDao(db: ArchiefDatabase): RecentlyViewedDao = db.recentlyViewedDao()

    @Provides
    fun provideOaiEndpointDao(db: ArchiefDatabase): OaiEndpointDao = db.oaiEndpointDao()

    @Provides
    fun provideEventLogDao(db: ArchiefDatabase): EventLogDao = db.eventLogDao()
}

@Module
@InstallIn(SingletonComponent::class)
object AppDataModule {

    @Provides
    @Singleton
    fun providePreferencesManager(
        @ApplicationContext context: Context
    ): PreferencesManager = PreferencesManager(context)

    @Provides
    @Singleton
    fun provideGoogleAuthUiClient(
        @ApplicationContext context: Context
    ): GoogleAuthUiClient = GoogleAuthUiClient(context)

    @Provides
    @Singleton
    fun provideNetworkMonitor(
        @ApplicationContext context: Context
    ): NetworkMonitor = NetworkMonitor(context)

    @Provides
    @Singleton
    fun provideFirestoreRepository(
        @ApplicationContext context: Context
    ): FirestoreRepository = FirestoreRepository(context)
}
