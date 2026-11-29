package com.example.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.BuildConfig
import com.example.R
import com.example.core.AppContainer
import com.example.core.LocalAppCopy
import com.example.domain.AppSettings
import com.example.domain.ToolCatalog
import com.example.domain.ToolItem
import com.example.features.backup.LocalBackupScreen
import com.example.features.chat.AiChatScreen
import com.example.features.chat.AiChatViewModel
import com.example.features.gallery.AiImageGalleryScreen
import com.example.features.history.HistoryScreen
import com.example.features.home.HomeScreen
import com.example.features.localai.LocalModelsScreen
import com.example.features.offline.audio.OfflineAudioToolsScreen
import com.example.features.offline.console.LocalCommandConsoleScreen
import com.example.features.offline.image.OfflineImageToolsScreen
import com.example.features.offline.ocr.OfflineOcrScreen
import com.example.features.offline.pdf.OfflinePdfToolsScreen
import com.example.features.offline.qr.QrToolsScreen
import com.example.features.offline.thumbnail.ThumbnailStudioScreen
import com.example.features.offline.voice.VoiceStudioScreen
import com.example.features.offline.watermark.OfflineImageWatermarkScreen
import com.example.features.settings.SettingsScreen
import com.example.features.tools.AiBgRemoverScreen
import com.example.features.tools.AiImageGenScreen
import com.example.features.tools.AiToolsHubScreen
import com.example.features.tools.TextAiToolScreen
import com.example.features.vault.PrivateVaultScreen
import com.example.features.whatsnew.WhatsNewSheet
import kotlinx.coroutines.launch

object AppRoutes {
    const val TAB_HOME = "tab_home"
    const val TAB_TOOLS = "tab_tools"
    const val TAB_CHAT = "tab_chat"
    const val TAB_HISTORY = "tab_history"
    const val TAB_SETTINGS = "tab_settings"

    const val TEXT_TOOL = "text_tool/{toolId}"
    const val AI_IMAGE_GEN = "ai_image_gen"
    const val AI_IMAGE_GALLERY = "ai_image_gallery"
    const val AI_BG_REMOVER = "ai_bg_remover"
    const val OFFLINE_IMAGE = "offline_image/{tab}"
    const val OFFLINE_AUDIO = "offline_audio/{tab}"
    const val OFFLINE_PDF = "offline_pdf/{tab}"
    const val OFFLINE_QR = "offline_qr/{tab}"
    const val OFFLINE_CONSOLE = "offline_console"
    const val OFFLINE_OCR = "offline_ocr"
    const val OFFLINE_VOICE = "offline_voice"
    const val OFFLINE_WATERMARK = "offline_watermark"
    const val OFFLINE_THUMBNAIL = "offline_thumbnail"
    const val LOCAL_BACKUP = "local_backup"
    const val LOCAL_VAULT = "local_vault/{tab}"
    const val LOCAL_MODELS = "local_models"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    @DrawableRes val customIconRes: Int? = null
)

@Composable
fun BaluAiToolsRoot(
    container: AppContainer,
    settings: AppSettings
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val copy = LocalAppCopy.current

    val chatViewModel: AiChatViewModel = viewModel(
        factory = remember(container) {
            AiChatViewModel.Factory(
                chatRepository = container.chatRepository,
                historyRepository = container.historyRepository,
                settingsRepository = container.settingsRepository,
                aiService = container.aiService,
                imageService = container.imageGenerationService,
                generatedImageRepository = container.generatedImageRepository,
                localModelManager = container.localModelManager
            )
        }
    )

    val recentTools by container.historyRepository.recentTools.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val recentGeneratedImages by container.generatedImageRepository.recentImages.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val pinnedToolEntities by container.pinnedToolsRepository.pinnedTools.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val installedLocalModels by container.localModelManager.installedModels.collectAsStateWithLifecycle()
    val pinnedToolIds = remember(pinnedToolEntities) {
        pinnedToolEntities.map { it.toolId }.toSet()
    }

    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var autoWhatsNewTriggered by remember { mutableStateOf(false) }

    LaunchedEffect(settings.lastSeenVersionCode) {
        if (!autoWhatsNewTriggered && settings.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
            autoWhatsNewTriggered = true
            showWhatsNewSheet = true
        }
    }

    val navTabs = listOf(
        NavTabItem(AppRoutes.TAB_HOME, copy.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        NavTabItem(AppRoutes.TAB_TOOLS, copy.navTools, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_tools"),
        NavTabItem(
            route = AppRoutes.TAB_CHAT,
            label = copy.navChat,
            selectedIcon = Icons.Rounded.Sms,
            unselectedIcon = Icons.Outlined.Sms,
            testTag = "nav_chat",
            customIconRes = R.drawable.ic_nav_ai_chat
        ),
        NavTabItem(AppRoutes.TAB_HISTORY, copy.navHistory, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
        NavTabItem(AppRoutes.TAB_SETTINGS, copy.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.TAB_HOME
    val topLevelRoutes = remember { navTabs.map { it.route }.toSet() }
    val showTopLevelNav = currentRoute in topLevelRoutes

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openTool(tool: ToolItem) {
        scope.launch { container.historyRepository.recordRecentTool(tool.id) }
        if (tool.route == AppRoutes.TAB_CHAT) {
            navigateToTab(AppRoutes.TAB_CHAT)
        } else {
            navController.navigate(tool.route)
        }
    }

    fun sendToAiChat(prompt: String) {
        chatViewModel.prefillPrompt(prompt)
        navigateToTab(AppRoutes.TAB_CHAT)
    }

    fun saveQuickPrivateNote(title: String, content: String, tag: String) {
        scope.launch {
            container.vaultRepository.saveNote(title = title, content = content, tag = tag)
        }
    }

    fun togglePinnedTool(toolId: String) {
        scope.launch {
            container.pinnedToolsRepository.togglePin(toolId)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (useNavigationRail && showTopLevelNav) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    navTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                if (tab.customIconRes != null) {
                                    Image(
                                        painter = painterResource(id = tab.customIconRes),
                                        contentDescription = tab.label,
                                        contentScale = ContentScale.Fit,
                                        alpha = if (selected) 1f else 0.72f,
                                        modifier = Modifier.size(width = 28.dp, height = 20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = {
                                Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                bottomBar = {
                    if (!useNavigationRail && showTopLevelNav) {
                        androidx.compose.foundation.layout.Column {
                            androidx.compose.material3.HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outline
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            if (tab.customIconRes != null) {
                                                Image(
                                                    painter = painterResource(id = tab.customIconRes),
                                                    contentDescription = tab.label,
                                                    contentScale = ContentScale.Fit,
                                                    alpha = if (selected) 1f else 0.72f,
                                                    modifier = Modifier.size(width = 28.dp, height = 20.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.TAB_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    composable(AppRoutes.TAB_HOME) {
                        HomeScreen(
                            settings = settings,
                            recentTools = recentTools,
                            recentGeneratedImages = recentGeneratedImages,
                            pinnedToolIds = pinnedToolIds,
                            onTogglePin = ::togglePinnedTool,
                            onOpenTool = ::openTool,
                            onOpenChat = { navigateToTab(AppRoutes.TAB_CHAT) },
                            onOpenToolsHub = { navigateToTab(AppRoutes.TAB_TOOLS) },
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) },
                            onOpenGallery = { navController.navigate(AppRoutes.AI_IMAGE_GALLERY) },
                            onOpenThumbnailStudio = { navController.navigate(AppRoutes.OFFLINE_THUMBNAIL) },
                            onOpenBackup = { navController.navigate(AppRoutes.LOCAL_BACKUP) },
                            localModelCount = installedLocalModels.size,
                            onOpenLocalModels = { navController.navigate(AppRoutes.LOCAL_MODELS) },
                            onOpenWhatsNew = { showWhatsNewSheet = true },
                            onToggleLanguage = {
                                val next = if (settings.uiLanguage == com.example.core.UiLanguage.ENGLISH) {
                                    com.example.core.UiLanguage.TELUGU
                                } else {
                                    com.example.core.UiLanguage.ENGLISH
                                }
                                scope.launch { container.settingsRepository.setUiLanguage(next) }
                            }
                        )
                    }

                    composable(AppRoutes.TAB_TOOLS) {
                        AiToolsHubScreen(
                            language = settings.uiLanguage,
                            onOpenTool = ::openTool,
                            pinnedToolIds = pinnedToolIds,
                            onTogglePin = ::togglePinnedTool
                        )
                    }

                    composable(AppRoutes.TAB_CHAT) {
                        AiChatScreen(
                            viewModel = chatViewModel,
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) },
                            onNavigateBack = { navigateToTab(AppRoutes.TAB_HOME) },
                            vaultRepository = container.vaultRepository,
                            generatedImageRepository = container.generatedImageRepository,
                            backupEngine = container.localBackupEngine,
                            localModelManager = container.localModelManager,
                            settingsRepository = container.settingsRepository,
                            onOpenWhatsNew = { showWhatsNewSheet = true },
                            onSaveToNotes = ::saveQuickPrivateNote
                        )
                    }

                    composable(AppRoutes.TAB_HISTORY) {
                        HistoryScreen(
                            historyRepository = container.historyRepository,
                            chatRepository = container.chatRepository,
                            onOpenConversation = { convId ->
                                chatViewModel.selectConversation(convId)
                                navigateToTab(AppRoutes.TAB_CHAT)
                            }
                        )
                    }

                    composable(AppRoutes.TAB_SETTINGS) {
                        SettingsScreen(
                            settingsRepository = container.settingsRepository,
                            aiService = container.aiService,
                            imageService = container.imageGenerationService,
                            chatRepository = container.chatRepository,
                            historyRepository = container.historyRepository,
                            onOpenBackup = { navController.navigate(AppRoutes.LOCAL_BACKUP) },
                            onOpenLocalModels = { navController.navigate(AppRoutes.LOCAL_MODELS) },
                            onOpenWhatsNew = { showWhatsNewSheet = true }
                        )
                    }

                    composable(
                        route = AppRoutes.TEXT_TOOL,
                        arguments = listOf(navArgument("toolId") { type = NavType.StringType })
                    ) { entry ->
                        val toolId = entry.arguments?.getString("toolId").orEmpty()
                        val toolType = ToolCatalog.findTextTool(toolId)
                        TextAiToolScreen(
                            toolType = toolType,
                            settings = settings,
                            aiService = container.aiService,
                            historyRepository = container.historyRepository,
                            handoffBus = container.handoffBus,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) },
                            onSaveToNotes = ::saveQuickPrivateNote
                        )
                    }

                    composable(AppRoutes.AI_IMAGE_GEN) {
                        AiImageGenScreen(
                            settings = settings,
                            imageService = container.imageGenerationService,
                            historyRepository = container.historyRepository,
                            generatedImageRepository = container.generatedImageRepository,
                            handoffBus = container.handoffBus,
                            onSelectImageModel = { model ->
                                scope.launch { container.settingsRepository.saveSelectedImageModel(model) }
                            },
                            onNavigateBack = { navController.popBackStack() },
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) },
                            onOpenGallery = { navController.navigate(AppRoutes.AI_IMAGE_GALLERY) },
                            onOpenInThumbnail = { filePath, prompt ->
                                container.handoffBus.setThumbnailPrefill(
                                    headline = prompt.take(42),
                                    sourceImagePath = filePath
                                )
                                navController.navigate(AppRoutes.OFFLINE_THUMBNAIL)
                            }
                        )
                    }

                    composable(AppRoutes.AI_IMAGE_GALLERY) {
                        AiImageGalleryScreen(
                            generatedImageRepository = container.generatedImageRepository,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenGenerator = { navController.navigate(AppRoutes.AI_IMAGE_GEN) },
                            onRePrompt = { prompt, style, ratio ->
                                container.handoffBus.setImageGenPrefill(
                                    prompt = prompt,
                                    style = style,
                                    aspectRatio = ratio
                                )
                                navController.navigate(AppRoutes.AI_IMAGE_GEN)
                            },
                            onOpenInThumbnail = { filePath, prompt ->
                                container.handoffBus.setThumbnailPrefill(
                                    headline = prompt.take(42),
                                    sourceImagePath = filePath
                                )
                                navController.navigate(AppRoutes.OFFLINE_THUMBNAIL)
                            },
                            onOpenInWatermark = { filePath ->
                                container.handoffBus.setWatermarkPrefill(filePath)
                                navController.navigate(AppRoutes.OFFLINE_WATERMARK)
                            }
                        )
                    }

                    composable(AppRoutes.AI_BG_REMOVER) {
                        AiBgRemoverScreen(
                            settings = settings,
                            bgRemovalService = container.backgroundRemovalService,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) }
                        )
                    }

                    composable(
                        route = AppRoutes.OFFLINE_IMAGE,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        OfflineImageToolsScreen(
                            initialTab = tab,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.OFFLINE_AUDIO,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        OfflineAudioToolsScreen(
                            initialTab = tab,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.OFFLINE_PDF,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        OfflinePdfToolsScreen(
                            initialTab = tab,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.OFFLINE_QR,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        QrToolsScreen(
                            initialTab = tab,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.OFFLINE_CONSOLE) {
                        LocalCommandConsoleScreen(
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.OFFLINE_OCR) {
                        OfflineOcrScreen(
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() },
                            onSaveToNotes = ::saveQuickPrivateNote,
                            onSendToChat = ::sendToAiChat
                        )
                    }

                    composable(AppRoutes.OFFLINE_VOICE) {
                        VoiceStudioScreen(
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() },
                            onSaveToNotes = ::saveQuickPrivateNote,
                            onSendToChat = ::sendToAiChat
                        )
                    }

                    composable(AppRoutes.OFFLINE_WATERMARK) {
                        OfflineImageWatermarkScreen(
                            historyRepository = container.historyRepository,
                            handoffBus = container.handoffBus,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.OFFLINE_THUMBNAIL) {
                        ThumbnailStudioScreen(
                            generatedImageRepository = container.generatedImageRepository,
                            historyRepository = container.historyRepository,
                            handoffBus = container.handoffBus,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.LOCAL_BACKUP) {
                        LocalBackupScreen(
                            backupEngine = container.localBackupEngine,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.LOCAL_VAULT,
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val tab = entry.arguments?.getInt("tab") ?: 0
                        PrivateVaultScreen(
                            initialTab = tab,
                            vaultRepository = container.vaultRepository,
                            historyRepository = container.historyRepository,
                            onNavigateBack = { navController.popBackStack() },
                            onSendToChat = ::sendToAiChat,
                            onOpenBackup = { navController.navigate(AppRoutes.LOCAL_BACKUP) }
                        )
                    }
                    composable(AppRoutes.LOCAL_MODELS) {
                        LocalModelsScreen(
                            localModelManager = container.localModelManager,
                            settingsRepository = container.settingsRepository,
                            settings = settings,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenChat = { navigateToTab(AppRoutes.TAB_CHAT) }
                        )
                    }
                }
            }
        }
    }

    if (showWhatsNewSheet) {
        WhatsNewSheet(
            onTryLocalModels = {
                showWhatsNewSheet = false
                scope.launch { container.settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
                navController.navigate(AppRoutes.LOCAL_MODELS)
            },
            onDismiss = {
                showWhatsNewSheet = false
                scope.launch { container.settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
            }
        )
    }
}
