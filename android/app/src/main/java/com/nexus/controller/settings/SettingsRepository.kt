package com.nexus.controller.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "nexus_settings")

class SettingsRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val keySettings = stringPreferencesKey("app_settings_json")

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[keySettings] ?: return@map AppSettings()
        runCatching { json.decodeFromString<AppSettings>(raw) }.getOrElse { AppSettings() }
    }

    suspend fun save(settings: AppSettings) {
        context.settingsDataStore.edit { it[keySettings] = json.encodeToString(settings) }
    }

    fun exportBackupJson(settings: AppSettings): String = json.encodeToString(settings)
    fun importBackupJson(raw: String): AppSettings? = runCatching { json.decodeFromString<AppSettings>(raw) }.getOrNull()
}
