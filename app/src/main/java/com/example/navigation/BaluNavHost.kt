package com.example.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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
import com.example.core.UiLanguage
import com.example.domain.AppSettings
import com.example.domain.ToolCatalog
import com.example.domain.ToolItem
import com.example.features.backup.LocalBackupScreen
import com.example.features.chat.AiChatScreen
import com.example.features.chat.AiChatViewModel
import com.example.features.gallery.AiImageGalleryScreen
import com.example.features.history.HistoryScreen
import com.example.features.home.HomeScreen
import com.example.features.memory.AiMemorySheet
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
import kotlinx.coroutines.flow.first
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
}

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
                aiMemoryRepository = container.aiMemoryRepository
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
    val aiMemories by chatViewModel.memories.collectAsStateWithLifecycle()
    val activeMemoryCount = remember(aiMemories) { aiMemories.count { it.isActive } }
    val chatConversations by chatViewModel.conversations.collectAsStateWithLifecycle()
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val pinnedToolIds = remember(pinnedToolEntities) {
        pinnedToolEntities.map { it.toolId }.toSet()
    }

    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var showAiMemorySheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val persistedSettings = container.settingsRepository.settings.first()
        if (persistedSettings.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
            container.settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
            showWhatsNewSheet = true
        }
    }

    val sidebarNavItems = listOf(
        SidebarNavItem(AppRoutes.TAB_HOME, copy.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        SidebarNavItem(
            route = AppRoutes.TAB_CHAT,
            label = copy.navChat,
            selectedIcon = Icons.Rounded.Sms,
            unselectedIcon = Icons.Outlined.Sms,
            testTag = "nav_chat",
            customIconRes = R.drawable.ic_nav_ai_chat
        ),
        SidebarNavItem(AppRoutes.TAB_TOOLS, copy.navTools, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_tools"),
        SidebarNavItem(AppRoutes.TAB_HISTORY, copy.navHistory, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
        SidebarNavItem(AppRoutes.TAB_SETTINGS, copy.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.TAB_HOME
    val topLevelRoutes = remember { sidebarNavItems.map { it.route }.toSet() }
    val showTopLevelNav = currentRoute in topLevelRoutes

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerExpandSpring = remember {
        spring<Float>(
            dampingRatio = 0.80f,
            stiffness = 340f
        )
    }
    val drawerCollapseSpring = remember {
        spring<Float>(
            dampingRatio = 0.92f,
            stiffness = 460f
        )
    }

    @Suppress("DEPRECATION")
    suspend fun expandSidebarWithSpring() {
        drawerState.animateTo(DrawerValue.Open, drawerExpandSpring)
    }

    @Suppress("DEPRECATION")
    suspend fun collapseSidebarWithSpring() {
        drawerState.animateTo(DrawerValue.Closed, drawerCollapseSpring)
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { collapseSidebarWithSpring() }
    }

    // Ensure modal drawer closes cleanly with spring collapse whenever navigating into a nested sub-screen
    LaunchedEffect(showTopLevelNav) {
        if (!showTopLevelNav && drawerState.isOpen) {
            collapseSidebarWithSpring()
        }
    }

    fun navigateToTab(route: String) {
        if (currentRoute == route) return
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

    fun toggleLanguage() {
        val next = if (settings.uiLanguage == UiLanguage.ENGLISH) {
            UiLanguage.TELUGU
        } else {
            UiLanguage.ENGLISH
        }
        scope.launch { container.settingsRepository.setUiLanguage(next) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val usePermanentSidebar = maxWidth >= 840.dp
        val density = LocalDensity.current
        val sidebarWidthPx = with(density) { CLAUDE_SIDEBAR_WIDTH.toPx() }
        val mainShiftPx = with(density) { 10.dp.toPx() }

        val rawDrawerOpenFraction by remember(usePermanentSidebar, sidebarWidthPx) {
            derivedStateOf {
                if (usePermanentSidebar) {
                    1f
                } else {
                    val offset = drawerState.currentOffset
                    if (offset.isNaN() || sidebarWidthPx <= 0f) {
                        if (drawerState.targetValue == DrawerValue.Open) 1f else 0f
                    } else {
                        ((offset + sidebarWidthPx) / sidebarWidthPx).coerceIn(0f, 1f)
                    }
                }
            }
        }
        val drawerOpenFraction by animateFloatAsState(
            targetValue = rawDrawerOpenFraction,
            animationSpec = if (drawerState.targetValue == DrawerValue.Open) {
                spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            } else {
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            },
            label = "claude_sidebar_spring_progress"
        )

        val closeSidebarIfModal: () -> Unit = {
            if (!usePermanentSidebar && drawerState.isOpen) {
                scope.launch { collapseSidebarWithSpring() }
            }
        }
        val openSidebarAction: (() -> Unit)? = if (usePermanentSidebar) {
            null
        } else {
            { scope.launch { expandSidebarWithSpring() } }
        }

        val sidebarContent: @Composable () -> Unit = {
            ClaudeCodeSidebarContent(
                currentRoute = currentRoute,
                navItems = sidebarNavItems,
                recentConversations = chatConversations,
                activeConversationId = chatUiState.activeConversationId,
                memoryCount = activeMemoryCount,
                darkTheme = settings.darkTheme,
                uiLanguage = settings.uiLanguage,
                showCloseButton = !usePermanentSidebar,
                drawerOpenFraction = drawerOpenFraction,
                onClose = closeSidebarIfModal,
                onNewChat = {
                    chatViewModel.startNewConversation()
                    navigateToTab(AppRoutes.TAB_CHAT)
                    closeSidebarIfModal()
                },
                onSelectNavRoute = { route ->
                    navigateToTab(route)
                    closeSidebarIfModal()
                },
                onOpenMemory = {
                    showAiMemorySheet = true
                    closeSidebarIfModal()
                },
                onSelectConversation = { convId ->
                    chatViewModel.selectConversation(convId)
                    navigateToTab(AppRoutes.TAB_CHAT)
                    closeSidebarIfModal()
                },
                onToggleTheme = {
                    scope.launch { container.settingsRepository.setDarkTheme(!settings.darkTheme) }
                },
                onToggleLanguage = ::toggleLanguage,
                onOpenWhatsNew = {
                    showWhatsNewSheet = true
                    closeSidebarIfModal()
                }
            )
        }

        val mainContent: @Composable () -> Unit = {
            val parallaxModifier = if (usePermanentSidebar) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val progress = drawerOpenFraction.coerceIn(0f, 1.06f)
                        val scale = (1f - (0.018f * progress)).coerceIn(0.96f, 1f)
                        scaleX = scale
                        scaleY = scale
                        translationX = mainShiftPx * progress
                        if (progress > 0.01f) {
                            shape = RoundedCornerShape((16f * progress.coerceIn(0f, 1f)).dp)
                            clip = true
                        }
                    }
            }

            Scaffold(
                modifier = parallaxModifier,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.TAB_HOME,
                    enterTransition = {
                        val toTopLevel = targetState.destination.route in topLevelRoutes
                        val fromTopLevel = initialState.destination.route in topLevelRoutes
                        if (toTopLevel && fromTopLevel) {
                            fadeIn(
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                            ) + slideInVertically(
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                initialOffsetY = { it / 48 }
                            )
                        } else {
                            slideInHorizontally(
                                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                initialOffsetX = { it / 14 }
                            ) + fadeIn(
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                            )
                        }
                    },
                    exitTransition = {
                        val toTopLevel = targetState.destination.route in topLevelRoutes
                        val fromTopLevel = initialState.destination.route in topLevelRoutes
                        if (toTopLevel && fromTopLevel) {
                            fadeOut(
                                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                            )
                        } else {
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                targetOffsetX = { -it / 24 }
                            ) + fadeOut(
                                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                            )
                        }
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            initialOffsetX = { -it / 24 }
                        ) + fadeIn(
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                        )
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                            targetOffsetX = { it / 14 }
                        ) + fadeOut(
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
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
                            memoryCount = activeMemoryCount,
                            onOpenMemory = { showAiMemorySheet = true },
                            onOpenWhatsNew = { showWhatsNewSheet = true },
                            onToggleLanguage = ::toggleLanguage,
                            onOpenSidebar = openSidebarAction
                        )
                    }

                    composable(AppRoutes.TAB_TOOLS) {
                        AiToolsHubScreen(
                            language = settings.uiLanguage,
                            onOpenTool = ::openTool,
                            pinnedToolIds = pinnedToolIds,
                            onTogglePin = ::togglePinnedTool,
                            onOpenSidebar = openSidebarAction
                        )
                    }

                    composable(AppRoutes.TAB_CHAT) {
                        AiChatScreen(
                            viewModel = chatViewModel,
                            onOpenSettings = { navigateToTab(AppRoutes.TAB_SETTINGS) },
                            onNavigateBack = { navigateToTab(AppRoutes.TAB_HOME) },
                            onOpenSidebar = openSidebarAction,
                            vaultRepository = container.vaultRepository,
                            generatedImageRepository = container.generatedImageRepository,
                            backupEngine = container.localBackupEngine,
                            settingsRepository = container.settingsRepository,
                            onOpenMemory = { showAiMemorySheet = true },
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
                            },
                            onOpenSidebar = openSidebarAction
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
                            memoryCount = activeMemoryCount,
                            onOpenMemory = { showAiMemorySheet = true },
                            onOpenWhatsNew = { showWhatsNewSheet = true },
                            onOpenSidebar = openSidebarAction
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
                }
            }
        }

        if (usePermanentSidebar) {
            PermanentNavigationDrawer(
                drawerContent = sidebarContent,
                content = mainContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = showTopLevelNav,
                scrimColor = MaterialTheme.colorScheme.scrim.copy(
                    alpha = if (settings.darkTheme) 0.56f else 0.22f
                ),
                drawerContent = sidebarContent,
                content = mainContent
            )
        }
    }

    if (showAiMemorySheet) {
        AiMemorySheet(
            memories = aiMemories,
            memoryEnabled = settings.aiMemoryEnabled,
            onToggleMemoryEnabled = { enabled ->
                scope.launch { container.settingsRepository.setAiMemoryEnabled(enabled) }
            },
            onAddMemory = { content, category -> chatViewModel.addMemory(content, category) },
            onTogglePinned = { id, pinned -> chatViewModel.toggleMemoryPinned(id, pinned) },
            onToggleActive = { id, active -> chatViewModel.toggleMemoryActive(id, active) },
            onDeleteMemory = { id -> chatViewModel.deleteMemory(id) },
            onClearAll = { chatViewModel.clearAllMemories() },
            onDismiss = { showAiMemorySheet = false }
        )
    }

    if (showWhatsNewSheet) {
        WhatsNewSheet(
            onOpenMemory = {
                showWhatsNewSheet = false
                scope.launch { container.settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
                showAiMemorySheet = true
            },
            onDismiss = {
                showWhatsNewSheet = false
                scope.launch { container.settingsRepository.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
            }
        )
    }
}
