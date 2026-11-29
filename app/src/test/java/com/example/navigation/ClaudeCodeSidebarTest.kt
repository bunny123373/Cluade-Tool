package com.example.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.core.UiLanguage
import com.example.database.ChatConversationEntity
import com.example.ui.theme.BaluAiToolsTheme
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ClaudeCodeSidebarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleNavItems = listOf(
        SidebarNavItem(AppRoutes.TAB_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        SidebarNavItem(AppRoutes.TAB_TOOLS, "Tools", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_tools"),
        SidebarNavItem(AppRoutes.TAB_SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    @Test
    fun `sidebar defaults to light mode and animates route and theme transitions cleanly`() {
        var currentRoute by mutableStateOf(AppRoutes.TAB_HOME)
        var darkTheme by mutableStateOf(false)
        var newChatClicked = false
        var memoryOpened = false
        var selectedConversationId: Long? = null

        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.height(800.dp)) {
                    ClaudeCodeSidebarContent(
                        currentRoute = currentRoute,
                        navItems = sampleNavItems,
                        recentConversations = listOf(
                            ChatConversationEntity(
                                id = 7L,
                                title = "Compose Sidebar Polish",
                                modelId = "claude-sonnet-4",
                                createdAt = 1L,
                                updatedAt = 2L
                            )
                        ),
                        activeConversationId = selectedConversationId,
                        memoryCount = 3,
                        darkTheme = darkTheme,
                        uiLanguage = UiLanguage.ENGLISH,
                        showCloseButton = true,
                        drawerOpenFraction = 1f,
                        onClose = {},
                        onNewChat = { newChatClicked = true },
                        onSelectNavRoute = { currentRoute = it },
                        onOpenMemory = { memoryOpened = true },
                        onSelectConversation = {
                            selectedConversationId = it
                            currentRoute = AppRoutes.TAB_CHAT
                        },
                        onToggleTheme = { darkTheme = !darkTheme },
                        onToggleLanguage = {},
                        onOpenWhatsNew = {}
                    )
                }
            }
        }

        // Verify Light Mode default indicator and primary controls
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("claude_code_sidebar").assertIsDisplayed()
        composeRule.onNodeWithText("Light").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_new_chat_button").assertIsDisplayed()

        // Navigate across sidebar states
        composeRule.onNodeWithTag("nav_tools").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppRoutes.TAB_TOOLS, currentRoute)

        composeRule.onNodeWithTag("sidebar_ai_memory").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(memoryOpened)

        // Open a recent conversation from sidebar
        composeRule.onNodeWithTag("sidebar_recent_chat_7").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(7L, selectedConversationId)
        assertEquals(AppRoutes.TAB_CHAT, currentRoute)

        // Toggle Light -> Dark -> Light smoothly
        composeRule.onNodeWithTag("sidebar_theme_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(darkTheme)
        composeRule.onNodeWithText("Dark").assertIsDisplayed()

        composeRule.onNodeWithTag("sidebar_theme_toggle").performClick()
        composeRule.waitForIdle()
        assertFalse(darkTheme)
        composeRule.onNodeWithText("Light").assertIsDisplayed()

        // Trigger New Chat button
        composeRule.onNodeWithTag("sidebar_new_chat_button").performClick()
        composeRule.waitForIdle()
        assertTrue(newChatClicked)
    }

    @Test
    fun `unified sidebar menu button handles clicks in light mode`() {
        var opened = false
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = false) {
                ClaudeSidebarMenuButton(
                    onClick = { opened = true },
                    isSurfaceHeader = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_sidebar_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(opened)
    }

    @Test
    fun `modal sidebar expands and collapses smoothly with spring physics in light mode`() {
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = false) {
                val drawerState = androidx.compose.material3.rememberDrawerState(
                    initialValue = androidx.compose.material3.DrawerValue.Closed
                )
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                androidx.compose.material3.ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ClaudeCodeSidebarContent(
                            currentRoute = AppRoutes.TAB_HOME,
                            navItems = sampleNavItems,
                            recentConversations = emptyList(),
                            activeConversationId = null,
                            memoryCount = 0,
                            darkTheme = false,
                            uiLanguage = UiLanguage.ENGLISH,
                            showCloseButton = true,
                            drawerOpenFraction = if (drawerState.isOpen) 1f else 0f,
                            onClose = {
                                scope.launch {
                                    @Suppress("DEPRECATION")
                                    drawerState.animateTo(
                                        androidx.compose.material3.DrawerValue.Closed,
                                        androidx.compose.animation.core.spring(dampingRatio = 0.92f, stiffness = 460f)
                                    )
                                }
                            },
                            onNewChat = {},
                            onSelectNavRoute = {},
                            onOpenMemory = {},
                            onSelectConversation = {},
                            onToggleTheme = {},
                            onToggleLanguage = {},
                            onOpenWhatsNew = {}
                        )
                    }
                ) {
                    ClaudeSidebarMenuButton(
                        onClick = {
                            scope.launch {
                                @Suppress("DEPRECATION")
                                drawerState.animateTo(
                                    androidx.compose.material3.DrawerValue.Open,
                                    androidx.compose.animation.core.spring(dampingRatio = 0.80f, stiffness = 340f)
                                )
                            }
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_sidebar_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sidebar_close_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_sidebar_button").assertIsDisplayed()
    }

    @Test
    fun `claude image preparing card and thinking indicator render cleanly in light mode`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.ClaudeImagePreparingCard(
                        prompt = "Sunrise over Charminar",
                        aspectRatio = "16:9",
                        modelId = "sensenova/sensenova-u1.5-lite",
                        statusText = "Synthesizing fine textures…"
                    )
                    com.example.ui.components.ClaudeThinkingIndicator(
                        statusText = null,
                        recalledMemoryCount = 2
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithTag("claude_image_preparing_card").assertIsDisplayed()
        composeRule.onNodeWithTag("claude_thinking_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Thinking • 2 memories active").assertIsDisplayed()
    }
}
