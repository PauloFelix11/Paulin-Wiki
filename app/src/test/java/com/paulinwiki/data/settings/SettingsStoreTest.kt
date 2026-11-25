package com.paulinwiki.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.paulinwiki.ai.AiModel
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun savesAndClearsTmdbKey() = runTest(UnconfinedTestDispatcher()) {
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "s.preferences_pb") })
        assertNull(store.tmdbKey.first())
        store.setTmdbKey("abc")
        assertEquals("abc", store.tmdbKey.first())
        store.setTmdbKey("  ")
        assertNull(store.tmdbKey.first())
    }

    @Test fun aiModel_defaultsToHaiku_andSaves() = runTest(UnconfinedTestDispatcher()) {
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "m.preferences_pb") })
        assertEquals(AiModel.HAIKU_5_5, store.aiModel.first())
        store.setAiModel(AiModel.OPUS_5_5)
        assertEquals(AiModel.OPUS_5_5, store.aiModel.first())
    }

    @Test fun unknownModelName_fallsBackToDefault() = runTest(UnconfinedTestDispatcher()) {
        val ds = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "u.preferences_pb") }
        ds.edit { it[stringPreferencesKey("ai_model")] = "MODELO_QUE_NAO_EXISTE" }
        assertEquals(AiModel.DEFAULT, SettingsStore(ds).aiModel.first())
    }

    @Test fun anthropicKey_saveAndClear() = runTest(UnconfinedTestDispatcher()) {
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "k.preferences_pb") })
        assertNull(store.anthropicKey.first())
        store.setAnthropicKey("  sk-ant-x  ")
        assertEquals("sk-ant-x", store.anthropicKey.first())
        store.setAnthropicKey("")
        assertNull(store.anthropicKey.first())
    }

    @Test fun articleOfTheDay_isSavedAndLoaded() = runTest {
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "a.preferences_pb") })
        assertEquals(null, store.load())
        val pick = com.paulinwiki.domain.DailyPick(java.time.LocalDate.of(2026, 11, 25), 42)
        store.save(pick)
        assertEquals(pick, store.load())
    }

    @Test fun rawgKey_trimmed_andBlankRemoves() = runTest {
        val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tmp.root, "r.preferences_pb") })
        store.setRawgKey("  abc  ")
        assertEquals("abc", store.rawgKey.first())
        store.setRawgKey(" ")
        assertEquals(null, store.rawgKey.first())
    }
}
