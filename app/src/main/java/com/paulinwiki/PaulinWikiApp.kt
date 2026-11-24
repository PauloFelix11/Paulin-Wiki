package com.paulinwiki

import android.app.Application
import android.content.Context
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.OkHttpFetcher
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.backup.BackupManager
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.data.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first

/** Dependências do app, criadas à mão (sem framework de injeção). */
class AppContainer(val context: Context) {
    /** Para trabalhos que não podem parar quando a tela fecha (ex.: backup). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val database: WikiDatabase by lazy { WikiDatabase.create(context) }
    val images: ImageStore by lazy { ImageStore(context.filesDir, context.contentResolver) }
    val repository: WikiRepository by lazy { WikiRepository(database, images) }
    val http: OkHttpFetcher by lazy { OkHttpFetcher() }
    val settings: SettingsStore by lazy { SettingsStore(context) }
    val coverSearch: CoverSearch by lazy { CoverSearch(http) { settings.tmdbKey.first() } }
    val backup: BackupManager by lazy { BackupManager(database, context.filesDir, context.cacheDir) }
}

class PaulinWikiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
