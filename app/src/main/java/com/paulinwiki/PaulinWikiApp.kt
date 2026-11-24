package com.paulinwiki

import android.app.Application
import android.content.Context
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.OkHttpFetcher
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.images.ImageStore

/** Dependências do app, criadas à mão (sem framework de injeção). */
class AppContainer(val context: Context) {
    val database: WikiDatabase by lazy { WikiDatabase.create(context) }
    val images: ImageStore by lazy { ImageStore(context.filesDir, context.contentResolver) }
    val repository: WikiRepository by lazy { WikiRepository(database, images) }
    val http: OkHttpFetcher by lazy { OkHttpFetcher() }
    val coverSearch: CoverSearch by lazy { CoverSearch(http) { null } }
}

class PaulinWikiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
