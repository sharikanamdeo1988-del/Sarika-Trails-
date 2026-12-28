package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.GetFilteredToolsUseCase
import com.example.model.AiCategory
import com.example.model.AiTool
import com.example.model.ThemeMode
import com.example.repository.AiToolsRepository
import com.example.repository.CatalogSyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HubUiState(
    val allTools: List<AiTool> = emptyList(),
    val filteredTools: List<AiTool> = emptyList(),
    val featuredTools: List<AiTool> = emptyList(),
    val trendingTools: List<AiTool> = emptyList(),
    val newTools: List<AiTool> = emptyList(),
    val bookmarkedTools: List<AiTool> = emptyList(),
    val categoryCounts: Map<AiCategory, Int> = emptyMap(),
    val searchQuery: String = "",
    val selectedCategory: AiCategory? = null,
    val freeOnly: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val remoteCatalogUrl: String = "",
    val lastSyncedEpochMs: Long = 0L,
    val isRefreshing: Boolean = false,
    val isReady: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: AiToolsRepository,
    private val filterUseCase: GetFilteredToolsUseCase
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<AiCategory?>(null)
    private val _freeOnly = MutableStateFlow(false)
    private val _isRefreshing = MutableStateFlow(false)
    private val _isReady = MutableStateFlow(false)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val uiState: StateFlow<HubUiState> = combine(
        repository.tools,
        _searchQuery,
        _selectedCategory,
        _freeOnly,
        combine(
            repository.themeMode,
            repository.remoteCatalogUrl,
            repository.lastSyncedEpochMs,
            _isRefreshing,
            _isReady
        ) { theme, url, synced, refreshing, ready ->
            MetaState(theme, url, synced, refreshing, ready)
        }
    ) { tools, query, category, freeOnly, meta ->
        val filtered = filterUseCase.filter(tools, query, category, freeOnly)
        HubUiState(
            allTools = tools,
            filteredTools = filtered,
            featuredTools = tools.filter { it.featured },
            trendingTools = tools.filter { it.trending },
            newTools = tools.filter { it.isNew },
            bookmarkedTools = tools.filter { it.isBookmarked },
            categoryCounts = AiCategory.entries.associateWith { cat ->
                tools.count { it.categoryEnum == cat }
            },
            searchQuery = query,
            selectedCategory = category,
            freeOnly = freeOnly,
            themeMode = meta.themeMode,
            remoteCatalogUrl = meta.remoteUrl,
            lastSyncedEpochMs = meta.lastSyncedMs,
            isRefreshing = meta.isRefreshing,
            isReady = meta.isReady
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HubUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isReady.value = true
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: AiCategory?) {
        _selectedCategory.value = category
    }

    fun toggleFreeOnly() {
        _freeOnly.value = !_freeOnly.value
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _freeOnly.value = false
    }

    fun toggleBookmark(tool: AiTool) {
        viewModelScope.launch {
            val saved = repository.toggleBookmark(tool.id)
            _snackbarMessage.value = if (saved) {
                "${tool.name} saved for offline access"
            } else {
                "Removed ${tool.name} from saved tools"
            }
        }
    }

    fun refreshCatalog() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = repository.refreshCatalog()
            _isRefreshing.value = false
            _snackbarMessage.value = when (result) {
                is CatalogSyncResult.RemoteSynced -> "Synced ${result.count} AI tools from remote JSON"
                is CatalogSyncResult.LocalReloaded -> "Refreshed ${result.count} curated AI tools"
                is CatalogSyncResult.FallbackToLocal -> "Offline mode — loaded ${result.count} cached tools"
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun cycleQuickTheme() {
        val current = uiState.value.themeMode
        val next = if (current == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        setThemeMode(next)
    }

    fun saveRemoteCatalogUrl(url: String) {
        viewModelScope.launch {
            repository.setRemoteCatalogUrl(url)
            _snackbarMessage.value = if (url.isBlank()) {
                "Using bundled local ai_tools.json catalog"
            } else {
                "Remote JSON URL saved — pull down to sync"
            }
        }
    }

    fun getRelatedTools(tool: AiTool): List<AiTool> {
        return filterUseCase.relatedTools(tool, uiState.value.allTools)
    }

    fun notifyMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private data class MetaState(
        val themeMode: ThemeMode,
        val remoteUrl: String,
        val lastSyncedMs: Long,
        val isRefreshing: Boolean,
        val isReady: Boolean
    )
}
