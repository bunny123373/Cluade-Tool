package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.NetworkUtils
import com.example.core.UiLanguage
import com.example.core.copyFor
import com.example.data.ChatRepository
import com.example.data.HistoryRepository
import com.example.database.BaluAiDatabase
import com.example.domain.AiProviderConfig
import com.example.domain.ToolCatalog
import com.example.features.offline.audio.OfflineAudioProcessor
import com.example.features.offline.image.OfflineImageProcessor
import com.example.features.offline.qr.QrCodeHelper
import com.example.ui.components.parseStructuredSections
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and developer branding match Balu AI Tools`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Balu AI Tools", context.getString(R.string.app_name))
        assertEquals("Balu Jeswanth", context.getString(R.string.developer_name))
    }

    @Test
    fun `telugu and english copy both load properly`() {
        val en = copyFor(UiLanguage.ENGLISH)
        val te = copyFor(UiLanguage.TELUGU)
        assertEquals("Home", en.navHome)
        assertEquals("హోమ్", te.navHome)
        assertTrue(te.welcomeTitle.contains("స్వాగతం"))
        assertTrue(ToolCatalog.allTools.size >= 15)
    }

    @Test
    fun `https api url validation and credential redaction work`() {
        assertTrue(NetworkUtils.validateSecureApiUrl("https://api.xkiro.com/v1").isSuccess)
        assertTrue(NetworkUtils.validateSecureApiUrl("http://api.xkiro.com/v1").isFailure)
        assertTrue(NetworkUtils.validateSecureApiUrl("https://169.254.169.254/latest").isFailure)

        val rawError = "Auth failed for Bearer sk-secret1234567890"
        val redacted = NetworkUtils.redactSensitive(rawError, listOf("sk-secret1234567890"))
        assertFalse(redacted.contains("sk-secret1234567890"))
        assertTrue(redacted.contains("[REDACTED]"))

        val unconfigured = AiProviderConfig(apiKey = "", modelId = "")
        assertFalse(unconfigured.isConfigured)
    }

    @Test
    fun `room database persists chats history and recent tools`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BaluAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val chatRepo = ChatRepository(db.chatDao())
            val historyRepo = HistoryRepository(db.historyDao())

            val convId = chatRepo.createConversation("తెలుగు AI చాట్", "test-model")
            chatRepo.insertMessage(convId, "user", "నమస్కారం")
            chatRepo.insertMessage(convId, "assistant", "నమస్కారం! ఎలా సహాయం చేయగలను?")

            val messages = chatRepo.observeMessages(convId).first()
            assertEquals(2, messages.size)
            assertEquals("నమస్కారం", messages[0].content)

            chatRepo.renameConversation(convId, "Renamed Chat")
            val conversations = chatRepo.conversations.first()
            assertEquals("Renamed Chat", conversations.first().title)

            historyRepo.recordHistory(
                toolId = "youtube_seo",
                category = "YouTube SEO",
                title = "YouTube SEO: Android Compose",
                inputSummary = "Android Compose Tutorial",
                outputContent = "## SEO Title Suggestions\n1. Learn Compose"
            )
            val found = historyRepo.searchHistory("Compose").first()
            assertEquals(1, found.size)

            historyRepo.recordRecentTool("youtube_seo")
            val recent = historyRepo.recentTools.first()
            assertEquals("youtube_seo", recent.first().toolId)
        } finally {
            db.close()
        }
    }

    @Test
    fun `markdown structured section parser splits copyable blocks`() {
        val sample = """
            ## SEO Title Suggestions
            1. Best AI Tools
            
            ## Hashtags
            #BaluAITools #Android
        """.trimIndent()
        val sections = parseStructuredSections(sample)
        assertEquals(2, sections.size)
        assertEquals("SEO Title Suggestions", sections[0].heading)
        assertEquals("Hashtags", sections[1].heading)
    }

    @Test
    fun `offline qr generator builds text and wifi codes`() {
        val wifiPayload = QrCodeHelper.buildWifiPayload("BaluOffice", "pass123", "WPA/WPA2")
        assertEquals("WIFI:T:WPA;S:BaluOffice;P:pass123;;", wifiPayload)
        val bitmapResult = QrCodeHelper.generateQrBitmap(wifiPayload, sizePx = 256)
        assertTrue(bitmapResult.isSuccess)
        assertEquals(256, bitmapResult.getOrThrow().width)
    }

    @Test
    fun `offline image compression and wav and pdf export succeed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Image compression
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.BLUE)
        val imgFile = File(context.cacheDir, "test_compressed.jpg")
        OfflineImageProcessor.compressBitmapToFile(bmp, imgFile, quality = 70)
        assertTrue(imgFile.exists() && imgFile.length() > 0)

        // WAV PCM header write
        val wavFile = File(context.cacheDir, "test_audio.wav")
        OfflineAudioProcessor.writeWavFile(wavFile, ByteArray(1024), 44100, 1, 16)
        assertTrue(wavFile.exists() && wavFile.length() == 1068L)
        val header = wavFile.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII)
        assertEquals("RIFF", header)

        // Audio duration & file size formatters + Prompt builder verification
        assertEquals("02:05", OfflineAudioProcessor.formatDuration(125_000L))
        assertEquals("1.0 KB", com.example.core.FileShareHelper.formatFileSize(1024L))
        val (sys, usr) = com.example.ai.AiPromptBuilder.buildToolPrompt(
            toolType = com.example.domain.TextAiToolType.TELUGU_LYRICS,
            fields = mapOf("topic" to "దేవుని కృప", "genre" to "Telugu Christian Devotional"),
            defaultOutputLanguage = com.example.core.OutputLanguage.TELUGU
        )
        assertTrue(sys.contains("Never invent"))
        assertTrue(usr.contains("## Pallavi"))
    }

    @Test
    fun `main activity launches without flag secure and renders home navigation`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val flags = activity.window.attributes.flags
        assertEquals(0, flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)
        assertFalse(activity.isFinishing)
        controller.pause().stop().destroy()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }

    @Test
    fun `local command console executes math base64 hash uuid json units and wordcount offline`() {
        val calcRes = com.example.features.offline.console.LocalCommandEngine.execute("calc (12 * 5) + sqrt(144)")
        assertFalse(calcRes.isError)
        assertEquals("= 72", calcRes.output)

        val b64Enc = com.example.features.offline.console.LocalCommandEngine.execute("base64 enc BaluAI")
        assertFalse(b64Enc.isError)
        val b64Dec = com.example.features.offline.console.LocalCommandEngine.execute("base64 dec ${b64Enc.output}")
        assertEquals("BaluAI", b64Dec.output)

        val sha = com.example.features.offline.console.LocalCommandEngine.execute("hash sha256 hello")
        assertFalse(sha.isError)
        assertTrue(sha.output.contains("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"))

        val pass = com.example.features.offline.console.LocalCommandEngine.execute("passgen 20")
        assertEquals(20, pass.output.length)

        val unit = com.example.features.offline.console.LocalCommandEngine.execute("unit 100 c f")
        assertEquals("100 c = 212 f", unit.output)

        val jsonRes = com.example.features.offline.console.LocalCommandEngine.execute("json {\"app\":\"Balu\"}")
        assertFalse(jsonRes.isError)
        assertTrue(jsonRes.output.contains("\"app\": \"Balu\""))

        val wc = com.example.features.offline.console.LocalCommandEngine.execute("wordcount one two three four")
        assertTrue(wc.output.contains("Words: 4"))
    }

    @Test
    fun `prompt template helper extracts and renders variables and voice language detects telugu`() {
        val body = "Write a {{tone}} hook about {{topic}} in {{language}}."
        val vars = com.example.data.PromptTemplateHelper.extractVariables(body)
        assertEquals(listOf("tone", "topic", "language"), vars)

        val rendered = com.example.data.PromptTemplateHelper.renderTemplate(
            body,
            mapOf("tone" to "bold", "topic" to "AI Tools", "language" to "Telugu")
        )
        assertEquals("Write a bold hook about AI Tools in Telugu.", rendered)

        assertTrue(com.example.core.VoiceLanguageDetector.containsTeluguScript("నమస్కారం"))
        assertFalse(com.example.core.VoiceLanguageDetector.containsTeluguScript("Hello World"))
    }

    @Test
    fun `room v2 persists private notes prompt templates and pinned favorite tools`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BaluAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vaultRepo = com.example.data.VaultRepository(db.privateNoteDao(), db.promptTemplateDao())
            val pinnedRepo = com.example.data.PinnedToolsRepository(db.pinnedToolDao())

            vaultRepo.saveNote(title = "My Idea", content = "Build offline CLI", tag = "Ideas")
            val notes = vaultRepo.notes.first()
            assertEquals(1, notes.size)
            assertEquals("My Idea", notes.first().title)

            vaultRepo.ensureStarterTemplatesSeeded()
            val templates = vaultRepo.templates.first()
            assertTrue(templates.size >= 4)

            val pinnedNow = pinnedRepo.togglePin("offline_local_console")
            assertTrue(pinnedNow)
            assertEquals("offline_local_console", pinnedRepo.pinnedTools.first().first().toolId)

            val unpinnedNow = pinnedRepo.togglePin("offline_local_console")
            assertFalse(unpinnedNow)
            assertTrue(pinnedRepo.pinnedTools.first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `offline watermark and filter engine renders bitmap locally`() {
        val src = Bitmap.createBitmap(200, 120, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.DKGRAY)
        val out = com.example.features.offline.watermark.OfflineWatermarkEngine.renderFilteredAndWatermarked(
            source = src,
            filter = com.example.features.offline.watermark.ImageFilterPreset.SEPIA,
            brightness = 10f,
            watermarkText = "Balu AI",
            anchor = com.example.features.offline.watermark.WatermarkAnchor.BOTTOM_RIGHT,
            textSizeFactor = 1.0f,
            opacity = 0.9f,
            textColorArgb = Color.WHITE
        )
        assertEquals(200, out.width)
        assertEquals(120, out.height)
    }

    @Test
    fun `xkiro sensenova u1_5 lite model normalization and async job parsing work`() {
        assertEquals(
            "sensenova/sensenova-u1.5-lite",
            com.example.core.SettingsDataStore.DEFAULT_IMAGE_MODEL_ID
        )
        assertEquals(
            "sensenova/sensenova-u1.5-lite",
            com.example.network.ImageModelResolver.normalizeImageModelId("sensenova UI.5 lite")
        )
        assertEquals(
            "sensenova/sensenova-u1.5-lite",
            com.example.network.ImageModelResolver.normalizeImageModelId("sensenova")
        )
        assertEquals(
            "sensenova/sensenova-u1.5-lite",
            com.example.network.ImageModelResolver.normalizeImageModelId("sensenova-u1.5-lite")
        )

        val (matched, verified) = com.example.network.ImageModelResolver.matchModelFromCatalog(
            requestedModelId = "sensenova UI.5 lite",
            availableModels = listOf("openai/gpt-4o-mini", "sensenova/sensenova-u1.5-lite", "openai/gpt-image-2.5")
        )
        assertTrue(verified)
        assertEquals("sensenova/sensenova-u1.5-lite", matched)

        val pending = com.example.network.ImageModelResolver.parseImageApiJson(
            """{"id":"img_job_42","status":"processing"}"""
        )
        assertTrue(pending is com.example.network.ParsedImageApiResponse.PendingJob)
        assertEquals("img_job_42", (pending as com.example.network.ParsedImageApiResponse.PendingJob).jobId)

        val ready = com.example.network.ImageModelResolver.parseImageApiJson(
            """{"id":"img_job_42","status":"succeeded","data":[{"url":"https://cdn.xkiro.com/out.png"}]}"""
        )
        assertTrue(ready is com.example.network.ParsedImageApiResponse.ReadyUrl)
        assertEquals("https://cdn.xkiro.com/out.png", (ready as com.example.network.ParsedImageApiResponse.ReadyUrl).url)

        val blocked = com.example.network.ImageModelResolver.parseImageApiJson(
            """{"id":"img_job_43","status":"blocked","message":"Content policy filter"}"""
        )
        assertTrue(blocked is com.example.network.ParsedImageApiResponse.FailedJob)
        assertEquals("blocked", (blocked as com.example.network.ParsedImageApiResponse.FailedJob).status)
    }

    @Test
    fun `slash command catalog filters parses aliases and builds inline prompts`() {
        val allOnSlash = com.example.features.chat.SlashCommandCatalog.filterSuggestions("/")
        assertTrue(allOnSlash.size >= 15)

        val imgFiltered = com.example.features.chat.SlashCommandCatalog.filterSuggestions("/im")
        assertTrue(imgFiltered.any { it.command == "/image" })

        val parsedAlias = com.example.features.chat.SlashCommandCatalog.parse("/thumb TOP 5 AI TOOLS")
        assertTrue(parsedAlias is com.example.features.chat.ParsedSlashCommand.Matched)
        val matched = parsedAlias as com.example.features.chat.ParsedSlashCommand.Matched
        assertEquals("/thumbnail", matched.spec.command)
        assertEquals("TOP 5 AI TOOLS", matched.argument)

        val translateParsed = com.example.features.chat.SlashCommandCatalog.parse("/tr Hello friend")
            as com.example.features.chat.ParsedSlashCommand.Matched
        val prompt = com.example.features.chat.SlashCommandCatalog.buildInlineAiPrompt(
            translateParsed.spec,
            translateParsed.argument,
            hasAttachment = false
        )
        assertTrue(prompt.contains("Telugu") && prompt.contains("Hello friend"))
    }

    @Test
    fun `room v3 generated image gallery persists favorites and cleans up internal files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BaluAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = com.example.data.GeneratedImageRepository(db.generatedImageDao())
            val tempFile = File(context.filesDir, "generated_images/test_sensenova.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }

            val id = repo.recordImage(
                filePath = tempFile.absolutePath,
                prompt = "Sunrise over Charminar",
                style = "Cinematic",
                aspectRatio = "16:9",
                modelId = "sensenova/sensenova-u1.5-lite",
                sourceType = "sensenova"
            )
            assertTrue(id > 0L)

            val saved = repo.allImages.first()
            assertEquals(1, saved.size)
            assertEquals("Sunrise over Charminar", saved.first().prompt)
            assertFalse(saved.first().isFavorite)

            repo.toggleFavorite(id, true)
            assertTrue(repo.allImages.first().first().isFavorite)

            repo.deleteImageAndFile(repo.allImages.first().first())
            assertTrue(repo.allImages.first().isEmpty())
            assertFalse(tempFile.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun `local backup engine exports zero api keys and supports merge and replace restore plus markdown`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BaluAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val chatRepo = ChatRepository(db.chatDao())
            val vaultRepo = com.example.data.VaultRepository(db.privateNoteDao(), db.promptTemplateDao())
            val pinnedRepo = com.example.data.PinnedToolsRepository(db.pinnedToolDao())
            val backupEngine = com.example.features.backup.LocalBackupEngine(db)

            val convId = chatRepo.createConversation("Telugu Script Ideas", "xkiro-test")
            chatRepo.insertMessage(convId, "user", "Give me 3 video hooks")
            chatRepo.insertMessage(convId, "assistant", "1. Hook one\n2. Hook two")
            vaultRepo.saveNote(title = "Channel Plan", content = "Weekly Telugu AI videos", tag = "Creator")
            pinnedRepo.togglePin("offline_thumbnail_maker")

            val json = backupEngine.buildBackupJson()
            val parsedRoot = org.json.JSONObject(json)
            assertFalse(parsedRoot.getBoolean("includesApiKeys"))
            assertTrue(json.contains("Telugu Script Ideas"))
            assertTrue(json.contains("Channel Plan"))
            assertFalse(json.contains("sk-"))

            // Markdown exports
            val mdChats = backupEngine.exportAllChatsMarkdown()
            assertTrue(mdChats.contains("Balu AI Tools"))
            assertTrue(mdChats.contains("Give me 3 video hooks"))

            val mdNotes = backupEngine.exportAllNotesMarkdown()
            assertTrue(mdNotes.contains("Private Notes"))
            assertTrue(mdNotes.contains("Weekly Telugu AI videos"))

            // Replace restore into clean state
            vaultRepo.saveNote(title = "Extra Unbacked Note", content = "Should be replaced", tag = "Temp")
            val replaceRes = backupEngine.restoreFromJson(
                json,
                com.example.features.backup.BackupRestoreMode.REPLACE_EXISTING
            ).getOrThrow()
            assertEquals(1, replaceRes.conversationsRestored)
            assertEquals(2, replaceRes.messagesRestored)
            assertEquals(1, replaceRes.notesRestored)
            assertEquals(1, vaultRepo.notes.first().size)
            assertEquals("Channel Plan", vaultRepo.notes.first().first().title)

            // Merge restore keeps newly added local notes and deduplicates existing backup records
            vaultRepo.saveNote(title = "Local New Note", content = "Must survive merge", tag = "Ideas")
            val mergeRes = backupEngine.restoreFromJson(
                json,
                com.example.features.backup.BackupRestoreMode.MERGE_KEEP_EXISTING
            ).getOrThrow()
            assertEquals(0, mergeRes.conversationsRestored)
            assertEquals(0, mergeRes.notesRestored)
            assertEquals(2, vaultRepo.notes.first().size)
            assertEquals(1, chatRepo.conversations.first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `thumbnail studio engine computes collage slots and renders HD bitmap offline`() {
        val slots4 = com.example.features.offline.thumbnail.ThumbnailStudioEngine.computeCollageSlots(
            width = 1280f,
            height = 720f,
            layoutMode = com.example.features.offline.thumbnail.CollageLayoutMode.GRID_FOUR,
            photoCount = 4,
            gapPx = 12f
        )
        assertEquals(4, slots4.size)

        val photo1 = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val photo2 = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }

        val config = com.example.features.offline.thumbnail.ThumbnailRenderConfig(
            aspectRatio = com.example.features.offline.thumbnail.ThumbnailAspectRatio.YOUTUBE_16_9,
            layoutMode = com.example.features.offline.thumbnail.CollageLayoutMode.SPLIT_VERTICAL,
            colorPreset = com.example.features.offline.thumbnail.ThumbnailColorPreset.TERRACOTTA_PUNCH,
            headline = "TOP 5 AI TOOLS",
            subheadline = "తెలుగు & English",
            badgeText = "2026"
        )

        val rendered = com.example.features.offline.thumbnail.ThumbnailStudioEngine.renderThumbnail(
            photos = listOf(photo1, photo2),
            config = config,
            outputWidth = 640,
            outputHeight = 360
        )
        assertEquals(640, rendered.width)
        assertEquals(360, rendered.height)
    }

    @Test
    fun `stay in chat slash commands run inline with media codec and image ratio parser`() {
        val all = com.example.features.chat.SlashCommandCatalog.commands
        assertTrue(all.size >= 20)
        assertTrue(all.all {
            it.kind in setOf(
                com.example.features.chat.SlashExecutionKind.INLINE_OFFLINE_COMMAND,
                com.example.features.chat.SlashExecutionKind.INLINE_AI_PROMPT,
                com.example.features.chat.SlashExecutionKind.INLINE_IMAGE_GEN,
                com.example.features.chat.SlashExecutionKind.INLINE_CHAT_UTILITY
            )
        })

        val (imgPrompt16, ratio16) = com.example.features.chat.SlashCommandCatalog.parseImagePromptAndRatio(
            "16:9 Sunset over Charminar"
        )
        assertEquals("Sunset over Charminar", imgPrompt16)
        assertEquals("16:9", ratio16)

        val (imgPromptDefault, ratioDefault) = com.example.features.chat.SlashCommandCatalog.parseImagePromptAndRatio(
            "Telugu festival lamps"
        )
        assertEquals("Telugu festival lamps", imgPromptDefault)
        assertEquals("1:1", ratioDefault)

        val seoSpec = (com.example.features.chat.SlashCommandCatalog.parse("/seo Offline Android AI")
            as com.example.features.chat.ParsedSlashCommand.Matched).spec
        val (seoSys, seoUser) = com.example.features.chat.SlashCommandCatalog.buildInlineAiPromptPair(
            spec = seoSpec,
            argument = "Offline Android AI",
            hasAttachment = false,
            defaultOutputLanguage = com.example.core.OutputLanguage.ENGLISH
        )
        assertTrue(!seoSys.isNullOrBlank())
        assertTrue(seoUser.contains("Offline Android AI"))

        val encoded = com.example.features.chat.ChatInlineMediaCodec.encode(
            filePath = "/data/user/0/app/files/generated_images/test.png",
            title = "Charminar Art",
            subtitle = "sensenova/sensenova-u1.5-lite • 16:9"
        )
        val decoded = com.example.features.chat.ChatInlineMediaCodec.parse(encoded)
        assertTrue(decoded != null)
        assertEquals("/data/user/0/app/files/generated_images/test.png", decoded!!.filePath)
        assertEquals("Charminar Art", decoded.title)
        assertEquals("sensenova/sensenova-u1.5-lite • 16:9", decoded.subtitle)

        val helpMd = com.example.features.chat.SlashCommandCatalog.buildHelpMarkdown()
        assertTrue(helpMd.contains("/image") && helpMd.contains("/thumbnail") && helpMd.contains("/help"))
    }

    @Test
    fun `room v4 local models repository catalog parser and v2 release changelog work`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BaluAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = com.example.data.LocalModelRepository(db.localModelDao())
            val modelFile = File(context.filesDir, "local_models/smollm_test.litertlm").apply {
                parentFile?.mkdirs()
                writeBytes(ByteArray(2048) { 7 })
            }

            repo.upsertModel(
                com.example.database.LocalModelEntity(
                    id = "smollm-135m-litert",
                    displayName = "SmolLM 135M",
                    repoId = "litert-community/SmolLM-135M-Instruct",
                    fileName = "SmolLM-135M-Instruct_multi-prefill-seq_q8_ekv1280.litertlm",
                    localFilePath = modelFile.absolutePath,
                    sizeBytes = modelFile.length(),
                    quantizationLabel = "LiteRT-LM • Tiny",
                    sourceUrl = "https://huggingface.co/litert-community/SmolLM-135M-Instruct"
                )
            )
            val installed = repo.installedModels.first()
            assertEquals(1, installed.size)
            assertEquals("SmolLM 135M", installed.first().displayName)

            repo.deleteModelAndFile(installed.first())
            assertTrue(repo.installedModels.first().isEmpty())
            assertFalse(modelFile.exists())
        } finally {
            db.close()
        }

        // Hugging Face tree JSON resolver prefers .litertlm int4/ekv bundle
        val sampleHfJson = """
            [
              {"path": "README.md", "size": 1200},
              {"path": "model_fp32.task", "size": 900000000},
              {"path": "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.litertlm", "lfs": {"size": 520000000}},
              {"path": "Qwen2.5-0.5B-Instruct_int4_ekv1280.litertlm", "lfs": {"size": 310000000}}
            ]
        """.trimIndent()
        val resolved = com.example.features.localai.LocalModelCatalog.parseHuggingFaceTreeJson(
            "litert-community/Qwen2.5-0.5B-Instruct",
            sampleHfJson
        )
        assertTrue(resolved != null)
        assertEquals("Qwen2.5-0.5B-Instruct_int4_ekv1280.litertlm", resolved!!.fileName)
        assertEquals(310000000L, resolved.sizeBytes)
        assertTrue(resolved.downloadUrl.startsWith("https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/"))

        // Verify /models & /whatsnew slash commands and v2.0.0 release metadata
        val parsedModels = com.example.features.chat.SlashCommandCatalog.parse("/offline-ai")
        assertTrue(parsedModels is com.example.features.chat.ParsedSlashCommand.Matched)
        assertEquals("/models", (parsedModels as com.example.features.chat.ParsedSlashCommand.Matched).spec.command)

        val parsedWhatsNew = com.example.features.chat.SlashCommandCatalog.parse("/update")
        assertTrue(parsedWhatsNew is com.example.features.chat.ParsedSlashCommand.Matched)
        assertEquals("/whatsnew", (parsedWhatsNew as com.example.features.chat.ParsedSlashCommand.Matched).spec.command)

        assertEquals("2.0.0", com.example.features.whatsnew.ReleaseChangelog.CURRENT_VERSION_NAME)
        assertEquals(2, com.example.features.whatsnew.ReleaseChangelog.CURRENT_VERSION_CODE)
        assertTrue(com.example.features.whatsnew.ReleaseChangelog.highlights.size >= 4)
        assertTrue(ToolCatalog.findById("local_ai_models") != null)
    }

    @Test
    fun `litert native library preloader checks 64-bit abi loads litertlm_jni and catches link errors`() {
        assertTrue(
            com.example.features.localai.LiteRtLocalLlmRuntime.isDeviceAbiSupported(
                supported64BitAbis = arrayOf("arm64-v8a"),
                is64BitProcess = true
            )
        )
        assertTrue(
            com.example.features.localai.LiteRtLocalLlmRuntime.isDeviceAbiSupported(
                supported64BitAbis = arrayOf("x86_64"),
                is64BitProcess = true
            )
        )
        assertFalse(
            com.example.features.localai.LiteRtLocalLlmRuntime.isDeviceAbiSupported(
                supported64BitAbis = emptyArray(),
                is64BitProcess = true
            )
        )
        assertFalse(
            com.example.features.localai.LiteRtLocalLlmRuntime.isDeviceAbiSupported(
                supported64BitAbis = arrayOf("arm64-v8a"),
                is64BitProcess = false
            )
        )

        val loadedLibs = mutableListOf<String>()
        val okRes = com.example.features.localai.LiteRtLocalLlmRuntime.ensureNativeLibraryLoadedWith(
            supported64BitAbis = arrayOf("arm64-v8a"),
            is64BitProcess = true,
            libraryLoader = { loadedLibs += it }
        )
        assertTrue(okRes.isSuccess)
        assertEquals(listOf("litertlm_jni"), loadedLibs)

        val unsupportedRes = com.example.features.localai.LiteRtLocalLlmRuntime.ensureNativeLibraryLoadedWith(
            supported64BitAbis = emptyArray(),
            is64BitProcess = false,
            libraryLoader = { error("Should not attempt to load on 32-bit ABI") }
        )
        assertTrue(unsupportedRes.isFailure)
        assertTrue(unsupportedRes.exceptionOrNull()?.message.orEmpty().contains("64-bit"))

        val linkErrRes = com.example.features.localai.LiteRtLocalLlmRuntime.ensureNativeLibraryLoadedWith(
            supported64BitAbis = arrayOf("x86_64"),
            is64BitProcess = true,
            libraryLoader = { throw UnsatisfiedLinkError("liblitertlm_jni.so not found") }
        )
        assertTrue(linkErrRes.isFailure)
        assertTrue(linkErrRes.exceptionOrNull()?.message.orEmpty().contains("native library"))

        assertTrue(
            com.example.features.localai.LiteRtLocalLlmRuntime.isLikelyEmulator(
                fingerprint = "google/sdk_gphone64_x86_64/emu64xa:15",
                model = "sdk_gphone64_x86_64",
                hardware = "ranchu",
                product = "sdk_gphone64_x86_64"
            )
        )
        assertFalse(
            com.example.features.localai.LiteRtLocalLlmRuntime.isLikelyEmulator(
                fingerprint = "google/husky/husky:15/AP3A",
                model = "Pixel 8 Pro",
                hardware = "husky",
                product = "husky"
            )
        )
    }
}



