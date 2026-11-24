package com.paulinwiki

import android.app.Application
import android.content.Context

/** Dependências do app, criadas à mão (sem framework de injeção). */
class AppContainer(val context: Context)

class PaulinWikiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
