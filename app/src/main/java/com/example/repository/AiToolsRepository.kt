package com.example.repository

import com.example.data.local.AiToolDao
import com.example.data.local.AiToolEntity
import com.example.data.local.AssetToolsLoader
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.PreferencesStore
import com.example.model.AiCategory
import com.example.model.AiTool
import com.example.model.AiToolDto
import com.example.model.PricingTier
import com.example.model.ThemeMode
import com.example.network.AiToolsApiService
import com.example.utils.UrlUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val LIST_SEPARATOR = "\u001F"

sealed interface CatalogSyncResult {
    data class RemoteSynced(val count: Int) : CatalogSyncResult
    data class LocalReloaded(val count: Int) : CatalogSyncResult
    data class FallbackToLocal(val count: Int, val reason: String) : CatalogSyncResult
}

@Singleton
class AiToolsRepository @Inject constructor(
    private val aiToolDao: AiToolDao,
    private val bookmarkDao: BookmarkDao,
    private val assetLoader: AssetToolsLoader,
    private val apiService: AiToolsApiService,
    private val preferencesStore: PreferencesStore
) {
    val themeMode: Flow<ThemeMode> = preferencesStore.themeMode
    val remoteCatalogUrl: Flow<String> = preferencesStore.remoteCatalogUrl
    val lastSyncedEpochMs: Flow<Long> = preferencesStore.lastSyncedEpochMs

    val tools: Flow<List<AiTool>> = combine(
        aiToolDao.observeAllTools(),
        bookmarkDao.observeBookmarkedIds()
    ) { entities, bookmarkedIds ->
        val bookmarkSet = bookmarkedIds.toSet()
        entities.map { entity -> entity.toDomain(isBookmarked = entity.id in bookmarkSet) }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (aiToolDao.getToolCount() == 0) {
            val bundled = assetLoader.loadBundledTools()
            val entities = bundled.mapIndexedNotNull { idx, dto -> dto.toEntityOrNull(idx) }
            if (entities.isNotEmpty()) {
                aiToolDao.upsertAll(entities)
                preferencesStore.markSynced()
            }
        }
    }

    suspend fun refreshCatalog(): CatalogSyncResult = withContext(Dispatchers.IO) {
        val remoteUrl = preferencesStore.remoteCatalogUrl.first().trim()
        if (remoteUrl.isNotEmpty() && UrlUtils.isSafeWebUrl(remoteUrl)) {
            try {
                val remoteDtos = apiService.fetchCatalog(remoteUrl)
                val remoteEntities = remoteDtos.mapIndexedNotNull { idx, dto -> dto.toEntityOrNull(idx) }
                if (remoteEntities.isNotEmpty()) {
                    aiToolDao.upsertAll(remoteEntities)
                    preferencesStore.markSynced()
                    return@withContext CatalogSyncResult.RemoteSynced(remoteEntities.size)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallbackCount = reloadLocalAssets()
                return@withContext CatalogSyncResult.FallbackToLocal(
                    count = fallbackCount,
                    reason = e.localizedMessage ?: "Network unavailable"
                )
            }
        }
        val count = reloadLocalAssets()
        CatalogSyncResult.LocalReloaded(count)
    }

    private suspend fun reloadLocalAssets(): Int {
        val bundled = assetLoader.loadBundledTools()
        val entities = bundled.mapIndexedNotNull { idx, dto -> dto.toEntityOrNull(idx) }
        if (entities.isNotEmpty()) {
            aiToolDao.upsertAll(entities)
            preferencesStore.markSynced()
        }
        return entities.size
    }

    suspend fun toggleBookmark(toolId: String): Boolean = withContext(Dispatchers.IO) {
        val currentlySaved = bookmarkDao.isBookmarked(toolId)
        if (currentlySaved) {
            bookmarkDao.deleteBookmark(toolId)
            false
        } else {
            bookmarkDao.insertBookmark(BookmarkEntity(toolId = toolId))
            true
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    suspend fun setRemoteCatalogUrl(url: String) {
        preferencesStore.setRemoteCatalogUrl(url)
    }

    private fun AiToolDto.toEntityOrNull(index: Int): AiToolEntity? {
        val cleanName = name.trim()
        val cleanUrl = website.trim()
        if (cleanName.isEmpty() || !UrlUtils.isSafeWebUrl(cleanUrl)) return null
        val slug = id?.trim()?.takeIf { it.isNotEmpty() }
            ?: cleanName.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifEmpty { "tool-$index" }
        val resolvedTier = PricingTier.from(pricing, free)
        return AiToolEntity(
            id = slug,
            name = cleanName,
            category = category.trim().ifEmpty { AiCategory.CHAT.displayName },
            description = description.trim(),
            website = cleanUrl,
            free = free || resolvedTier == PricingTier.FREE,
            pricing = resolvedTier.name,
            logo = logo.trim(),
            rating = rating.coerceIn(1.0, 5.0),
            featured = featured,
            trending = trending,
            isNew = isNew,
            previewGroup = previewGroup.trim().lowercase(Locale.ROOT).ifEmpty { "chat" },
            featuresSerialized = features.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(LIST_SEPARATOR),
            tagsSerialized = tags.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(LIST_SEPARATOR),
            sortOrder = index
        )
    }

    private fun AiToolEntity.toDomain(isBookmarked: Boolean): AiTool {
        val categoryEnum = AiCategory.fromJsonValue(category)
        val tier = PricingTier.from(pricing, free)
        return AiTool(
            id = id,
            name = name,
            category = categoryEnum.displayName,
            categoryEnum = categoryEnum,
            description = description,
            website = website,
            free = free,
            pricingTier = tier,
            logo = logo,
            rating = rating,
            featured = featured,
            trending = trending,
            isNew = isNew,
            previewGroup = previewGroup,
            features = if (featuresSerialized.isBlank()) emptyList() else featuresSerialized.split(LIST_SEPARATOR),
            tags = if (tagsSerialized.isBlank()) emptyList() else tagsSerialized.split(LIST_SEPARATOR),
            isBookmarked = isBookmarked
        )
    }
}
