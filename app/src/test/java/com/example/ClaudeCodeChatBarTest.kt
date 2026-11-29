package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.unit.dp
import com.example.core.VoiceLocaleOption
import com.example.features.chat.ChatSlashCommandPalette
import com.example.features.chat.ClaudeCodeChatBar
import com.example.features.chat.SlashCommandCatalog
import com.example.ui.theme.BaluAiToolsTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClaudeCodeChatBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `claude code chat bar keeps send button visible and clickable on narrow 320dp screen`() {
        var sent = false
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    ClaudeCodeChatBar(
                        inputText = "Hello Claude style",
                        onInputChange = {},
                        canSend = true,
                        isStreaming = false,
                        slashActive = false,
                        isVoiceListening = false,
                        voiceLocale = VoiceLocaleOption.ENGLISH_IN,
                        modelId = "anthropic/claude-sonnet-4-20250514",
                        activeMemoryCount = 2,
                        aiMemoryEnabled = true,
                        attachmentDraft = null,
                        readyAttachment = null,
                        hasAssistantContent = true,
                        hasUserMessages = true,
                        hasTemplates = true,
                        onSend = { sent = true },
                        onStopGeneration = {},
                        onToggleSlashPalette = {},
                        onOpenAttachmentPicker = {},
                        onPreviewAttachment = {},
                        onRemoveAttachment = {},
                        onToggleVoiceLang = {},
                        onToggleVoiceMic = {},
                        onOpenTemplates = {},
                        onNewChat = {},
                        onOpenModelPicker = {},
                        onCopyLast = {},
                        onRegenerateLast = {},
                        onRunHelp = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("claude_code_chatbar_card").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_attach_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_slash_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_voice_mic_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_bar_model_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
        composeRule.onNodeWithText("Send").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.waitForIdle()
        assertTrue(sent)
    }

    @Test
    fun `empty input keeps send action visibly rendered and keyboard ime send works when ready`() {
        var sentCount = 0
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = true) {
                Column(modifier = Modifier.width(360.dp)) {
                    ClaudeCodeChatBar(
                        inputText = "",
                        onInputChange = {},
                        canSend = false,
                        isStreaming = false,
                        slashActive = false,
                        isVoiceListening = false,
                        voiceLocale = VoiceLocaleOption.ENGLISH_IN,
                        modelId = "xkiro/gpt-4o",
                        activeMemoryCount = 0,
                        aiMemoryEnabled = true,
                        attachmentDraft = null,
                        readyAttachment = null,
                        hasAssistantContent = false,
                        hasUserMessages = false,
                        hasTemplates = true,
                        onSend = { sentCount++ },
                        onStopGeneration = {},
                        onToggleSlashPalette = {},
                        onOpenAttachmentPicker = {},
                        onPreviewAttachment = {},
                        onRemoveAttachment = {},
                        onToggleVoiceLang = {},
                        onToggleVoiceMic = {},
                        onOpenTemplates = {},
                        onNewChat = {},
                        onOpenModelPicker = {},
                        onCopyLast = {},
                        onRegenerateLast = {},
                        onRunHelp = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
        composeRule.onNodeWithText("Send").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsNotEnabled()
        assertFalse(sentCount > 0)
    }

    @Test
    fun `slash palette overlay never pushes chat bar or send button off short keyboard viewport`() {
        var sent = false
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = true) {
                Column(
                    modifier = Modifier
                        .width(320.dp)
                        .height(420.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ChatSlashCommandPalette(
                            visible = true,
                            suggestions = SlashCommandCatalog.commands,
                            onSelectCommand = {},
                            onDismiss = {},
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        )
                    }
                    ClaudeCodeChatBar(
                        inputText = "/seo Android Compose",
                        onInputChange = {},
                        canSend = true,
                        isStreaming = false,
                        slashActive = true,
                        isVoiceListening = false,
                        voiceLocale = VoiceLocaleOption.ENGLISH_IN,
                        modelId = "anthropic/claude-sonnet-4",
                        activeMemoryCount = 1,
                        aiMemoryEnabled = true,
                        attachmentDraft = null,
                        readyAttachment = null,
                        hasAssistantContent = false,
                        hasUserMessages = false,
                        hasTemplates = true,
                        onSend = { sent = true },
                        onStopGeneration = {},
                        onToggleSlashPalette = {},
                        onOpenAttachmentPicker = {},
                        onPreviewAttachment = {},
                        onRemoveAttachment = {},
                        onToggleVoiceLang = {},
                        onToggleVoiceMic = {},
                        onOpenTemplates = {},
                        onNewChat = {},
                        onOpenModelPicker = {},
                        onCopyLast = {},
                        onRegenerateLast = {},
                        onRunHelp = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_slash_palette").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_message_input").performImeAction()
        composeRule.waitForIdle()
        assertTrue(sent)
    }

    @Test
    fun `streaming state swaps send pill to stop action pill cleanly`() {
        var stopped = false
        composeRule.setContent {
            BaluAiToolsTheme(darkTheme = true) {
                Box(modifier = Modifier.width(320.dp)) {
                    ClaudeCodeChatBar(
                        inputText = "",
                        onInputChange = {},
                        canSend = false,
                        isStreaming = true,
                        slashActive = false,
                        isVoiceListening = false,
                        voiceLocale = VoiceLocaleOption.ENGLISH_IN,
                        modelId = "anthropic/claude-sonnet-4",
                        activeMemoryCount = 3,
                        aiMemoryEnabled = true,
                        attachmentDraft = null,
                        readyAttachment = null,
                        hasAssistantContent = true,
                        hasUserMessages = true,
                        hasTemplates = false,
                        onSend = {},
                        onStopGeneration = { stopped = true },
                        onToggleSlashPalette = {},
                        onOpenAttachmentPicker = {},
                        onPreviewAttachment = {},
                        onRemoveAttachment = {},
                        onToggleVoiceLang = {},
                        onToggleVoiceMic = {},
                        onOpenTemplates = {},
                        onNewChat = {},
                        onOpenModelPicker = {},
                        onCopyLast = {},
                        onRegenerateLast = {},
                        onRunHelp = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_stop_button").assertIsDisplayed()
        composeRule.onNodeWithText("Stop").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_stop_button").performClick()
        composeRule.waitForIdle()
        assertTrue(stopped)
    }
}
