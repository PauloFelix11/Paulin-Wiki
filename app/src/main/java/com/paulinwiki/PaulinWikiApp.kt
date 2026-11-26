package com.paulinwiki

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.paulinwiki.ai.AiSettings
import com.paulinwiki.ai.ClaudeAssistant
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.DetailsFetcher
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
import kotlinx.coroutines.launch
import com.paulinwiki.sync.DriveRest
import com.paulinwiki.sync.DriveSync
import com.paulinwiki.sync.GoogleDriveAuth
import com.paulinwiki.sync.SyncEngine
import okhttp3.OkHttpClient
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory

/** Dependências do app, criadas à mão (sem framework de injeção). */
class AppContainer(val context: Context) {
    /** Para trabalhos que não podem parar quando a tela fecha (ex.: backup). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val database: WikiDatabase by lazy { WikiDatabase.create(context) }
    val images: ImageStore by lazy { ImageStore(context.filesDir, context.contentResolver) }
    val repository: WikiRepository by lazy { WikiRepository(database, images) }
    val http: OkHttpFetcher by lazy { OkHttpFetcher() }
    val settings: SettingsStore by lazy { SettingsStore(context) }
    val coverSearch: CoverSearch by lazy { CoverSearch(http, rawgKey = { settings.rawgKey.first() }) { settings.tmdbKey.first() } }
    val details: DetailsFetcher by lazy { DetailsFetcher(http, rawgKey = { settings.rawgKey.first() }) { settings.tmdbKey.first() } }

    /** Há uma rede com internet ativa? (Wi-Fi ou dados móveis) */
    fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    val claude: ClaudeAssistant by lazy {
        ClaudeAssistant(settings = { AiSettings(settings.anthropicKey.first(), settings.aiModel.first()) })
    }
    val backup: BackupManager by lazy { BackupManager(database, context.filesDir, context.cacheDir) }
    val driveAuth: GoogleDriveAuth by lazy { GoogleDriveAuth(context) }
    val driveSync: DriveSync by lazy {
        DriveSync(context, driveAuth, settings) {
            SyncEngine(DriveRest(token = { driveAuth.token() }), backup, settings, context.filesDir, context.cacheDir)
        }
    }

    /** Qualquer mudança nos dados agenda uma sincronização com o Drive (se estiver ligada). */
    fun watchChangesForSync() {
        appScope.launch {
            driveSync.init()
            database.invalidationTracker
                .createFlow("articles", "article_subcategories", "gallery_images", "article_links", "group_intros", emitInitialState = false)
                .collect { if (settings.syncEnabled()) driveSync.soon() }
        }
    }
}

class PaulinWikiApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { imageHttpClient() })) }
            .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.watchChangesForSync()
    }
}

/** Cliente HTTP das imagens (Coil), identificado como o app (a Wikimedia pede um User-Agent próprio). */
fun imageHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", OkHttpFetcher.USER_AGENT).build())
    }
    .build()
