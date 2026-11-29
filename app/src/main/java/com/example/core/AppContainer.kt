package com.example.core

import android.content.Context
import com.example.data.ChatRepository
import com.example.data.GeneratedImageRepository
import com.example.data.HistoryRepository
import com.example.data.LocalModelRepository
import com.example.data.PinnedToolsRepository
import com.example.data.SettingsRepository
import com.example.data.VaultRepository
import com.example.database.BaluAiDatabase
import com.example.features.backup.LocalBackupEngine
import com.example.features.localai.LiteRtLocalLlmRuntime
import com.example.features.localai.LocalModelManager
import com.example.network.BackgroundRemovalService
import com.example.network.ImageGenerationService
import com.example.network.XKiroAiService

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val secretStore: SecretStore = AndroidKeystoreSecretStore(appContext)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext, secretStore)
    val database: BaluAiDatabase = BaluAiDatabase.getInstance(appContext)

    private val okHttpClient = XKiroAiService.defaultOkHttpClient()
    val aiService: XKiroAiService = XKiroAiService(appContext, okHttpClient)
    val imageGenerationService: ImageGenerationService = ImageGenerationService(appContext, okHttpClient)
    val backgroundRemovalService: BackgroundRemovalService = BackgroundRemovalService(appContext, okHttpClient)

    val chatRepository: ChatRepository = ChatRepository(database.chatDao())
    val historyRepository: HistoryRepository = HistoryRepository(
        historyDao = database.historyDao(),
        isPrivateMode = { settingsDataStore.isPrivateModeNoHistory() }
    )
    val settingsRepository: SettingsRepository = SettingsRepository(settingsDataStore)
    val vaultRepository: VaultRepository = VaultRepository(
        privateNoteDao = database.privateNoteDao(),
        promptTemplateDao = database.promptTemplateDao()
    )
    val pinnedToolsRepository: PinnedToolsRepository = PinnedToolsRepository(database.pinnedToolDao())
    val generatedImageRepository: GeneratedImageRepository = GeneratedImageRepository(database.generatedImageDao())
    val localModelRepository: LocalModelRepository = LocalModelRepository(database.localModelDao())
    val localLlmRuntime: LiteRtLocalLlmRuntime = LiteRtLocalLlmRuntime(appContext)
    val localModelManager: LocalModelManager = LocalModelManager(
        context = appContext,
        okHttpClient = okHttpClient,
        repository = localModelRepository,
        settingsRepository = settingsRepository,
        runtime = localLlmRuntime
    )
    val handoffBus: ToolHandoffBus = ToolHandoffBus()
    val localBackupEngine: LocalBackupEngine = LocalBackupEngine(database)
}
