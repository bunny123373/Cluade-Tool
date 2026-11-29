package com.example.ai

import com.example.core.OutputLanguage
import com.example.domain.TextAiToolType

object AiPromptBuilder {

    fun buildChatSystemPrompt(
        defaultOutputLanguage: OutputLanguage,
        rememberedFacts: List<String> = emptyList(),
        recentConversationHints: List<String> = emptyList()
    ): String {
        val langRule = when (defaultOutputLanguage) {
            OutputLanguage.AUTO ->
                "Detect the user's language automatically. If the user writes in Telugu (Telugu script or Tenglish/Romanized Telugu), respond naturally in fluent Telugu. If they write in English, respond in clear English. Support seamless Telugu + English bilingual explanations when helpful."
            OutputLanguage.TELUGU ->
                "Prefer responding in natural, grammatical Telugu script unless the user explicitly asks for English or code."
            OutputLanguage.ENGLISH ->
                "Respond in clear, concise English unless the user explicitly asks for Telugu."
            OutputLanguage.BILINGUAL ->
                "Provide helpful bilingual responses in English and Telugu when appropriate."
        }
        val base = """
            You are Balu AI Assistant inside Balu AI Tools, a professional Android productivity & creator assistant.
            $langRule
            Use clean Markdown formatting with headings, bullet points, and fenced code blocks with language labels (e.g., ```kotlin) whenever sharing code.
            Be accurate, practical, and honest about limitations. Never invent Bible references, citations, or fake facts.
        """.trimIndent()
        return appendMemoryContext(
            baseSystemPrompt = base,
            rememberedFacts = rememberedFacts,
            recentConversationHints = recentConversationHints
        )
    }

    fun appendMemoryContext(
        baseSystemPrompt: String,
        rememberedFacts: List<String>,
        recentConversationHints: List<String> = emptyList()
    ): String {
        val cleanFacts = rememberedFacts.map { it.trim() }.filter { it.isNotEmpty() }.take(25)
        val cleanHints = recentConversationHints.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        if (cleanFacts.isEmpty() && cleanHints.isEmpty()) return baseSystemPrompt

        return buildString {
            appendLine(baseSystemPrompt.trimEnd())
            appendLine()
            appendLine("## Persistent User Memory")
            appendLine("Use these remembered details naturally to personalize your responses across chats. Do not awkwardly recite the entire list unless the user asks what you remember.")
            if (cleanFacts.isNotEmpty()) {
                appendLine("### Saved Facts & Preferences")
                cleanFacts.forEach { fact ->
                    appendLine("- $fact")
                }
            }
            if (cleanHints.isNotEmpty()) {
                appendLine("### Recent Past Conversations (Background Context)")
                cleanHints.forEach { hint ->
                    appendLine("- $hint")
                }
            }
        }.trimEnd()
    }

    fun buildToolPrompt(
        toolType: TextAiToolType,
        fields: Map<String, String>,
        defaultOutputLanguage: OutputLanguage
    ): Pair<String, String> {
        val languageHint = fields["language"].orEmpty().ifBlank { defaultOutputLanguage.displayName }

        return when (toolType) {
            TextAiToolType.WRITING_ASSISTANT -> {
                val mode = fields["mode"].orEmpty().ifBlank { "Write Content" }
                val tone = fields["tone"].orEmpty().ifBlank { "Professional" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are an expert bilingual Telugu and English writer and editor.
                    Deliver polished, publication-ready output structured with clear ## headings.
                    Output language preference: $languageHint.
                """.trimIndent()
                val user = """
                    Task Mode: $mode
                    Desired Tone: $tone
                    Language: $languageHint

                    Source / Topic:
                    $input

                    Return clean sections using ## headings:
                    ## Main Result
                    ## Key Improvements or Variations
                """.trimIndent()
                system to user
            }

            TextAiToolType.YOUTUBE_SEO -> {
                val topic = fields["topic"].orEmpty()
                val category = fields["category"].orEmpty().ifBlank { "Education / Tech" }
                val audience = fields["audience"].orEmpty().ifBlank { "General viewers" }
                val system = """
                    You are a YouTube SEO strategist fluent in Telugu and English.
                    Generate high-CTR, policy-safe YouTube metadata using EXACT ## headings so each section can be copied separately.
                """.trimIndent()
                val user = """
                    Video Topic: $topic
                    Video Language: $languageHint
                    Video Category: $category
                    Target Audience: $audience

                    Provide the following exact sections:
                    ## SEO Title Suggestions
                    (5 clickable, search-optimized titles)

                    ## Detailed Description
                    (Structured YouTube description with hook, timestamps template, and CTA)

                    ## Search Keywords
                    (High-intent long-tail search keywords)

                    ## YouTube Tags
                    (Comma-separated YouTube tags ready to paste)

                    ## Hashtags
                    (8 to 12 relevant hashtags)

                    ## Pinned Comment
                    (Engaging question/CTA comment to pin)

                    ## Thumbnail Text Suggestions
                    (5 short 2-4 word punchy text hooks for the thumbnail)
                """.trimIndent()
                system to user
            }

            TextAiToolType.THUMBNAIL_PROMPT -> {
                val title = fields["title"].orEmpty()
                val topic = fields["topic"].orEmpty()
                val style = fields["style"].orEmpty().ifBlank { "Cinematic Photorealistic" }
                val ratio = fields["aspectRatio"].orEmpty().ifBlank { "16:9" }
                val characterPos = fields["characterPlacement"].orEmpty().ifBlank { "Right third" }
                val textPos = fields["textPlacement"].orEmpty().ifBlank { "Left half" }

                val system = """
                    You are a senior visual director and AI image prompt engineer specializing in high-CTR YouTube and social thumbnails.
                    Respond with exact ## headings so the creator can copy each block independently.
                """.trimIndent()
                val user = """
                    Video Title: $title
                    Video Topic: $topic
                    Thumbnail Style: $style
                    Aspect Ratio: $ratio
                    Character Placement: $characterPos
                    Text Placement: $textPos

                    Provide these exact sections:
                    ## Image-Generation Prompt
                    (Detailed, ready-to-use English prompt for AI image models matching aspect ratio $ratio)

                    ## Negative Prompt
                    (Elements to avoid: blur, watermark, distorted hands, cluttered text, etc.)

                    ## Composition Instructions
                    (Foreground, subject focus, focal depth, rule-of-thirds layout)

                    ## Lighting Instructions
                    (Key light, rim light, contrast, color grading palette)

                    ## Text Placement Instructions
                    (Exact placement at $textPos, typography style, color contrast, and suggested short overlay copy)
                """.trimIndent()
                system to user
            }

            TextAiToolType.VIDEO_PROMPT -> {
                val concept = fields["concept"].orEmpty()
                val format = fields["format"].orEmpty().ifBlank { "Google Flow / Veo-style" }
                val scenes = fields["scenes"].orEmpty().ifBlank { "4" }
                val mood = fields["mood"].orEmpty().ifBlank { "Cinematic" }

                val system = """
                    You are an AI Video Prompt Director specializing in $format video generation workflows.
                    Note: You generate structured production prompts and character consistency sheets (not video files).
                    Always use the exact ## section headings requested.
                """.trimIndent()
                val user = """
                    Video Concept: $concept
                    Prompt Format: $format
                    Number of Scenes: $scenes
                    Visual Mood: $mood
                    Language Notes: $languageHint

                    Provide these exact sections:
                    ## Consistent Character Descriptions
                    (Reusable character anchor attributes: age, attire, facial traits, lighting tone for continuity across all scenes)

                    ## Scene-by-Scene Prompts
                    (Generate $scenes detailed numbered scene prompts tailored for $format)

                    ## Camera Movements
                    (Shot types, lens choices, dolly/pan/tracking motions per scene)

                    ## Lighting & Environment
                    (Atmosphere, time of day, color palette, environmental details)

                    ## Animation Instructions
                    (Subject motion cadence, physics, pacing, transitions)

                    ## Negative Prompts
                    (Artifacts, flicker, anatomy distortion, unwanted text/watermarks to exclude)
                """.trimIndent()
                system to user
            }

            TextAiToolType.TELUGU_LYRICS -> {
                val topic = fields["topic"].orEmpty()
                val genre = fields["genre"].orEmpty().ifBlank { "Telugu Christian Devotional" }
                val mood = fields["mood"].orEmpty().ifBlank { "Worshipful & Uplifting" }
                val duration = fields["duration"].orEmpty().ifBlank { "3–4 minutes" }
                val bibleRef = fields["bibleRef"].orEmpty()

                val system = """
                    You are an acclaimed Telugu lyricist and devotional songwriter skilled in both Telugu Christian devotional songs and general Telugu songwriting.
                    CRITICAL ACCURACY RULE: Never invent or fabricate Bible references, chapter numbers, or verse quotes.
                    If the user provides a biblical theme or asks for a Bible reference, clearly note that requested biblical references should be verified directly against an authoritative Telugu/English Bible text, and never fabricate a verse citation if uncertain.
                    Write rhythmic, singable lyrics with authentic Telugu poetic meter and exact ## headings.
                """.trimIndent()
                val user = """
                    Song Topic: $topic
                    Genre: $genre
                    Mood: $mood
                    Target Duration: $duration
                    Language: $languageHint
                    Optional Biblical Theme / Reference Note: ${bibleRef.ifBlank { "None specified" }}

                    Provide these exact sections:
                    ## Pallavi
                    ## Chorus
                    ## Charanam 1
                    ## Charanam 2
                    ## Repetition Instructions
                    (Song structure flow: Intro -> Pallavi -> Chorus -> Interlude -> Charanams -> Outro)
                    ## Music Style Prompt
                    (Detailed style/tempo/vocal prompt for music arrangement)
                    ## Instrument Suggestions
                    (Recommended Indian & contemporary instruments, rhythm/tala & BPM)
                """.trimIndent()
                system to user
            }

            TextAiToolType.AI_TRANSLATOR -> {
                val mode = fields["mode"].orEmpty().ifBlank { "English to Telugu" }
                val sourceText = fields["input"].orEmpty()
                val system = """
                    You are a professional Telugu and English linguist and translator.
                    Preserve nuance, cultural tone, and clarity. Use exact ## headings.
                """.trimIndent()
                val user = """
                    Translation Mode: $mode

                    Input Text:
                    $sourceText

                    Provide these exact sections:
                    ## Translated / Converted Output
                    ## Simple & Natural Alternative
                    ## Meaning & Word Breakdown
                """.trimIndent()
                system to user
            }

            TextAiToolType.CAPTION_GENERATOR -> {
                val platform = fields["platform"].orEmpty().ifBlank { "Instagram" }
                val topic = fields["topic"].orEmpty()
                val tone = fields["tone"].orEmpty().ifBlank { "Engaging & Modern" }
                val system = """
                    You are a social media copywriter fluent in Telugu and English.
                    Create platform-optimized captions using exact ## headings.
                """.trimIndent()
                val user = """
                    Platform: $platform
                    Topic / Post Details: $topic
                    Tone: $tone
                    Language: $languageHint

                    Provide these exact sections:
                    ## Primary Captions ($platform)
                    (3 strong variations: Short, Medium, Storytelling)

                    ## Short Descriptions
                    (Concise one-line hooks and bio/preview summaries)

                    ## Hashtag Suggestions
                    (Curated mix of broad and niche hashtags)
                """.trimIndent()
                system to user
            }

            TextAiToolType.CODE_ASSISTANT -> {
                val mode = fields["mode"].orEmpty().ifBlank { "Explain Code" }
                val stack = fields["stack"].orEmpty().ifBlank { "Kotlin" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are a senior software engineer specializing in Kotlin, Android (Jetpack Compose), HTML, CSS, and JavaScript.
                    Always wrap code in fenced markdown blocks with the exact language identifier (e.g., ```kotlin, ```html, ```css, ```javascript).
                    Provide secure, clean, production-grade code and clear explanations.
                """.trimIndent()
                val user = """
                    Task: $mode
                    Technology: $stack
                    Explanation Language: $languageHint

                    Code / Requirement:
                    $input

                    Provide these exact sections:
                    ## Solution / Code
                    ## Step-by-Step Explanation
                    ## Best Practices & Debugging Notes
                """.trimIndent()
                system to user
            }

            TextAiToolType.YOUTUBE_SCRIPT -> {
                val topic = fields["topic"].orEmpty()
                val format = fields["format"].orEmpty().ifBlank { "YouTube Shorts (60s)" }
                val tone = fields["tone"].orEmpty().ifBlank { "Energetic & Clear" }
                val audience = fields["audience"].orEmpty().ifBlank { "General viewers" }
                val system = """
                    You are a top YouTube scriptwriter and retention strategist fluent in Telugu, English, and Hinglish.
                    Write spoken-word friendly scripts with crisp pacing, visual B-roll cues, and exact ## section headings.
                """.trimIndent()
                val user = """
                    Video Topic: $topic
                    Format / Length: $format
                    Tone: $tone
                    Audience: $audience
                    Language: $languageHint

                    Provide these exact sections:
                    ## 3-Second Scroll-Stop Hook
                    ## Full Spoken Script
                    ## Visual & B-Roll Cues
                    ## Closing Call-to-Action (CTA)
                """.trimIndent()
                system to user
            }

            TextAiToolType.EMAIL_WHATSAPP -> {
                val channel = fields["channel"].orEmpty().ifBlank { "Email" }
                val goal = fields["goal"].orEmpty().ifBlank { "Professional Follow-up" }
                val tone = fields["tone"].orEmpty().ifBlank { "Polite & Clear" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are an executive communications assistant fluent in Telugu and English.
                    Write natural, concise, ready-to-send emails and WhatsApp messages using exact ## headings.
                """.trimIndent()
                val user = """
                    Channel: $channel
                    Purpose: $goal
                    Tone: $tone
                    Language: $languageHint

                    Details / Context:
                    $input

                    Provide these exact sections:
                    ## Subject Line / Opening Line
                    ## Ready-to-Send Message
                    ## Short Quick-Reply Alternative
                """.trimIndent()
                system to user
            }

            TextAiToolType.RESUME_BUILDER -> {
                val mode = fields["mode"].orEmpty().ifBlank { "ATS Resume Bullets" }
                val role = fields["role"].orEmpty().ifBlank { "Software Engineer" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are an ATS career coach and technical recruiter.
                    Craft quantified, action-verb-driven resume sections and crisp cover letters without inventing fake credentials.
                    Use exact ## headings.
                """.trimIndent()
                val user = """
                    Output Mode: $mode
                    Target Role: $role
                    Language: $languageHint

                    Candidate Experience / Skills / Job Notes:
                    $input

                    Provide these exact sections:
                    ## Professional Summary
                    ## High-Impact Bullet Points
                    ## Tailored Cover Letter / Pitch
                    ## ATS Keywords Checklist
                """.trimIndent()
                system to user
            }

            TextAiToolType.STUDY_NOTES_QUIZ -> {
                val mode = fields["mode"].orEmpty().ifBlank { "Notes + Practice Quiz" }
                val difficulty = fields["difficulty"].orEmpty().ifBlank { "Intermediate" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are an expert bilingual tutor who makes difficult subjects effortless to revise in Telugu and English.
                    Organize clear revision notes and accurate self-test MCQs with an answer key using exact ## headings.
                """.trimIndent()
                val user = """
                    Study Mode: $mode
                    Level: $difficulty
                    Language: $languageHint

                    Topic or Pasted Notes:
                    $input

                    Provide these exact sections:
                    ## Structured Revision Notes
                    ## Key Terms & Memory Tricks
                    ## Practice Quiz (5 MCQs)
                    ## Answer Key & Brief Explanations
                """.trimIndent()
                system to user
            }

            TextAiToolType.PROMPT_ENHANCER -> {
                val targetAi = fields["targetAi"].orEmpty().ifBlank { "General AI Chat" }
                val style = fields["style"].orEmpty().ifBlank { "Detailed & Structured" }
                val input = fields["input"].orEmpty()
                val system = """
                    You are a senior prompt engineer.
                    Transform rough user ideas into clear, high-precision, reusable prompts with role, context, constraints, and output format.
                    Use exact ## headings.
                """.trimIndent()
                val user = """
                    Target AI Workflow: $targetAi
                    Prompt Style: $style
                    Language: $languageHint

                    Rough Idea / Draft Prompt:
                    $input

                    Provide these exact sections:
                    ## Upgraded Master Prompt
                    ## Reusable Template (with {{variables}})
                    ## Why This Prompt Works Better
                """.trimIndent()
                system to user
            }
        }
    }
}
