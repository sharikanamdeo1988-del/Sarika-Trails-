package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bodyProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "drape_body_profile"
)

class BodyProfileStore(private val context: Context) {
    private object Keys {
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val CHEST_CM = intPreferencesKey("chest_cm")
        val WAIST_CM = intPreferencesKey("waist_cm")
        val SHOULDER_CM = intPreferencesKey("shoulder_cm")
        val PREFERRED_FIT = stringPreferencesKey("preferred_fit")
        val USE_METRIC = booleanPreferencesKey("use_metric")
    }

    val profileFlow: Flow<BodyProfile> = context.bodyProfileDataStore.data.map { prefs ->
        val fitName = prefs[Keys.PREFERRED_FIT] ?: FitStyle.REGULAR.name
        val fit = FitStyle.entries.firstOrNull { it.name == fitName } ?: FitStyle.REGULAR
        BodyProfile(
            heightCm = prefs[Keys.HEIGHT_CM] ?: 172,
            chestCm = prefs[Keys.CHEST_CM] ?: 94,
            waistCm = prefs[Keys.WAIST_CM] ?: 76,
            shoulderCm = prefs[Keys.SHOULDER_CM] ?: 43,
            preferredFit = fit,
            useMetric = prefs[Keys.USE_METRIC] ?: true
        )
    }

    suspend fun updateProfile(profile: BodyProfile) {
        context.bodyProfileDataStore.edit { prefs ->
            prefs[Keys.HEIGHT_CM] = profile.heightCm.coerceIn(135, 220)
            prefs[Keys.CHEST_CM] = profile.chestCm.coerceIn(70, 145)
            prefs[Keys.WAIST_CM] = profile.waistCm.coerceIn(55, 135)
            prefs[Keys.SHOULDER_CM] = profile.shoulderCm.coerceIn(32, 60)
            prefs[Keys.PREFERRED_FIT] = profile.preferredFit.name
            prefs[Keys.USE_METRIC] = profile.useMetric
        }
    }
}
