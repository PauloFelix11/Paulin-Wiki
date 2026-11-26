package com.paulinwiki.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paulinwiki.ai.AiModel
import com.paulinwiki.domain.DailyPick
import com.paulinwiki.domain.DailyPickStore
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val store: DataStore<Preferences>) : DailyPickStore, com.paulinwiki.notify.NotifiedStore, com.paulinwiki.sync.SyncPrefs {
    constructor(context: Context) : this(context.settingsDataStore)

    val tmdbKey: Flow<String?> = store.data.map { it[TMDB_KEY]?.takeIf(String::isNotBlank) }
    val rawgKey: Flow<String?> = store.data.map { it[RAWG_KEY]?.takeIf(String::isNotBlank) }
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

    suspend fun setRawgKey(key: String?) {
        store.edit { prefs ->
            val clean = key?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(RAWG_KEY) else prefs[RAWG_KEY] = clean
        }
    }

    suspend fun setTmdbKey(key: String?) {
        store.edit { prefs ->
            val clean = key?.trim()
            if (clean.isNullOrEmpty()) prefs.remove(TMDB_KEY) else prefs[TMDB_KEY] = clean
        }
    }

    override suspend fun load(): DailyPick? {
        val prefs = store.data.first()
        val date = prefs[AOTD_DATE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val id = prefs[AOTD_ID] ?: return null
        return DailyPick(date, id)
    }

    override suspend fun save(pick: DailyPick) {
        store.edit {
            it[AOTD_DATE] = pick.date.toString()
            it[AOTD_ID] = pick.articleId
        }
    }

    override suspend fun notified(date: LocalDate): Set<Long> {
        val prefs = store.data.first()
        if (prefs[NOTIFIED_DATE] != date.toString()) return emptySet()
        return prefs[NOTIFIED_IDS].orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
    }

    override suspend fun markNotified(date: LocalDate, ids: Set<Long>) {
        store.edit {
            it[NOTIFIED_DATE] = date.toString()
            it[NOTIFIED_IDS] = ids.joinToString(",")
        }
    }

    override suspend fun syncEnabled(): Boolean = store.data.first()[SYNC_ENABLED] == true
    override suspend fun setSyncEnabled(enabled: Boolean) { store.edit { it[SYNC_ENABLED] = enabled } }
    val syncEnabledFlow: Flow<Boolean> = store.data.map { it[SYNC_ENABLED] == true }

    override suspend fun syncState(): com.paulinwiki.sync.SyncState {
        val p = store.data.first()
        return com.paulinwiki.sync.SyncState(p[SYNC_VERSION], p[SYNC_HASH], p[SYNC_AT])
    }

    override suspend fun saveSyncState(s: com.paulinwiki.sync.SyncState) {
        store.edit { p ->
            if (s.lastVersion == null) p.remove(SYNC_VERSION) else p[SYNC_VERSION] = s.lastVersion
            if (s.lastHash == null) p.remove(SYNC_HASH) else p[SYNC_HASH] = s.lastHash
            if (s.lastSyncAt == null) p.remove(SYNC_AT) else p[SYNC_AT] = s.lastSyncAt
        }
    }

    private companion object {
        val SYNC_ENABLED = androidx.datastore.preferences.core.booleanPreferencesKey("sync_enabled")
        val SYNC_VERSION = stringPreferencesKey("sync_last_version")
        val SYNC_HASH = stringPreferencesKey("sync_last_hash")
        val SYNC_AT = longPreferencesKey("sync_last_at")
        val NOTIFIED_DATE = stringPreferencesKey("birthday_notified_date")
        val NOTIFIED_IDS = stringPreferencesKey("birthday_notified_ids")
        val AOTD_DATE = stringPreferencesKey("article_of_the_day_date")
        val AOTD_ID = longPreferencesKey("article_of_the_day_id")
        val TMDB_KEY = stringPreferencesKey("tmdb_key")
        val RAWG_KEY = stringPreferencesKey("rawg_key")
        val ANTHROPIC_KEY = stringPreferencesKey("anthropic_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
    }
}
