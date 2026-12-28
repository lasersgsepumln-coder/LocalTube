package com.example

import android.app.Application
import android.content.Context
import com.example.ai.GeminiChatService
import com.example.ai.OfflineCommandBot
import com.example.backup.LocalBackupManager
import com.example.data.db.LocalTubeDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LocalTubeRepository
import com.example.library.MediaLibraryManager
import com.example.player.LocalTubePlayerController

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: LocalTubeDatabase = LocalTubeDatabase.getInstance(appContext)
    val repository: LocalTubeRepository = LocalTubeRepository(database.dao())
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val mediaLibraryManager: MediaLibraryManager = MediaLibraryManager(appContext, repository)
    val backupManager: LocalBackupManager = LocalBackupManager(appContext, repository, preferencesRepository)
    val playerController: LocalTubePlayerController = LocalTubePlayerController(appContext, repository)
    val geminiChatService: GeminiChatService = GeminiChatService()
    val offlineCommandBot: OfflineCommandBot = OfflineCommandBot(repository)
}

/**
 * NOTE: Firebase App Check is intentionally NOT initialized here.
 * It is wired in MainActivity.onCreate() with the launch Intent per App Check requirements.
 */
class LocalTubeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
