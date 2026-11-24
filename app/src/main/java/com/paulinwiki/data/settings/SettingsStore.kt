package com.paulinwiki.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paulinwiki.ai.AiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.settingsDataStore)

    val tmdbKey: Flow<String?> = store.data.map { it[TMDB_KEY]?.takeIf(String::isNotBlank) }
    val anthropicKey: Flow<String?> = store.data.map { it[ANTHROPIC_KEY]?.takeIf(String::isNotBlank) }
    val aiModel: Flow<AiModel> = store.data.map { AiModel.fromName(it[AI_MODEL]) }

    suspend fun setAnthropicKey(key: String?) {
        store.edit { prefs ->
            val clean = key?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(ANTHROPIC_KEY) else prefs[ANTHROPIC_KEY] = clean
        }
    }

    suspend fun setAiModel(model: AiModel) {
        store.edit { it[AI_MODEL] = model.name }
    }

    suspend fun setTmdbKey(key: String?) {
        store.edit { prefs ->
            val clean = key?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(TMDB_KEY) else prefs[TMDB_KEY] = clean
        }
    }

    private companion object {
        val TMDB_KEY = stringPreferencesKey("tmdb_key")
        val ANTHROPIC_KEY = stringPreferencesKey("anthropic_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
    }
}
