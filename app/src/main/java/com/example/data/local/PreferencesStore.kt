package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.freeAiHubPrefs by preferencesDataStore(name = "free_ai_hub_prefs")

@Singleton
class PreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val remoteUrlKey = stringPreferencesKey("remote_catalog_url")
    private val lastSyncedKey = longPreferencesKey("last_synced_ms")

    val themeMode: Flow<ThemeMode> = context.freeAiHubPrefs.data.map { prefs ->
        val raw = prefs[themeModeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val remoteCatalogUrl: Flow<String> = context.freeAiHubPrefs.data.map { prefs ->
        prefs[remoteUrlKey].orEmpty()
    }

    val lastSyncedEpochMs: Flow<Long> = context.freeAiHubPrefs.data.map { prefs ->
        prefs[lastSyncedKey] ?: 0L
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.freeAiHubPrefs.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setRemoteCatalogUrl(url: String) {
        context.freeAiHubPrefs.edit { it[remoteUrlKey] = url.trim() }
    }

    suspend fun markSynced(epochMs: Long = System.currentTimeMillis()) {
        context.freeAiHubPrefs.edit { it[lastSyncedKey] = epochMs }
    }
}
