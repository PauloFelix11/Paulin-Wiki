package com.paulinwiki

import android.app.Application
import android.content.Context
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.images.ImageDeleter
import java.io.File

/** Dependências do app, criadas à mão (sem framework de injeção). */
class AppContainer(val context: Context) {
    val database: WikiDatabase by lazy { WikiDatabase.create(context) }
    private val imageDeleter = ImageDeleter { File(context.filesDir, it).delete() }
    val repository: WikiRepository by lazy { WikiRepository(database, imageDeleter) }
}

class PaulinWikiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
