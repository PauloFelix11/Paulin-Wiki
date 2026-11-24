package com.paulinwiki.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
}
