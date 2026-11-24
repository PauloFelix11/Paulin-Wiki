package com.paulinwiki.backup

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Revisão #5: as chaves (DataStore "settings") não podem ir para o backup do Google nem para a transferência de aparelho. */
class BackupRulesTest {
    private fun res(path: String) = File("src/main/$path").readText()

    @Test fun manifestDeclaresBackupRules() {
        val manifest = res("AndroidManifest.xml")
        assertTrue(manifest, "android:dataExtractionRules=\"@xml/data_extraction_rules\"" in manifest)
        assertTrue(manifest, "android:fullBackupContent=\"@xml/backup_rules\"" in manifest)
    }

    @Test fun settingsDataStoreIsExcludedEverywhere() {
        val rules = res("res/xml/data_extraction_rules.xml")
        val cloud = rules.substringAfter("<cloud-backup").substringBefore("</cloud-backup>")
        val transfer = rules.substringAfter("<device-transfer").substringBefore("</device-transfer>")
        listOf(cloud, transfer).forEach { section ->
            assertTrue(section, "<exclude domain=\"file\" path=\"datastore/settings.preferences_pb\"" in section)
        }
        val legacy = res("res/xml/backup_rules.xml")
        assertTrue(legacy, "<exclude domain=\"file\" path=\"datastore/settings.preferences_pb\"" in legacy)
    }
}
