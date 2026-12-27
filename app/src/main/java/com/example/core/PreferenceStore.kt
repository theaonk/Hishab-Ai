package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hishabDataStore by preferencesDataStore(name = "hishab_prefs")

class PreferenceStore(context: Context) {
    private val store = context.applicationContext.hishabDataStore

    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val ACTIVE_BUSINESS_ID = stringPreferencesKey("active_business_id")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
    }

    val languageFlow: Flow<AppLanguage> = store.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val activeBusinessIdFlow: Flow<String?> = store.data.map { prefs ->
        prefs[Keys.ACTIVE_BUSINESS_ID]
    }

    val demoModeFlow: Flow<Boolean> = store.data.map { prefs ->
        prefs[Keys.DEMO_MODE] ?: false
    }

    val autoSpeakFlow: Flow<Boolean> = store.data.map { prefs ->
        prefs[Keys.AUTO_SPEAK] ?: true
    }

    val lastSyncMillisFlow: Flow<Long> = store.data.map { prefs ->
        prefs[Keys.LAST_SYNC_MILLIS] ?: 0L
    }

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setActiveBusinessId(businessId: String?) {
        store.edit { prefs ->
            if (businessId.isNullOrBlank()) prefs.remove(Keys.ACTIVE_BUSINESS_ID)
            else prefs[Keys.ACTIVE_BUSINESS_ID] = businessId
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        store.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        store.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        store.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }
}
