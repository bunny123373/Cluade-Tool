package com.example.features.tools

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AiPromptBuilder
import com.example.core.FileShareHelper
import com.example.core.ToolHandoffBus
import com.example.core.UiLanguage
import com.example.data.HistoryRepository
import com.example.domain.AiStreamEvent
import com.example.domain.AppSettings
import com.example.domain.ChatPromptMessage
import com.example.domain.TextAiToolType
import com.example.network.XKiroAiService
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.CopyableSectionCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProviderSetupCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.components.parseStructuredSections
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun TextAiToolScreen(
    toolType: TextAiToolType,
    settings: AppSettings,
    aiService: XKiroAiService,
    historyRepository: HistoryRepository,
    handoffBus: ToolHandoffBus? = null,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveToNotes: ((title: String, content: String, tag: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTeluguUi = settings.uiLanguage == UiLanguage.TELUGU

    val fields = remember(toolType.id) { mutableStateMapOf<String, String>() }
    var outputText by remember(toolType.id) { mutableStateOf("") }
    var isGenerating by remember(toolType.id) { mutableStateOf(false) }
    var errorMessage by remember(toolType.id) { mutableStateOf<String?>(null) }
    var isConfigError by remember(toolType.id) { mutableStateOf(false) }
    var activeJob by remember(toolType.id) { mutableStateOf<Job?>(null) }

    LaunchedEffect(toolType.id) {
        historyRepository.recordRecentTool(toolType.id)
        when (toolType) {
            TextAiToolType.WRITING_ASSISTANT -> {
                fields.putIfAbsent("mode", "Telugu Content Writing")
                fields.putIfAbsent("tone", "Professional")
                fields.putIfAbsent("language", settings.defaultOutputLanguage.displayName)
            }
            TextAiToolType.YOUTUBE_SEO -> {
                fields.putIfAbsent("language", "Telugu + English")
                fields.putIfAbsent("category", "Tech & Tutorials")
            }
            TextAiToolType.THUMBNAIL_PROMPT -> {
                fields.putIfAbsent("style", "Cinematic Photorealistic")
                fields.putIfAbsent("aspectRatio", "16:9")
                fields.putIfAbsent("characterPlacement", "Right Side")
                fields.putIfAbsent("textPlacement", "Left Bold Title")
            }
            TextAiToolType.VIDEO_PROMPT -> {
                fields.putIfAbsent("format", "Google Flow / Veo-style")
                fields.putIfAbsent("scenes", "4")
                fields.putIfAbsent("mood", "Cinematic Realistic")
            }
            TextAiToolType.TELUGU_LYRICS -> {
                fields.putIfAbsent("genre", "Telugu Christian Devotional")
                fields.putIfAbsent("mood", "Worshipful & Uplifting")
                fields.putIfAbsent("duration", "3–4 minutes")
                fields.putIfAbsent("language", "Telugu (తెలుగు)")
            }
            TextAiToolType.AI_TRANSLATOR -> {
                fields.putIfAbsent("mode", "English to Telugu")
            }
            TextAiToolType.CAPTION_GENERATOR -> {
                fields.putIfAbsent("platform", "Instagram")
                fields.putIfAbsent("tone", "Engaging")
                fields.putIfAbsent("language", "Telugu + English")
            }
            TextAiToolType.CODE_ASSISTANT -> {
                fields.putIfAbsent("mode", "Explain Code")
                fields.putIfAbsent("stack", "Kotlin")
                fields.putIfAbsent("language", "English")
            }
            TextAiToolType.YOUTUBE_SCRIPT -> {
                fields.putIfAbsent("format", "YouTube Shorts (60s)")
                fields.putIfAbsent("tone", "Energetic & Clear")
                fields.putIfAbsent("language", "Telugu + English")
            }
            TextAiToolType.EMAIL_WHATSAPP -> {
                fields.putIfAbsent("channel", "Email")
                fields.putIfAbsent("goal", "Professional Follow-up")
                fields.putIfAbsent("tone", "Polite & Clear")
                fields.putIfAbsent("language", settings.defaultOutputLanguage.displayName)
            }
            TextAiToolType.RESUME_BUILDER -> {
                fields.putIfAbsent("mode", "ATS Resume Bullets")
                fields.putIfAbsent("role", "Software Engineer")
                fields.putIfAbsent("language", "English")
            }
            TextAiToolType.STUDY_NOTES_QUIZ -> {
                fields.putIfAbsent("mode", "Notes + Practice Quiz")
                fields.putIfAbsent("difficulty", "Intermediate")
                fields.putIfAbsent("language", "Telugu + English")
            }
            TextAiToolType.PROMPT_ENHANCER -> {
                fields.putIfAbsent("targetAi", "General AI Chat")
                fields.putIfAbsent("style", "Detailed & Structured")
                fields.putIfAbsent("language", "English")
            }
        }
        val prefill = handoffBus?.consumeTextToolPrefill(toolType.id)
        if (!prefill.isNullOrBlank()) {
            when (toolType) {
                TextAiToolType.YOUTUBE_SEO,
                TextAiToolType.YOUTUBE_SCRIPT,
                TextAiToolType.TELUGU_LYRICS,
                TextAiToolType.CAPTION_GENERATOR -> fields["topic"] = prefill
                TextAiToolType.THUMBNAIL_PROMPT -> fields["title"] = prefill
                TextAiToolType.VIDEO_PROMPT -> fields["concept"] = prefill
                else -> fields["input"] = prefill
            }
        }
    }

    fun primaryInputText(): String = when (toolType) {
        TextAiToolType.WRITING_ASSISTANT,
        TextAiToolType.AI_TRANSLATOR,
        TextAiToolType.CODE_ASSISTANT,
        TextAiToolType.EMAIL_WHATSAPP,
        TextAiToolType.RESUME_BUILDER,
        TextAiToolType.STUDY_NOTES_QUIZ,
        TextAiToolType.PROMPT_ENHANCER -> fields["input"].orEmpty()
        TextAiToolType.YOUTUBE_SEO,
        TextAiToolType.YOUTUBE_SCRIPT,
        TextAiToolType.TELUGU_LYRICS,
        TextAiToolType.CAPTION_GENERATOR -> fields["topic"].orEmpty()
        TextAiToolType.THUMBNAIL_PROMPT -> fields["title"].orEmpty().ifBlank { fields["topic"].orEmpty() }
        TextAiToolType.VIDEO_PROMPT -> fields["concept"].orEmpty()
    }

    fun triggerGenerate() {
        val mainInput = primaryInputText().trim()
        if (mainInput.isEmpty()) {
            errorMessage = "Please enter the required topic or source text first."
            isConfigError = false
            return
        }
        activeJob?.cancel()
        errorMessage = null
        isConfigError = false
        outputText = ""
        isGenerating = true

        val (sysPrompt, userPrompt) = AiPromptBuilder.buildToolPrompt(
            toolType = toolType,
            fields = fields.toMap(),
            defaultOutputLanguage = settings.defaultOutputLanguage
        )

        activeJob = scope.launch {
            val builder = StringBuilder()
            aiService.streamChatCompletion(
                config = settings.aiConfig,
                messages = listOf(
                    ChatPromptMessage("system", sysPrompt),
                    ChatPromptMessage("user", userPrompt)
                )
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        builder.append(event.text)
                        outputText = builder.toString()
                    }
                    is AiStreamEvent.Completed -> {
                        isGenerating = false
                        val finalOut = builder.toString().trim()
                        outputText = finalOut
                        if (finalOut.isNotEmpty()) {
                            historyRepository.recordHistory(
                                toolId = toolType.id,
                                category = toolType.historyType,
                                title = "${toolType.titleEn}: ${mainInput.take(42)}",
                                inputSummary = mainInput.take(140),
                                outputContent = finalOut
                            )
                        }
                    }
                    is AiStreamEvent.Error -> {
                        isGenerating = false
                        errorMessage = event.userMessage
                        isConfigError = event.isConfigIssue
                    }
                }
            }
            isGenerating = false
        }
    }

    val parsedSections = remember(outputText) {
        if (outputText.isBlank()) emptyList() else parseStructuredSections(outputText)
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = if (isTeluguUi) toolType.titleTe else toolType.titleEn,
                subtitle = if (settings.aiConfig.modelId.isNotBlank()) {
                    "Model: ${settings.aiConfig.modelId}"
                } else {
                    "Powered by configured xKiro API"
                },
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("text_tool_screen_${toolType.id}"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!settings.aiConfig.isConfigured) {
                item {
                    ProviderSetupCard(
                        title = "xKiro API Not Configured",
                        message = "Add your xKiro API Base URL, API Key, and Model ID in Settings to run ${toolType.titleEn}.",
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            if (toolType == TextAiToolType.VIDEO_PROMPT) {
                item {
                    SaasCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Generates production-ready prompts & character consistency sheets for Google Flow, Veo-style, and AI video generators (does not render video files).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (toolType == TextAiToolType.TELUGU_LYRICS) {
                item {
                    SaasCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Supports Telugu Christian devotional songs and general songwriting. Always verify any biblical verse references against Scripture.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Tool-Specific Form Card
            item {
                SaasCard {
                    ToolInputForm(
                        toolType = toolType,
                        fields = fields
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isGenerating) {
                            Button(
                                onClick = {
                                    activeJob?.cancel()
                                    isGenerating = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tool_stop_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Stop Generation")
                            }
                        } else {
                            Button(
                                onClick = { triggerGenerate() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tool_generate_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate with AI")
                            }
                        }
                    }
                }
            }

            if (isGenerating && outputText.isBlank()) {
                item {
                    SaasCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp)
                            Text(
                                text = "Generating ${toolType.titleEn} output…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorBanner(
                        message = errorMessage.orEmpty(),
                        onRetry = { triggerGenerate() },
                        onOpenSettings = if (isConfigError) onOpenSettings else null
                    )
                }
            }

            if (parsedSections.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                FileShareHelper.copyToClipboard(context, toolType.titleEn, outputText)
                                Toast.makeText(context, "Full output copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_copy_all_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy All")
                        }
                        OutlinedButton(
                            onClick = {
                                FileShareHelper.shareText(context, toolType.titleEn, outputText)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_share_all_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                        if (onSaveToNotes != null) {
                            OutlinedButton(
                                onClick = {
                                    onSaveToNotes(
                                        "${toolType.titleEn}: ${primaryInputText().take(30)}",
                                        outputText,
                                        toolType.historyType
                                    )
                                    Toast.makeText(context, "Saved to Private Notes", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tool_save_note_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Save Note")
                            }
                        }
                    }
                }

                items(parsedSections, key = { it.heading }) { section ->
                    CopyableSectionCard(
                        heading = section.heading,
                        body = section.body,
                        onCopy = {
                            FileShareHelper.copyToClipboard(context, section.heading, section.body)
                            Toast.makeText(context, "Copied ${section.heading}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolInputForm(
    toolType: TextAiToolType,
    fields: MutableMap<String, String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (toolType) {
            TextAiToolType.WRITING_ASSISTANT -> {
                Text("Writing Mode", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf(
                        "Telugu Content Writing",
                        "English Content Writing",
                        "Rewrite Text",
                        "Grammar Correction",
                        "Summarize",
                        "Expand Short Content",
                        "Generate Ideas"
                    ),
                    selected = fields["mode"].orEmpty(),
                    onSelected = { fields["mode"] = it }
                )
                Text("Tone", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Professional", "Friendly", "Storytelling", "Formal", "Simple"),
                    selected = fields["tone"].orEmpty(),
                    onSelected = { fields["tone"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Topic or Source Text (Telugu / English)") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.YOUTUBE_SEO -> {
                OutlinedTextField(
                    value = fields["topic"].orEmpty(),
                    onValueChange = { fields["topic"] = it },
                    label = { Text("Video Topic") },
                    placeholder = { Text("e.g., Best AI Tools for Telugu Creators 2026") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Video Language", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Telugu (తెలుగు)", "English", "Telugu + English"),
                    selected = fields["language"].orEmpty(),
                    onSelected = { fields["language"] = it }
                )
                OutlinedTextField(
                    value = fields["category"].orEmpty(),
                    onValueChange = { fields["category"] = it },
                    label = { Text("Video Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = fields["audience"].orEmpty(),
                    onValueChange = { fields["audience"] = it },
                    label = { Text("Target Audience") },
                    placeholder = { Text("e.g., Students, YouTubers, Developers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.THUMBNAIL_PROMPT -> {
                OutlinedTextField(
                    value = fields["title"].orEmpty(),
                    onValueChange = { fields["title"] = it },
                    label = { Text("Video Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = fields["topic"].orEmpty(),
                    onValueChange = { fields["topic"] = it },
                    label = { Text("Video Topic / Visual Concept") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("16:9", "9:16", "1:1"),
                    selected = fields["aspectRatio"].orEmpty(),
                    onSelected = { fields["aspectRatio"] = it }
                )
                Text("Thumbnail Style", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Cinematic Photorealistic", "Clean SaaS Minimal", "3D Illustration", "Dramatic Documentary", "Bold YouTube Creator"),
                    selected = fields["style"].orEmpty(),
                    onSelected = { fields["style"] = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fields["characterPlacement"].orEmpty(),
                        onValueChange = { fields["characterPlacement"] = it },
                        label = { Text("Character Placement") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = fields["textPlacement"].orEmpty(),
                        onValueChange = { fields["textPlacement"] = it },
                        label = { Text("Text Placement") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            TextAiToolType.VIDEO_PROMPT -> {
                OutlinedTextField(
                    value = fields["concept"].orEmpty(),
                    onValueChange = { fields["concept"] = it },
                    label = { Text("Video Story / Concept") },
                    placeholder = { Text("Describe character, setting, and story arc…") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Prompt Format", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Google Flow / Veo-style", "Cinematic Commercial", "3D Pixar-style Animation", "General Video AI"),
                    selected = fields["format"].orEmpty(),
                    onSelected = { fields["format"] = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fields["scenes"].orEmpty(),
                        onValueChange = { fields["scenes"] = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Scenes (1-10)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = fields["mood"].orEmpty(),
                        onValueChange = { fields["mood"] = it },
                        label = { Text("Mood / Tone") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            TextAiToolType.TELUGU_LYRICS -> {
                OutlinedTextField(
                    value = fields["topic"].orEmpty(),
                    onValueChange = { fields["topic"] = it },
                    label = { Text("Song Topic (పాట అంశం)") },
                    placeholder = { Text("e.g., దేవుని కృప మరియు ఆరాధన / Mother's love") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Genre", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf(
                        "Telugu Christian Devotional",
                        "Telugu Melody",
                        "Inspirational / Folk",
                        "Worship Anthem",
                        "Youth / Contemporary"
                    ),
                    selected = fields["genre"].orEmpty(),
                    onSelected = { fields["genre"] = it }
                )
                Text("Mood", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Worshipful & Uplifting", "Peaceful", "Joyful Praise", "Emotional", "Energetic"),
                    selected = fields["mood"].orEmpty(),
                    onSelected = { fields["mood"] = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fields["duration"].orEmpty(),
                        onValueChange = { fields["duration"] = it },
                        label = { Text("Duration") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = fields["language"].orEmpty(),
                        onValueChange = { fields["language"] = it },
                        label = { Text("Language") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                OutlinedTextField(
                    value = fields["bibleRef"].orEmpty(),
                    onValueChange = { fields["bibleRef"] = it },
                    label = { Text("Optional Theme / Reference Note") },
                    placeholder = { Text("Optional scripture theme to reflect on") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.AI_TRANSLATOR -> {
                Text("Translation Mode", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf(
                        "Telugu to English",
                        "English to Telugu",
                        "Text Rewriting",
                        "Simple Language Conversion",
                        "Meaning Explanation"
                    ),
                    selected = fields["mode"].orEmpty(),
                    onSelected = { fields["mode"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Enter Text to Translate or Explain") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.CAPTION_GENERATOR -> {
                Text("Platform", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("YouTube", "Instagram", "Facebook"),
                    selected = fields["platform"].orEmpty(),
                    onSelected = { fields["platform"] = it }
                )
                Text("Language", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Telugu + English", "Telugu (తెలుగు)", "English"),
                    selected = fields["language"].orEmpty(),
                    onSelected = { fields["language"] = it }
                )
                OutlinedTextField(
                    value = fields["topic"].orEmpty(),
                    onValueChange = { fields["topic"] = it },
                    label = { Text("Post / Video Topic") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = fields["tone"].orEmpty(),
                    onValueChange = { fields["tone"] = it },
                    label = { Text("Tone (e.g., Engaging, Inspiring, Crisp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.CODE_ASSISTANT -> {
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Explain Code", "Generate Code", "Debugging Suggestions", "Optimize & Refactor"),
                    selected = fields["mode"].orEmpty(),
                    onSelected = { fields["mode"] = it }
                )
                Text("Language / Stack", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Kotlin", "HTML/CSS/JavaScript", "Jetpack Compose", "SQL / Room"),
                    selected = fields["stack"].orEmpty(),
                    onSelected = { fields["stack"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Paste Code or Describe What to Build") },
                    minLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.YOUTUBE_SCRIPT -> {
                OutlinedTextField(
                    value = fields["topic"].orEmpty(),
                    onValueChange = { fields["topic"] = it },
                    label = { Text("Video or Short Topic") },
                    placeholder = { Text("e.g., 5 Offline Android Tricks You Should Know") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Format & Duration", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("YouTube Shorts (60s)", "Explainer (5 min)", "Tutorial (10 min)", "Story / Vlog"),
                    selected = fields["format"].orEmpty(),
                    onSelected = { fields["format"] = it }
                )
                Text("Script Language", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Telugu + English", "Telugu (తెలుగు)", "English", "Hinglish"),
                    selected = fields["language"].orEmpty(),
                    onSelected = { fields["language"] = it }
                )
                OutlinedTextField(
                    value = fields["audience"].orEmpty(),
                    onValueChange = { fields["audience"] = it },
                    label = { Text("Target Audience (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.EMAIL_WHATSAPP -> {
                Text("Channel", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Email", "WhatsApp", "LinkedIn DM"),
                    selected = fields["channel"].orEmpty(),
                    onSelected = { fields["channel"] = it }
                )
                Text("Purpose", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Professional Follow-up", "Client Proposal", "Leave / Apology", "Quick Reply", "Invitation"),
                    selected = fields["goal"].orEmpty(),
                    onSelected = { fields["goal"] = it }
                )
                Text("Tone", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Polite & Clear", "Formal", "Warm & Friendly", "Direct & Short"),
                    selected = fields["tone"].orEmpty(),
                    onSelected = { fields["tone"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Key Points or Message to Reply To") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.RESUME_BUILDER -> {
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("ATS Resume Bullets", "Full Cover Letter", "LinkedIn About", "Interview Elevator Pitch"),
                    selected = fields["mode"].orEmpty(),
                    onSelected = { fields["mode"] = it }
                )
                OutlinedTextField(
                    value = fields["role"].orEmpty(),
                    onValueChange = { fields["role"] = it },
                    label = { Text("Target Job Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Your Skills, Projects, Experience or Job Description") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.STUDY_NOTES_QUIZ -> {
                Text("Study Mode", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Notes + Practice Quiz", "Concise Cheat Sheet", "Flashcards Q&A", "Exam Important Questions"),
                    selected = fields["mode"].orEmpty(),
                    onSelected = { fields["mode"] = it }
                )
                Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Beginner", "Intermediate", "Advanced / Competitive"),
                    selected = fields["difficulty"].orEmpty(),
                    onSelected = { fields["difficulty"] = it }
                )
                Text("Language", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Telugu + English", "English", "Telugu (తెలుగు)"),
                    selected = fields["language"].orEmpty(),
                    onSelected = { fields["language"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Chapter Topic or Pasted Study Material") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            TextAiToolType.PROMPT_ENHANCER -> {
                Text("Target AI", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("General AI Chat", "Coding Assistant", "Image Generation", "Content & Marketing"),
                    selected = fields["targetAi"].orEmpty(),
                    onSelected = { fields["targetAi"] = it }
                )
                Text("Prompt Style", style = MaterialTheme.typography.labelLarge)
                ChipSelectorRow(
                    options = listOf("Detailed & Structured", "Concise Power Prompt", "Step-by-Step Expert", "Reusable Template"),
                    selected = fields["style"].orEmpty(),
                    onSelected = { fields["style"] = it }
                )
                OutlinedTextField(
                    value = fields["input"].orEmpty(),
                    onValueChange = { fields["input"] = it },
                    label = { Text("Enter Your Rough Idea or Draft Prompt") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_primary_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }
}
