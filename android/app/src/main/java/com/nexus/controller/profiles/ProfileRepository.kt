package com.nexus.controller.profiles

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.profileDataStore by preferencesDataStore(name = "nexus_profiles")

class ProfileRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val keyProfiles = stringPreferencesKey("profiles_json")
    private val keyActiveId = stringPreferencesKey("active_profile_id")

    val profilesFlow: Flow<List<ControllerProfile>> = context.profileDataStore.data.map { prefs ->
        val raw = prefs[keyProfiles] ?: return@map DefaultProfiles.all()
        runCatching { json.decodeFromString<List<ControllerProfile>>(raw) }.getOrElse { DefaultProfiles.all() }
    }

    val activeProfileIdFlow: Flow<String> = context.profileDataStore.data.map { it[keyActiveId] ?: "default_xbox" }

    suspend fun saveAll(profiles: List<ControllerProfile>) {
        context.profileDataStore.edit { it[keyProfiles] = json.encodeToString(profiles) }
    }

    suspend fun setActive(id: String) {
        context.profileDataStore.edit { it[keyActiveId] = id }
    }

    fun exportProfileJson(profile: ControllerProfile): String = json.encodeToString(profile)
    fun importProfileJson(raw: String): ControllerProfile? = runCatching { json.decodeFromString<ControllerProfile>(raw) }.getOrNull()
}
