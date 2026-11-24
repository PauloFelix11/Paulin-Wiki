package com.paulinwiki.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.settingsDataStore)

    val tmdbKey: Flow<String?> = store.data.map { it[TMDB_KEY]?.takeIf(String::isNotBlank) }

    suspend fun setTmdbKey(key: String?) {
        store.edit { prefs ->
            val clean = key?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(TMDB_KEY) else prefs[TMDB_KEY] = clean
        }
    }

    private companion object {
        val TMDB_KEY = stringPreferencesKey("tmdb_key")
    }
}
