package com.example.network

import com.example.model.AiToolDto
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * Retrofit endpoint for fetching an updated `ai_tools.json` catalog hosted on GitHub Raw
 * or any HTTPS JSON host. Falls back cleanly to the bundled `assets/ai_tools.json` when offline
 * or when no remote URL is configured.
 */
interface AiToolsApiService {
    @GET
    suspend fun fetchCatalog(@Url catalogUrl: String): List<AiToolDto>
}
