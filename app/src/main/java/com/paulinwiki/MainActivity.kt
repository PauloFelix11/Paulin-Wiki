package com.paulinwiki

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.paulinwiki.notify.BirthdayScheduler
import com.paulinwiki.ui.navigation.WikiScaffold
import com.paulinwiki.ui.theme.PaulinWikiTheme

class MainActivity : ComponentActivity() {
    /** Artigo a abrir (toque num aviso de aniversário). */
    private var openArticle by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openArticle = intent.articleId()
        runCatching { BirthdayScheduler.schedule(this) }
        // O app é sempre escuro: ícones claros nas barras do sistema, mesmo com o celular no tema claro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            PaulinWikiTheme {
                WikiScaffold(rememberNavController(), openArticle = openArticle, onArticleOpened = { openArticle = null })
            }
        }
    }

    // Sincroniza com o Drive ao abrir e ao sair do app.
    override fun onStart() {
        super.onStart()
        (application as PaulinWikiApp).container.driveSync.soon(delaySeconds = 0)
    }

    override fun onStop() {
        super.onStop()
        (application as PaulinWikiApp).container.driveSync.soon(delaySeconds = 0)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.articleId()?.let { openArticle = it }
    }

    private fun Intent?.articleId(): Long? = this?.getLongExtra(EXTRA_ARTICLE_ID, -1L)?.takeIf { it > 0 }

    companion object {
        const val EXTRA_ARTICLE_ID = "com.paulinwiki.ARTICLE_ID"
    }
}
