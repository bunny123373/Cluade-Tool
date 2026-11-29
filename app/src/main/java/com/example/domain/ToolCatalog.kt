package com.example.domain

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrandCrimson
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandRed
import com.example.ui.theme.BrandRedDeep
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

enum class ToolCategory(val titleEn: String, val titleTe: String) {
    AI_CREATOR("Creator AI", "క్రియేటర్ AI"),
    AI_TEXT("Writing & Code AI", "రైటింగ్ & కోడ్ AI"),
    AI_VISUAL("AI Visual Studio", "AI విజువల్ స్టూడియో"),
    LOCAL_CLI_SUPPORT("Local CLI & Support", "లోకల్ CLI & సపోర్ట్"),
    VAULT_NOTES("Notes & Prompt Vault", "నోట్స్ & ప్రాంప్ట్ వాల్ట్"),
    OFFLINE_IMAGE("Offline Image Tools", "ఆఫ్‌లైన్ ఇమేజ్ టూల్స్"),
    OFFLINE_AUDIO("Offline Audio & Voice", "ఆఫ్‌లైన్ ఆడియో & వాయిస్"),
    OFFLINE_DOCUMENT("Offline OCR, PDF & QR", "ఆఫ్‌లైన్ OCR, PDF & QR")
}

enum class TextAiToolType(
    val id: String,
    val titleEn: String,
    val titleTe: String,
    val shortDescEn: String,
    val shortDescTe: String,
    val historyType: String
) {
    WRITING_ASSISTANT(
        id = "ai_writing",
        titleEn = "AI Writing Assistant",
        titleTe = "AI రైటింగ్ అసిస్టెంట్",
        shortDescEn = "Write, rewrite, fix grammar, summarize & brainstorm in Telugu & English",
        shortDescTe = "తెలుగు & ఇంగ్లీష్‌లో రాయడం, సవరణ, సారాంశం మరియు ఐడియాలు",
        historyType = "Writing"
    ),
    YOUTUBE_SEO(
        id = "youtube_seo",
        titleEn = "YouTube SEO Generator",
        titleTe = "YouTube SEO జనరేటర్",
        shortDescEn = "SEO titles, descriptions, tags, hashtags, pinned comments & thumbnail text",
        shortDescTe = "SEO టైటిల్స్, డిస్క్రిప్షన్, ట్యాగ్స్, హ్యాష్‌ట్యాగ్స్ & పిన్డ్ కామెంట్",
        historyType = "YouTube SEO"
    ),
    YOUTUBE_SCRIPT(
        id = "youtube_script",
        titleEn = "YouTube Script & Shorts Writer",
        titleTe = "YouTube స్క్రిప్ట్ & షార్ట్స్ రైటర్",
        shortDescEn = "Hook, scene beats, B-roll cues & CTA scripts in Telugu, English or Hinglish",
        shortDescTe = "హుక్, సీన్ స్క్రిప్ట్ & CTA తో YouTube వీడియో / షార్ట్స్ రచన",
        historyType = "YouTube Script"
    ),
    THUMBNAIL_PROMPT(
        id = "thumbnail_prompt",
        titleEn = "AI Thumbnail Prompt Maker",
        titleTe = "AI థంబ్‌నెయిల్ ప్రాంప్ట్ మేకర్",
        shortDescEn = "Pro image prompts, negative prompts, lighting & text placement (16:9, 9:16, 1:1)",
        shortDescTe = "ప్రొఫెషనల్ థంబ్‌నెయిల్ ప్రాంప్ట్, లైటింగ్ & టెక్స్ట్ ప్లేస్‌మెంట్",
        historyType = "Thumbnail Prompt"
    ),
    VIDEO_PROMPT(
        id = "video_prompt",
        titleEn = "AI Video Prompt Generator",
        titleTe = "AI వీడియో ప్రాంప్ట్ జనరేటర్",
        shortDescEn = "Scene-by-scene prompts for Google Flow, Veo-style & consistent characters",
        shortDescTe = "Google Flow, Veo స్టైల్ కోసం సీన్-బై-సీన్ వీడియో ప్రాంప్ట్స్",
        historyType = "Video Prompt"
    ),
    TELUGU_LYRICS(
        id = "telugu_lyrics",
        titleEn = "Telugu Lyrics Generator",
        titleTe = "తెలుగు లిరిక్స్ జనరేటర్",
        shortDescEn = "Pallavi, Charanams, Christian devotional & general songs with music cues",
        shortDescTe = "పల్లవి, చరణాలు, క్రైస్తవ భక్తి గీతాలు & మ్యూజిక్ స్టైల్ ప్రాంప్ట్స్",
        historyType = "Telugu Lyrics"
    ),
    AI_TRANSLATOR(
        id = "ai_translator",
        titleEn = "AI Translator",
        titleTe = "AI ట్రాన్స్‌లేటర్",
        shortDescEn = "Telugu ↔ English translation, simple language & meaning explanations",
        shortDescTe = "తెలుగు ↔ ఇంగ్లీష్ అనువాదం, సులభ భాష & అర్థ వివరణ",
        historyType = "Translation"
    ),
    CAPTION_GENERATOR(
        id = "caption_generator",
        titleEn = "AI Caption Generator",
        titleTe = "AI క్యాప్షన్ జనరేటర్",
        shortDescEn = "Engaging captions, hashtags & hooks for YouTube, Instagram & Facebook",
        shortDescTe = "YouTube, Instagram, Facebook కోసం క్యాప్షన్స్ & హ్యాష్‌ట్యాగ్స్",
        historyType = "Caption"
    ),
    EMAIL_WHATSAPP(
        id = "email_whatsapp",
        titleEn = "AI Email & WhatsApp Composer",
        titleTe = "AI ఈమెయిల్ & WhatsApp రైటర్",
        shortDescEn = "Polished business emails, polite follow-ups & quick WhatsApp replies",
        shortDescTe = "ప్రొఫెషనల్ ఈమెయిల్స్, ఫాలో-అప్స్ & వేగవంతమైన WhatsApp సందేశాలు",
        historyType = "Email & Message"
    ),
    RESUME_BUILDER(
        id = "resume_builder",
        titleEn = "AI Resume & Cover Letter",
        titleTe = "AI రెజ్యూమ్ & కవర్ లెటర్",
        shortDescEn = "ATS-ready resume bullet points, summary & role-tailored cover letters",
        shortDescTe = "ATS రెజ్యూమ్ పాయింట్స్, సారాంశం & జాబ్ కవర్ లెటర్ తయారీ",
        historyType = "Resume"
    ),
    STUDY_NOTES_QUIZ(
        id = "study_notes_quiz",
        titleEn = "AI Study Notes & Quiz Maker",
        titleTe = "AI స్టడీ నోట్స్ & క్విజ్ మేకర్",
        shortDescEn = "Revision notes, key definitions & practice MCQs with answer keys",
        shortDescTe = "రివిజన్ నోట్స్, ముఖ్యాంశాలు & సమాధానాలతో ప్రాక్టీస్ క్విజ్",
        historyType = "Study & Quiz"
    ),
    PROMPT_ENHANCER(
        id = "prompt_enhancer",
        titleEn = "AI Prompt Enhancer",
        titleTe = "AI ప్రాంప్ట్ ఎన్‌హాన్సర్",
        shortDescEn = "Upgrade rough ideas into structured, high-precision AI prompts",
        shortDescTe = "సాధారణ ఆలోచనలను శక్తివంతమైన AI ప్రాంప్ట్‌లుగా మార్చండి",
        historyType = "Prompt Enhancer"
    ),
    CODE_ASSISTANT(
        id = "code_assistant",
        titleEn = "AI Code Assistant",
        titleTe = "AI కోడ్ అసిస్టెంట్",
        shortDescEn = "Explain, generate & debug Kotlin, HTML, CSS & JavaScript cleanly",
        shortDescTe = "Kotlin, HTML, CSS, JavaScript కోడ్ వివరణ & డీబగ్గింగ్",
        historyType = "Code"
    )
}

data class ToolItem(
    val id: String,
    val titleEn: String,
    val titleTe: String,
    val descEn: String,
    val descTe: String,
    val route: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val accentColor: Color,
    val isOffline: Boolean = false,
    val isFeatured: Boolean = false,
    val isPopular: Boolean = false
)

object ToolCatalog {
    val allTools: List<ToolItem> = listOf(
        // Featured & Core AI Tools
        ToolItem(
            id = "ai_chat",
            titleEn = "AI Chat (xKiro)",
            titleTe = "AI చాట్ (xKiro)",
            descEn = "Streaming Telugu & English chat with voice input, read-aloud & templates",
            descTe = "వాయిస్ ఇన్‌పుట్ & రీడ్-అలౌడ్ తో తెలుగు & ఇంగ్లీష్ AI చాట్",
            route = "tab_chat",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.Sms,
            accentColor = BrandBlueBright,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = "local_ai_models",
            titleEn = "Local AI Models (Offline)",
            titleTe = "లోకల్ AI మోడల్స్ (ఆఫ్‌లైన్)",
            descEn = "Download or import open .litertlm models and chat 100% offline on-device",
            descTe = "ఓపెన్ .litertlm మోడల్స్ డౌన్‌లోడ్ చేసి 100% ఆఫ్‌లైన్ AI చాట్ చేయండి",
            route = "local_models",
            category = ToolCategory.LOCAL_CLI_SUPPORT,
            icon = Icons.Rounded.Memory,
            accentColor = SuccessGreen,
            isOffline = true,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.YOUTUBE_SEO.id,
            titleEn = TextAiToolType.YOUTUBE_SEO.titleEn,
            titleTe = TextAiToolType.YOUTUBE_SEO.titleTe,
            descEn = TextAiToolType.YOUTUBE_SEO.shortDescEn,
            descTe = TextAiToolType.YOUTUBE_SEO.shortDescTe,
            route = "text_tool/${TextAiToolType.YOUTUBE_SEO.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.SmartDisplay,
            accentColor = AccentRose,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.YOUTUBE_SCRIPT.id,
            titleEn = TextAiToolType.YOUTUBE_SCRIPT.titleEn,
            titleTe = TextAiToolType.YOUTUBE_SCRIPT.titleTe,
            descEn = TextAiToolType.YOUTUBE_SCRIPT.shortDescEn,
            descTe = TextAiToolType.YOUTUBE_SCRIPT.shortDescTe,
            route = "text_tool/${TextAiToolType.YOUTUBE_SCRIPT.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.VideoLibrary,
            accentColor = BrandRed,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.TELUGU_LYRICS.id,
            titleEn = TextAiToolType.TELUGU_LYRICS.titleEn,
            titleTe = TextAiToolType.TELUGU_LYRICS.titleTe,
            descEn = TextAiToolType.TELUGU_LYRICS.shortDescEn,
            descTe = TextAiToolType.TELUGU_LYRICS.shortDescTe,
            route = "text_tool/${TextAiToolType.TELUGU_LYRICS.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.MusicNote,
            accentColor = AccentViolet,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.WRITING_ASSISTANT.id,
            titleEn = TextAiToolType.WRITING_ASSISTANT.titleEn,
            titleTe = TextAiToolType.WRITING_ASSISTANT.titleTe,
            descEn = TextAiToolType.WRITING_ASSISTANT.shortDescEn,
            descTe = TextAiToolType.WRITING_ASSISTANT.shortDescTe,
            route = "text_tool/${TextAiToolType.WRITING_ASSISTANT.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.EditNote,
            accentColor = BrandIndigo,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.EMAIL_WHATSAPP.id,
            titleEn = TextAiToolType.EMAIL_WHATSAPP.titleEn,
            titleTe = TextAiToolType.EMAIL_WHATSAPP.titleTe,
            descEn = TextAiToolType.EMAIL_WHATSAPP.shortDescEn,
            descTe = TextAiToolType.EMAIL_WHATSAPP.shortDescTe,
            route = "text_tool/${TextAiToolType.EMAIL_WHATSAPP.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.MarkEmailRead,
            accentColor = BrandRedDeep,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.RESUME_BUILDER.id,
            titleEn = TextAiToolType.RESUME_BUILDER.titleEn,
            titleTe = TextAiToolType.RESUME_BUILDER.titleTe,
            descEn = TextAiToolType.RESUME_BUILDER.shortDescEn,
            descTe = TextAiToolType.RESUME_BUILDER.shortDescTe,
            route = "text_tool/${TextAiToolType.RESUME_BUILDER.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.Badge,
            accentColor = AccentTeal
        ),
        ToolItem(
            id = TextAiToolType.STUDY_NOTES_QUIZ.id,
            titleEn = TextAiToolType.STUDY_NOTES_QUIZ.titleEn,
            titleTe = TextAiToolType.STUDY_NOTES_QUIZ.titleTe,
            descEn = TextAiToolType.STUDY_NOTES_QUIZ.shortDescEn,
            descTe = TextAiToolType.STUDY_NOTES_QUIZ.shortDescTe,
            route = "text_tool/${TextAiToolType.STUDY_NOTES_QUIZ.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.School,
            accentColor = BrandCrimson,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.PROMPT_ENHANCER.id,
            titleEn = TextAiToolType.PROMPT_ENHANCER.titleEn,
            titleTe = TextAiToolType.PROMPT_ENHANCER.titleTe,
            descEn = TextAiToolType.PROMPT_ENHANCER.shortDescEn,
            descTe = TextAiToolType.PROMPT_ENHANCER.shortDescTe,
            route = "text_tool/${TextAiToolType.PROMPT_ENHANCER.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.AutoAwesome,
            accentColor = WarningAmber
        ),
        ToolItem(
            id = TextAiToolType.THUMBNAIL_PROMPT.id,
            titleEn = TextAiToolType.THUMBNAIL_PROMPT.titleEn,
            titleTe = TextAiToolType.THUMBNAIL_PROMPT.titleTe,
            descEn = TextAiToolType.THUMBNAIL_PROMPT.shortDescEn,
            descTe = TextAiToolType.THUMBNAIL_PROMPT.shortDescTe,
            route = "text_tool/${TextAiToolType.THUMBNAIL_PROMPT.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.PhotoFilter,
            accentColor = WarningAmber,
            isFeatured = true
        ),
        ToolItem(
            id = TextAiToolType.VIDEO_PROMPT.id,
            titleEn = TextAiToolType.VIDEO_PROMPT.titleEn,
            titleTe = TextAiToolType.VIDEO_PROMPT.titleTe,
            descEn = TextAiToolType.VIDEO_PROMPT.shortDescEn,
            descTe = TextAiToolType.VIDEO_PROMPT.shortDescTe,
            route = "text_tool/${TextAiToolType.VIDEO_PROMPT.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.MovieCreation,
            accentColor = AccentSky,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.AI_TRANSLATOR.id,
            titleEn = TextAiToolType.AI_TRANSLATOR.titleEn,
            titleTe = TextAiToolType.AI_TRANSLATOR.titleTe,
            descEn = TextAiToolType.AI_TRANSLATOR.shortDescEn,
            descTe = TextAiToolType.AI_TRANSLATOR.shortDescTe,
            route = "text_tool/${TextAiToolType.AI_TRANSLATOR.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.Translate,
            accentColor = AccentTeal,
            isPopular = true
        ),
        ToolItem(
            id = TextAiToolType.CAPTION_GENERATOR.id,
            titleEn = TextAiToolType.CAPTION_GENERATOR.titleEn,
            titleTe = TextAiToolType.CAPTION_GENERATOR.titleTe,
            descEn = TextAiToolType.CAPTION_GENERATOR.shortDescEn,
            descTe = TextAiToolType.CAPTION_GENERATOR.shortDescTe,
            route = "text_tool/${TextAiToolType.CAPTION_GENERATOR.id}",
            category = ToolCategory.AI_CREATOR,
            icon = Icons.Rounded.Campaign,
            accentColor = BrandIndigo
        ),
        ToolItem(
            id = TextAiToolType.CODE_ASSISTANT.id,
            titleEn = TextAiToolType.CODE_ASSISTANT.titleEn,
            titleTe = TextAiToolType.CODE_ASSISTANT.titleTe,
            descEn = TextAiToolType.CODE_ASSISTANT.shortDescEn,
            descTe = TextAiToolType.CODE_ASSISTANT.shortDescTe,
            route = "text_tool/${TextAiToolType.CODE_ASSISTANT.id}",
            category = ToolCategory.AI_TEXT,
            icon = Icons.Rounded.Terminal,
            accentColor = BrandBlueBright
        ),
        // AI Visual Studio
        ToolItem(
            id = "ai_image_gen",
            titleEn = "AI Image Generator",
            titleTe = "AI ఇమేజ్ జనరేటర్",
            descEn = "Text-to-image studio powered by SenseNova U1.5 Lite on xKiro",
            descTe = "xKiro SenseNova U1.5 Lite ద్వారా AI ఇమేజ్ తయారీ",
            route = "ai_image_gen",
            category = ToolCategory.AI_VISUAL,
            icon = Icons.Rounded.Brush,
            accentColor = AccentViolet,
            isFeatured = true
        ),
        ToolItem(
            id = "ai_image_gallery",
            titleEn = "AI Image Gallery",
            titleTe = "AI ఇమేజ్ గ్యాలరీ",
            descEn = "Local SenseNova U1.5 Lite generation history, favorites, re-prompt & handoff",
            descTe = "సేవ్ చేసిన SenseNova AI చిత్రాల గ్యాలరీ, ఫేవరెట్స్ & రీ-ప్రాంప్ట్",
            route = "ai_image_gallery",
            category = ToolCategory.AI_VISUAL,
            icon = Icons.Rounded.Collections,
            accentColor = BrandRed,
            isOffline = true,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = "ai_bg_remover",
            titleEn = "AI Background Remover",
            titleTe = "AI బ్యాక్‌గ్రౌండ్ రిమూవర్",
            descEn = "Remove image backgrounds & export transparent PNG via configured API",
            descTe = "బ్యాక్‌గ్రౌండ్ తొలగించి ట్రాన్స్‌పరెంట్ PNG సేవ్ చేయండి",
            route = "ai_bg_remover",
            category = ToolCategory.AI_VISUAL,
            icon = Icons.Rounded.AutoFixHigh,
            accentColor = AccentRose
        ),
        // Local CLI & Support Utilities
        ToolItem(
            id = "offline_local_console",
            titleEn = "Local Command Console",
            titleTe = "లోకల్ కమాండ్ కన్సోల్",
            descEn = "Offline CLI commands (calc, hash, base64, json, uuid, units) & device support",
            descTe = "ఆఫ్‌లైన్ లోకల్ కమాండ్స్ & డివైస్ సపోర్ట్ డయాగ్నోస్టిక్స్",
            route = "offline_console",
            category = ToolCategory.LOCAL_CLI_SUPPORT,
            icon = Icons.Rounded.Terminal,
            accentColor = BrandRed,
            isOffline = true,
            isFeatured = true,
            isPopular = true
        ),
        // Private Notes & Reusable Prompt Templates Vault
        ToolItem(
            id = "local_private_vault",
            titleEn = "Private Notes Vault",
            titleTe = "ప్రైవేట్ నోట్స్ వాల్ట్",
            descEn = "Local-only private notes with tags, pin, search, read-aloud & AI handoff",
            descTe = "ట్యాగ్స్, సెర్చ్ & రీడ్-అలౌడ్ తో లోకల్ ప్రైవేట్ నోట్స్",
            route = "local_vault/0",
            category = ToolCategory.VAULT_NOTES,
            icon = Icons.Rounded.Lock,
            accentColor = BrandRedDeep,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "local_prompt_templates",
            titleEn = "Custom Prompt Templates",
            titleTe = "కస్టమ్ ప్రాంప్ట్ టెంప్లేట్స్",
            descEn = "Create reusable {{variable}} prompts and run them in AI Chat in one tap",
            descTe = "రీయూజబుల్ {{variable}} ప్రాంప్ట్ టెంప్లేట్స్ తయారీ & AI చాట్ రన్",
            route = "local_vault/1",
            category = ToolCategory.VAULT_NOTES,
            icon = Icons.Rounded.Bookmarks,
            accentColor = BrandCrimson,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "local_backup_export",
            titleEn = "Local Backup & Export",
            titleTe = "లోకల్ బ్యాకప్ & ఎక్స్‌పోర్ట్",
            descEn = "100% local JSON backup/restore & Markdown (.md) export for chats & notes",
            descTe = "చాట్స్ & నోట్స్ కోసం 100% లోకల్ JSON బ్యాకప్ & Markdown ఎక్స్‌పోర్ట్",
            route = "local_backup",
            category = ToolCategory.VAULT_NOTES,
            icon = Icons.Rounded.Backup,
            accentColor = SuccessGreen,
            isOffline = true,
            isPopular = true
        ),
        // Offline Image Tools
        ToolItem(
            id = "offline_thumbnail_maker",
            titleEn = "YouTube Thumbnail & Collage",
            titleTe = "YouTube థంబ్‌నెయిల్ & కొల్లాజ్",
            descEn = "Offline 16:9 / 9:16 / 1:1 thumbnail text, Telugu headlines & 1–4 photo collages",
            descTe = "ఆఫ్‌లైన్ YouTube థంబ్‌నెయిల్ టెక్స్ట్, తెలుగు హెడ్‌లైన్స్ & ఫోటో కొల్లాజ్",
            route = "offline_thumbnail",
            category = ToolCategory.OFFLINE_IMAGE,
            icon = Icons.Rounded.DashboardCustomize,
            accentColor = BrandRed,
            isOffline = true,
            isFeatured = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_image_watermark",
            titleEn = "Image Watermark & Filters",
            titleTe = "ఇమేజ్ వాటర్‌మార్క్ & ఫిల్టర్స్",
            descEn = "Apply local photo filters, brightness & custom text watermark offline",
            descTe = "ఆఫ్‌లైన్ ఫోటో ఫిల్టర్స్ & కస్టమ్ టెక్స్ట్ వాటర్‌మార్క్",
            route = "offline_watermark",
            category = ToolCategory.OFFLINE_IMAGE,
            icon = Icons.Rounded.FilterVintage,
            accentColor = BrandRed,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_image_studio",
            titleEn = "Image Studio (Offline)",
            titleTe = "ఇమేజ్ స్టూడియో (ఆఫ్‌లైన్)",
            descEn = "Compress, resize, crop, convert JPEG/PNG/WEBP, Image to PDF & EXIF info",
            descTe = "కంప్రెస్, రీసైజ్, క్రాప్, కన్వర్ట్, ఇమేజ్-టు-PDF & ఫార్మాట్ వివరాలు",
            route = "offline_image/0",
            category = ToolCategory.OFFLINE_IMAGE,
            icon = Icons.Rounded.PhotoSizeSelectLarge,
            accentColor = SuccessGreen,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_image_crop",
            titleEn = "Image Crop & Resize",
            titleTe = "ఇమేజ్ క్రాప్ & రీసైజ్",
            descEn = "Preset aspect ratios, custom dimensions & instant before/after preview",
            descTe = "ఆస్పెక్ట్ రేషియో క్రాప్ & కస్టమ్ సైజ్ మార్పులు",
            route = "offline_image/1",
            category = ToolCategory.OFFLINE_IMAGE,
            icon = Icons.Rounded.Crop,
            accentColor = AccentTeal,
            isOffline = true
        ),
        ToolItem(
            id = "offline_image_info",
            titleEn = "Image Convert & EXIF Info",
            titleTe = "ఇమేజ్ కన్వర్ట్ & వివరాలు",
            descEn = "Convert formats offline & inspect resolution, color depth & camera EXIF",
            descTe = "JPEG/PNG/WEBP మార్పిడి & EXIF మెటాడేటా వీక్షణ",
            route = "offline_image/3",
            category = ToolCategory.OFFLINE_IMAGE,
            icon = Icons.Rounded.Image,
            accentColor = AccentSky,
            isOffline = true
        ),
        // Offline Audio & Voice Tools
        ToolItem(
            id = "offline_voice_studio",
            titleEn = "Telugu & English Voice Studio",
            titleTe = "తెలుగు & ఇంగ్లీష్ వాయిస్ స్టూడియో",
            descEn = "On-device voice-to-text dictation & natural Telugu/English read-aloud",
            descTe = "తెలుగు & ఇంగ్లీష్ వాయిస్-టు-టెక్స్ట్ & టెక్స్ట్-టు-స్పీచ్ రీడర్",
            route = "offline_voice",
            category = ToolCategory.OFFLINE_AUDIO,
            icon = Icons.Rounded.Mic,
            accentColor = BrandRed,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_audio_player",
            titleEn = "Audio Player & Metadata",
            titleTe = "ఆడియో ప్లేయర్ & మెటాడేటా",
            descEn = "Media3 offline MP3/audio player with bitrate, duration & tag inspector",
            descTe = "Media3 ఆఫ్‌లైన్ MP3 ప్లేయర్ & ఆడియో మెటాడేటా వివరాలు",
            route = "offline_audio/0",
            category = ToolCategory.OFFLINE_AUDIO,
            icon = Icons.Rounded.Headphones,
            accentColor = BrandIndigo,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_audio_trim",
            titleEn = "Audio Cutter & WAV Export",
            titleTe = "ఆడియో కట్టర్ & ట్రిమ్మర్",
            descEn = "Trim audio segments offline and export lossless M4A or standard WAV",
            descTe = "ఆడియో ట్రిమ్ చేసి M4A లేదా WAV లో ఆఫ్‌లైన్ సేవ్ చేయండి",
            route = "offline_audio/1",
            category = ToolCategory.OFFLINE_AUDIO,
            icon = Icons.Rounded.ContentCut,
            accentColor = WarningAmber,
            isOffline = true
        ),
        ToolItem(
            id = "offline_audio_meta",
            titleEn = "Audio Metadata Viewer",
            titleTe = "ఆడియో మెటాడేటా వ్యూయర్",
            descEn = "Inspect title, artist, album, sample rate, bitrate & MIME format offline",
            descTe = "టైటిల్, ఆర్టిస్ట్, బిట్‌రేట్ & ఫార్మాట్ వివరాలు చూడండి",
            route = "offline_audio/2",
            category = ToolCategory.OFFLINE_AUDIO,
            icon = Icons.Rounded.GraphicEq,
            accentColor = AccentTeal,
            isOffline = true
        ),
        // Offline OCR, PDF & QR Tools
        ToolItem(
            id = "offline_photo_ocr",
            titleEn = "Photo Text Scanner (OCR)",
            titleTe = "ఫోటో టెక్స్ట్ స్కానర్ (OCR)",
            descEn = "Extract text from photos & screenshots 100% offline via ML Kit",
            descTe = "ఫోటోలు & స్క్రీన్‌షాట్‌ల నుండి ఆఫ్‌లైన్ టెక్స్ట్ స్కానింగ్",
            route = "offline_ocr",
            category = ToolCategory.OFFLINE_DOCUMENT,
            icon = Icons.Rounded.DocumentScanner,
            accentColor = BrandRed,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_pdf_tools",
            titleEn = "PDF Viewer, Merge & Info",
            titleTe = "PDF వ్యూయర్, మెర్జ్ & వివరాలు",
            descEn = "View PDFs, combine images to PDF, merge multiple PDFs & inspect pages",
            descTe = "PDF చూడండి, ఇమేజెస్ నుండి PDF, PDF మెర్జ్ & సమాచారం",
            route = "offline_pdf/0",
            category = ToolCategory.OFFLINE_DOCUMENT,
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = AccentRose,
            isOffline = true,
            isPopular = true
        ),
        ToolItem(
            id = "offline_images_to_pdf",
            titleEn = "Images to PDF",
            titleTe = "ఇమేజెస్ నుండి PDF",
            descEn = "Convert multiple gallery photos into a clean multi-page PDF offline",
            descTe = "ఫోటోలను ఆఫ్‌లైన్‌లో PDF డాక్యుమెంట్‌గా మార్చండి",
            route = "offline_pdf/1",
            category = ToolCategory.OFFLINE_DOCUMENT,
            icon = Icons.Rounded.Description,
            accentColor = BrandBlueBright,
            isOffline = true
        ),
        ToolItem(
            id = "offline_qr_generator",
            titleEn = "QR Code Generator",
            titleTe = "QR కోడ్ జనరేటర్",
            descEn = "Generate crisp QR codes for Text, URLs & Wi-Fi networks offline",
            descTe = "టెక్స్ట్, URL & Wi-Fi కోసం ఆఫ్‌లైన్ QR కోడ్ తయారీ",
            route = "offline_qr/0",
            category = ToolCategory.OFFLINE_DOCUMENT,
            icon = Icons.Rounded.QrCode2,
            accentColor = SuccessGreen,
            isOffline = true
        ),
        ToolItem(
            id = "offline_qr_scanner",
            titleEn = "QR Code Scanner",
            titleTe = "QR కోడ్ స్కానర్",
            descEn = "Fast on-device camera QR scanner with instant copy & share",
            descTe = "కెమెరాతో తక్షణ ఆఫ్‌లైన్ QR కోడ్ స్కానింగ్",
            route = "offline_qr/1",
            category = ToolCategory.OFFLINE_DOCUMENT,
            icon = Icons.Rounded.QrCodeScanner,
            accentColor = AccentViolet,
            isOffline = true
        )
    )

    fun findById(id: String): ToolItem? = allTools.firstOrNull { it.id == id }
    fun findTextTool(id: String): TextAiToolType =
        TextAiToolType.entries.firstOrNull { it.id == id } ?: TextAiToolType.WRITING_ASSISTANT
}
