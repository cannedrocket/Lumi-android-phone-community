package com.lumi.app.core.di

import android.content.Context
import com.lumi.app.core.network.AuthInterceptor
import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.TrpcClient
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.remote.api.AgentApi
import com.lumi.app.data.remote.api.AuthApi
import com.lumi.app.data.remote.api.CollectionApi
import com.lumi.app.data.remote.api.ConvertApi
import com.lumi.app.data.remote.api.ExploreApi
import com.lumi.app.data.remote.api.FavoriteApi
import com.lumi.app.data.remote.api.HealthApi
import com.lumi.app.data.remote.api.LiveTvApi
import com.lumi.app.data.remote.api.MediaItemApi
import com.lumi.app.data.remote.api.MediaLibraryApi
import com.lumi.app.data.remote.api.PersonApi
import com.lumi.app.data.remote.api.PlaybackApi
import com.lumi.app.data.remote.api.PlaylistApi
import com.lumi.app.data.remote.api.RecommendationApi
import com.lumi.app.data.remote.api.SearchApi
import com.lumi.app.data.remote.api.SearchPresetApi
import com.lumi.app.data.remote.api.StreamingApi
import com.lumi.app.data.remote.api.SubtitleApi
import com.lumi.app.data.repository.AgentRepository
import com.lumi.app.data.repository.AuthRepository
import com.lumi.app.data.repository.CollectionRepository
import com.lumi.app.data.repository.ConvertRepository
import com.lumi.app.data.repository.ExploreRepository
import com.lumi.app.data.repository.FavoriteRepository
import com.lumi.app.data.repository.LiveTvRepository
import com.lumi.app.data.repository.MediaRepository
import com.lumi.app.data.repository.MediaLibraryRepository
import com.lumi.app.data.repository.PersonRepository
import com.lumi.app.data.repository.PlaybackRepository
import com.lumi.app.data.repository.PlaylistRepository
import com.lumi.app.data.repository.SearchRepository
import com.lumi.app.data.repository.SearchPresetRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

/**
 * Hilt module for repository-layer dependencies.
 *
 * Registers API wrappers and repositories in the application graph.
 */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    // ===== APIs =====

    @Provides
    @Singleton
    fun provideAuthApi(trpcClient: TrpcClient): AuthApi = AuthApi(trpcClient)

    @Provides
    @Singleton
    fun provideHealthApi(trpcClient: TrpcClient): HealthApi = HealthApi(trpcClient)

    @Provides
    @Singleton
    fun provideMediaItemApi(trpcClient: TrpcClient): MediaItemApi = MediaItemApi(trpcClient)

    @Provides
    @Singleton
    fun provideRecommendationApi(trpcClient: TrpcClient): RecommendationApi =
        RecommendationApi(trpcClient)

    @Provides
    @Singleton
    fun providePlaybackApi(trpcClient: TrpcClient): PlaybackApi = PlaybackApi(trpcClient)

    @Provides
    @Singleton
    fun provideStreamingApi(
        trpcClient: TrpcClient,
    ): StreamingApi = StreamingApi(trpcClient)

    @Provides
    @Singleton
    fun provideSearchApi(trpcClient: TrpcClient): SearchApi = SearchApi(trpcClient)

    @Provides
    @Singleton
    fun provideSearchPresetApi(trpcClient: TrpcClient): SearchPresetApi = SearchPresetApi(trpcClient)

    @Provides
    @Singleton
    fun provideFavoriteApi(trpcClient: TrpcClient): FavoriteApi = FavoriteApi(trpcClient)

    @Provides
    @Singleton
    fun provideCollectionApi(trpcClient: TrpcClient): CollectionApi = CollectionApi(trpcClient)

    @Provides
    @Singleton
    fun providePersonApi(trpcClient: TrpcClient): PersonApi = PersonApi(trpcClient)

    @Provides
    @Singleton
    fun provideLiveTvApi(trpcClient: TrpcClient): LiveTvApi = LiveTvApi(trpcClient)

    @Provides
    @Singleton
    fun providePlaylistApi(trpcClient: TrpcClient): PlaylistApi = PlaylistApi(trpcClient)

    @Provides
    @Singleton
    fun provideExploreApi(trpcClient: TrpcClient): ExploreApi = ExploreApi(trpcClient)

    @Provides
    @Singleton
    fun provideAgentApi(trpcClient: TrpcClient): AgentApi = AgentApi(trpcClient)

    @Provides
    @Singleton
    fun provideMediaLibraryApi(trpcClient: TrpcClient): MediaLibraryApi = MediaLibraryApi(trpcClient)

    @Provides
    @Singleton
    fun provideSubtitleApi(trpcClient: TrpcClient): SubtitleApi = SubtitleApi(trpcClient)

    @Provides
    @Singleton
    fun provideConvertApi(trpcClient: TrpcClient): ConvertApi = ConvertApi(trpcClient)


    @Provides
    @Singleton
    fun provideAuthRepository(
        authApi: AuthApi,
        userPreferences: UserPreferences,
    ): AuthRepository = AuthRepository(authApi, userPreferences)

    @Provides
    @Singleton
    fun provideMediaRepository(
        mediaItemApi: MediaItemApi,
        recommendationApi: RecommendationApi,
        apiConfig: ApiConfig,
    ): MediaRepository = MediaRepository(mediaItemApi, recommendationApi, apiConfig)

    @Provides
    @Singleton
    fun provideConvertRepository(
        convertApi: ConvertApi,
        apiConfig: ApiConfig,
        userPreferences: UserPreferences,
        @ApplicationContext context: Context,
    ): ConvertRepository = ConvertRepository(convertApi, apiConfig, userPreferences, context)

    @Provides
    @Singleton
    fun providePlaybackRepository(
        playbackApi: PlaybackApi,
        streamingApi: StreamingApi,
        mediaItemApi: MediaItemApi,
        subtitleApi: SubtitleApi,
        apiConfig: ApiConfig,
    ): PlaybackRepository = PlaybackRepository(playbackApi, streamingApi, mediaItemApi, subtitleApi, apiConfig)

    @Provides
    @Singleton
    fun provideSearchRepository(
        searchApi: SearchApi,
        apiConfig: ApiConfig,
    ): SearchRepository = SearchRepository(searchApi, apiConfig)

    @Provides
    @Singleton
    fun provideSearchPresetRepository(
        searchPresetApi: SearchPresetApi,
    ): SearchPresetRepository = SearchPresetRepository(searchPresetApi)

    @Provides
    @Singleton
    fun provideFavoriteRepository(
        favoriteApi: FavoriteApi,
        apiConfig: ApiConfig,
    ): FavoriteRepository = FavoriteRepository(favoriteApi, apiConfig)

    @Provides
    @Singleton
    fun provideCollectionRepository(
        collectionApi: CollectionApi,
        apiConfig: ApiConfig,
    ): CollectionRepository = CollectionRepository(collectionApi, apiConfig)

    @Provides
    @Singleton
    fun providePersonRepository(
        personApi: PersonApi,
        apiConfig: ApiConfig,
    ): PersonRepository = PersonRepository(personApi, apiConfig)

    @Provides
    @Singleton
    fun provideLiveTvRepository(
        liveTvApi: LiveTvApi,
        apiConfig: ApiConfig,
        okHttpClient: OkHttpClient,
    ): LiveTvRepository = LiveTvRepository(liveTvApi, apiConfig, okHttpClient)

    @Provides
    @Singleton
    fun providePlaylistRepository(
        playlistApi: PlaylistApi,
        apiConfig: ApiConfig,
    ): PlaylistRepository = PlaylistRepository(playlistApi, apiConfig)

    @Provides
    @Singleton
    fun provideExploreRepository(
        exploreApi: ExploreApi,
    ): ExploreRepository = ExploreRepository(exploreApi)

    @Provides
    @Singleton
    fun provideAgentRepository(
        agentApi: AgentApi,
    ): AgentRepository = AgentRepository(agentApi)

    @Provides
    @Singleton
    fun provideMediaLibraryRepository(
        mediaLibraryApi: MediaLibraryApi,
    ): MediaLibraryRepository = MediaLibraryRepository(mediaLibraryApi)

}
