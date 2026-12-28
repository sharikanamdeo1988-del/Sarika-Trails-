package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.AiToolDao
import com.example.data.local.BookmarkDao
import com.example.data.local.FreeAiHubDatabase
import com.example.network.AiToolsApiService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val PLACEHOLDER_BASE_URL = "https://raw.githubusercontent.com/"

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, moshi: Moshi): Retrofit = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    fun provideAiToolsApiService(retrofit: Retrofit): AiToolsApiService =
        retrofit.create(AiToolsApiService::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FreeAiHubDatabase =
        Room.databaseBuilder(
            context,
            FreeAiHubDatabase::class.java,
            "free_ai_hub.db"
        ).fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideAiToolDao(db: FreeAiHubDatabase): AiToolDao = db.aiToolDao()

    @Provides
    fun provideBookmarkDao(db: FreeAiHubDatabase): BookmarkDao = db.bookmarkDao()
}
