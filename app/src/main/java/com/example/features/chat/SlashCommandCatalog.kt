package com.example.features.chat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ai.AiPromptBuilder
import com.example.core.OutputLanguage
import com.example.domain.TextAiToolType

enum class SlashExecutionKind {
    INLINE_OFFLINE_COMMAND,
    INLINE_AI_PROMPT,
    INLINE_IMAGE_GEN,
    INLINE_CHAT_UTILITY
}

data class SlashCommandSpec(
    val command: String,
    val aliases: List<String> = emptyList(),
    val title: String,
    val description: String,
    val usageHint: String,
    val kind: SlashExecutionKind,
    val requiresArgument: Boolean = false,
    val icon: ImageVector
)

sealed class ParsedSlashCommand {
    data class Matched(
        val spec: SlashCommandSpec,
        val argument: String
    ) : ParsedSlashCommand()

    data object NotASlashCommand : ParsedSlashCommand()
}

data class InlineChatMedia(
    val filePath: String,
    val title: String,
    val subtitle: String,
    val remainingText: String
)

/**
 * Encodes and parses inline media attachments inside local ChatMessageEntity content
 * without needing a Room schema migration.
 */
object ChatInlineMediaCodec {
    private const val PREFIX = "[[BALU_IMAGE:"
    private const val SUFFIX = "]]"

    fun encode(filePath: String, title: String, subtitle: String = ""): String {
        val safePath = filePath.replace("|", "").replace("]]", "")
        val safeTitle = title.replace("|", " ").replace("]]", "").trim()
        val safeSub = subtitle.replace("|", " ").replace("]]", "").trim()
        return "$PREFIX$safePath|$safeTitle|$safeSub$SUFFIX"
    }

    fun parse(content: String): InlineChatMedia? {
        val start = content.indexOf(PREFIX)
        if (start == -1) return null
        val end = content.indexOf(SUFFIX, startIndex = start + PREFIX.length)
        if (end == -1) return null
        val payload = content.substring(start + PREFIX.length, end)
        val parts = payload.split("|")
        val path = parts.getOrNull(0)?.trim().orEmpty()
        if (path.isEmpty()) return null
        val title = parts.getOrNull(1)?.trim().orEmpty()
        val subtitle = parts.getOrNull(2)?.trim().orEmpty()
        val before = content.substring(0, start)
        val after = content.substring(end + SUFFIX.length)
        val remaining = (before + after).trim()
        return InlineChatMedia(
            filePath = path,
            title = title,
            subtitle = subtitle,
            remainingText = remaining
        )
    }
}

/**
 * Complete 100% stay-in-chat slash command catalog.
 * Every command executes inline inside the AI Chat screen (streaming AI, SenseNova image gen,
 * offline CLI, or in-place modal sheets) without ever navigating away from chat.
 */
object SlashCommandCatalog {
    val commands: List<SlashCommandSpec> = listOf(
        SlashCommandSpec(
            command = "/remember",
            aliases = listOf("/save-memory"),
            title = "Save to AI Memory",
            description = "Store a fact or preference so AI remembers it in every chat",
            usageHint = "/remember My name is Balu and I prefer Telugu + Kotlin",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = true,
            icon = Icons.Outlined.Psychology
        ),
        SlashCommandSpec(
            command = "/memories",
            aliases = listOf("/memory", "/mem"),
            title = "AI Memory Vault",
            description = "View, pin, pause, or delete remembered user memories",
            usageHint = "/memories",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.Psychology
        ),
        SlashCommandSpec(
            command = "/forget",
            title = "Forget Memory",
            description = "Remove saved AI memories matching a keyword",
            usageHint = "/forget coffee",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = true,
            icon = Icons.Outlined.DeleteOutline
        ),
        SlashCommandSpec(
            command = "/image",
            aliases = listOf("/img", "/sensenova"),
            title = "AI Image (In-Chat)",
            description = "Generate SenseNova U1.5 Lite image right inside chat",
            usageHint = "/image 16:9 Sunrise over Charminar cinematic",
            kind = SlashExecutionKind.INLINE_IMAGE_GEN,
            requiresArgument = true,
            icon = Icons.Outlined.Brush
        ),
        SlashCommandSpec(
            command = "/seo",
            title = "YouTube SEO (In-Chat)",
            description = "Titles, description, tags & hashtags right in chat",
            usageHint = "/seo Best offline Android apps 2026",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.SmartDisplay
        ),
        SlashCommandSpec(
            command = "/lyrics",
            title = "Telugu Lyrics (In-Chat)",
            description = "Pallavi, Chorus & Charanam lyrics right in chat",
            usageHint = "/lyrics దేవుని కృప మరియు ఆరాధన",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.MusicNote
        ),
        SlashCommandSpec(
            command = "/script",
            aliases = listOf("/shorts"),
            title = "YouTube Script (In-Chat)",
            description = "Scroll-stop hook, spoken script & B-roll cues",
            usageHint = "/script Top 5 free AI tools in Telugu",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.Movie
        ),
        SlashCommandSpec(
            command = "/translate",
            aliases = listOf("/tr", "/telugu"),
            title = "Translate (Telugu ↔ EN)",
            description = "Instant bilingual translation right in chat",
            usageHint = "/translate Good morning, how are you?",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = false,
            icon = Icons.Outlined.Translate
        ),
        SlashCommandSpec(
            command = "/summarize",
            aliases = listOf("/sum"),
            title = "Summarize Key Points",
            description = "Condense text or attached PDF/photo into bullets",
            usageHint = "/summarize <paste text or attach PDF>",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = false,
            icon = Icons.Outlined.Summarize
        ),
        SlashCommandSpec(
            command = "/enhance",
            title = "Prompt Enhancer",
            description = "Upgrade rough ideas into a pro structured prompt",
            usageHint = "/enhance YouTube documentary about ISRO",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.AutoAwesome
        ),
        SlashCommandSpec(
            command = "/code",
            aliases = listOf("/kotlin"),
            title = "Code Assistant",
            description = "Write, fix, or explain Kotlin/Android/Web code",
            usageHint = "/code Compose debounced search bar in Kotlin",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.Code
        ),
        SlashCommandSpec(
            command = "/caption",
            title = "Social Captions",
            description = "Instagram/YouTube/LinkedIn captions & hashtags",
            usageHint = "/caption Launching my new Android app",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.Tag
        ),
        SlashCommandSpec(
            command = "/study",
            aliases = listOf("/quiz"),
            title = "Study Notes & Quiz",
            description = "Revision notes + 5 practice MCQs right in chat",
            usageHint = "/study Android Activity lifecycle",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.School
        ),
        SlashCommandSpec(
            command = "/email",
            aliases = listOf("/whatsapp"),
            title = "Email & WhatsApp Writer",
            description = "Draft clean professional emails or WhatsApp replies",
            usageHint = "/email Request 2 days leave politely",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.Email
        ),
        SlashCommandSpec(
            command = "/write",
            title = "Writing Assistant",
            description = "Draft articles, essays & stories in Telugu/EN",
            usageHint = "/write Benefits of offline-first mobile apps",
            kind = SlashExecutionKind.INLINE_AI_PROMPT,
            requiresArgument = true,
            icon = Icons.Outlined.EditNote
        ),
        SlashCommandSpec(
            command = "/calc",
            aliases = listOf("/math"),
            title = "Offline Calculator",
            description = "Evaluate math 100% offline right in chat",
            usageHint = "/calc (45 * 12) + sqrt(144)",
            kind = SlashExecutionKind.INLINE_OFFLINE_COMMAND,
            requiresArgument = true,
            icon = Icons.Outlined.Calculate
        ),
        SlashCommandSpec(
            command = "/cmd",
            aliases = listOf("/cli", "/local"),
            title = "Offline Local CLI",
            description = "Run uuid, hash, base64, unit, timestamp, json",
            usageHint = "/cmd uuid  or  /cmd unit 100 km mi",
            kind = SlashExecutionKind.INLINE_OFFLINE_COMMAND,
            requiresArgument = true,
            icon = Icons.Outlined.Terminal
        ),
        SlashCommandSpec(
            command = "/thumbnail",
            aliases = listOf("/thumb", "/collage"),
            title = "Thumbnail Studio Sheet",
            description = "Build 16:9 / 9:16 thumbnail & drop into chat",
            usageHint = "/thumbnail TOP 5 AI TOOLS",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.DashboardCustomize
        ),
        SlashCommandSpec(
            command = "/gallery",
            aliases = listOf("/images"),
            title = "AI Image Gallery Sheet",
            description = "Browse saved SenseNova images without leaving chat",
            usageHint = "/gallery",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.Collections
        ),
        SlashCommandSpec(
            command = "/ocr",
            aliases = listOf("/scan"),
            title = "Photo OCR (In-Chat)",
            description = "Pick a photo & post extracted text right in chat",
            usageHint = "/ocr",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.DocumentScanner
        ),
        SlashCommandSpec(
            command = "/watermark",
            title = "Watermark Photo (In-Chat)",
            description = "Pick a photo, watermark offline & post in chat",
            usageHint = "/watermark © Balu AI Tools",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.FilterVintage
        ),
        SlashCommandSpec(
            command = "/notes",
            title = "Private Notes (In-Chat)",
            description = "Save a quick note or open your vault right in chat",
            usageHint = "/notes Video idea: Telugu AI tools",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.Lock
        ),
        SlashCommandSpec(
            command = "/templates",
            title = "Prompt Templates Sheet",
            description = "Fill & run reusable {{variable}} prompts in chat",
            usageHint = "/templates",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.Bookmarks
        ),
        SlashCommandSpec(
            command = "/backup",
            aliases = listOf("/export"),
            title = "Backup & Export Sheet",
            description = "Export JSON or Markdown without leaving chat",
            usageHint = "/backup",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.Backup
        ),
        SlashCommandSpec(
            command = "/whatsnew",
            aliases = listOf("/update"),
            title = "What's New (v2.0.0)",
            description = "View the latest Balu AI Tools v2.0.0 updates right in chat",
            usageHint = "/whatsnew",
            kind = SlashExecutionKind.INLINE_CHAT_UTILITY,
            requiresArgument = false,
            icon = Icons.Outlined.NewReleases
        ),
        SlashCommandSpec(
            command = "/help",
            aliases = listOf("/?"),
            title = "Slash Command Help",
            description = "List all in-chat slash commands offline",
            usageHint = "/help",
            kind = SlashExecutionKind.INLINE_OFFLINE_COMMAND,
            requiresArgument = false,
            icon = Icons.Outlined.HelpOutline
        )
    )

    fun filterSuggestions(rawInput: String): List<SlashCommandSpec> {
        val trimmed = rawInput.trimStart()
        if (!trimmed.startsWith("/")) return emptyList()
        val firstToken = trimmed.substringBefore(" ").lowercase()
        if (firstToken == "/") return commands
        return commands.filter { spec ->
            spec.command.startsWith(firstToken) ||
                spec.aliases.any { it.startsWith(firstToken) } ||
                spec.title.lowercase().contains(firstToken.removePrefix("/"))
        }
    }

    fun parse(rawInput: String): ParsedSlashCommand {
        val trimmed = rawInput.trim()
        if (!trimmed.startsWith("/")) return ParsedSlashCommand.NotASlashCommand
        val spaceIdx = trimmed.indexOf(' ')
        val token = (if (spaceIdx == -1) trimmed else trimmed.substring(0, spaceIdx)).lowercase()
        val arg = if (spaceIdx == -1) "" else trimmed.substring(spaceIdx + 1).trim()

        val match = commands.firstOrNull { spec ->
            spec.command.equals(token, ignoreCase = true) ||
                spec.aliases.any { it.equals(token, ignoreCase = true) }
        } ?: return ParsedSlashCommand.NotASlashCommand

        return ParsedSlashCommand.Matched(spec = match, argument = arg)
    }

    /**
     * Parses optional leading aspect ratio (`16:9`, `9:16`, `1:1`) from `/image` arguments.
     */
    fun parseImagePromptAndRatio(argument: String): Pair<String, String> {
        val trimmed = argument.trim()
        val first = trimmed.substringBefore(" ")
        return when (first) {
            "16:9", "9:16", "1:1" -> trimmed.substringAfter(" ", "").trim() to first
            else -> trimmed to "1:1"
        }
    }

    fun buildHelpMarkdown(): String = buildString {
        appendLine("## In-Chat Slash Commands (Zero Jump)")
        appendLine("Every command runs directly inside this AI Chat screen:")
        appendLine()
        commands.forEach { spec ->
            appendLine("- **`${spec.command}`** — ${spec.description} _(e.g. `${spec.usageHint}`)_")
        }
    }

    fun buildInlineAiPrompt(spec: SlashCommandSpec, argument: String, hasAttachment: Boolean): String {
        return buildInlineAiPromptPair(spec, argument, hasAttachment, OutputLanguage.AUTO).second
    }

    fun buildInlineAiPromptPair(
        spec: SlashCommandSpec,
        argument: String,
        hasAttachment: Boolean,
        defaultOutputLanguage: OutputLanguage
    ): Pair<String?, String> {
        val cleaned = argument.trim()
        return when (spec.command) {
            "/seo" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.YOUTUBE_SEO,
                fields = mapOf("topic" to cleaned.ifBlank { "Attached content / topic" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/lyrics" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.TELUGU_LYRICS,
                fields = mapOf("topic" to cleaned.ifBlank { "Devotional theme" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/script" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.YOUTUBE_SCRIPT,
                fields = mapOf("topic" to cleaned.ifBlank { "Attached topic" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/enhance" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.PROMPT_ENHANCER,
                fields = mapOf("input" to cleaned.ifBlank { "Attached draft prompt" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/code" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.CODE_ASSISTANT,
                fields = mapOf("mode" to "Write / Explain Code", "input" to cleaned.ifBlank { "Attached code" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/caption" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.CAPTION_GENERATOR,
                fields = mapOf("topic" to cleaned.ifBlank { "Attached post" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/study" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.STUDY_NOTES_QUIZ,
                fields = mapOf("input" to cleaned.ifBlank { "Attached study material" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/email" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.EMAIL_WHATSAPP,
                fields = mapOf("input" to cleaned.ifBlank { "Attached message context" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/write" -> AiPromptBuilder.buildToolPrompt(
                toolType = TextAiToolType.WRITING_ASSISTANT,
                fields = mapOf("input" to cleaned.ifBlank { "Attached topic" }),
                defaultOutputLanguage = defaultOutputLanguage
            )
            "/translate" -> null to if (cleaned.isNotEmpty()) {
                "Translate the following text cleanly between Telugu and English (detect source language automatically, provide natural translation plus a brief meaning note):\n\n$cleaned"
            } else if (hasAttachment) {
                "Translate the attached document/photo text clearly into Telugu and English with key takeaways."
            } else {
                "Help me translate between Telugu and English. Ask me for the text."
            }
            "/summarize" -> null to if (cleaned.isNotEmpty()) {
                "Summarize the following into clear, structured bullet points and key takeaways:\n\n$cleaned"
            } else if (hasAttachment) {
                "Summarize the attached document/photo into concise bullet points, key facts, and action items."
            } else {
                "Summarize my upcoming text into crisp bullet points."
            }
            else -> null to cleaned
        }
    }
}
