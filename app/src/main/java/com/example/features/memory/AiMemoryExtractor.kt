package com.example.features.memory

data class ExtractedMemoryCandidate(
    val content: String,
    val category: String
)

/**
 * Lightweight, deterministic on-device extractor that detects durable user facts,
 * preferences, and explicit "remember..." instructions from natural chat messages
 * (English, Tenglish, and Telugu script) without needing extra network calls.
 */
object AiMemoryExtractor {

    private val explicitRememberRegex = Regex(
        pattern = "^(?:please\\s+)?(?:remember(?:\\s+that)?|keep in mind(?:\\s+that)?|don'?t forget(?:\\s+that)?|note that|save to memory:?|గుర్తుంచుకో(?:ండి)?|గుర్తుపెట్టుకో(?:ండి)?)\\s*[:,\\-]?\\s*(.+)$",
        option = RegexOption.IGNORE_CASE
    )

    private val myNameRegex = Regex(
        pattern = "\\b(?:my name is|i am called|call me|you can call me|naa peru|na peru)\\s+([\\p{L}][\\p{L}\\s.'-]{1,36})",
        option = RegexOption.IGNORE_CASE
    )

    private val roleOrWorkRegex = Regex(
        pattern = "\\b(?:i work as|i am a|i'm a|my job is|my profession is|i study|i am studying)\\s+([^.!?\n]{3,80})",
        option = RegexOption.IGNORE_CASE
    )

    private val locationRegex = Regex(
        pattern = "\\b(?:i live in|i am from|i'm from|my city is|my hometown is)\\s+([^.!?\n]{2,56})",
        option = RegexOption.IGNORE_CASE
    )

    private val preferenceRegex = Regex(
        pattern = "\\b(?:i prefer|always reply in|always respond in|please reply in|my favorite|my favourite|i like|i love)\\s+([^.!?\n]{3,90})",
        option = RegexOption.IGNORE_CASE
    )

    private val projectRegex = Regex(
        pattern = "\\b(?:my channel is|my youtube channel is|my app is|my project is|i am building|i'm building)\\s+([^.!?\n]{3,90})",
        option = RegexOption.IGNORE_CASE
    )

    fun extractCandidates(userMessage: String): List<ExtractedMemoryCandidate> {
        val raw = userMessage.trim()
        if (raw.length < 6 || raw.startsWith("/")) return emptyList()
        // Ignore pure questions unless they begin with an explicit "remember..." directive
        val explicitMatch = explicitRememberRegex.find(raw)
        if (explicitMatch != null) {
            val fact = sanitizeFact(explicitMatch.groupValues[1])
            if (fact.length >= 4) {
                return listOf(
                    ExtractedMemoryCandidate(
                        content = fact,
                        category = classifyCategory(fact)
                    )
                )
            }
        }

        if (raw.endsWith("?") && raw.length < 90) return emptyList()

        val found = linkedMapOf<String, ExtractedMemoryCandidate>()

        fun addIfValid(fact: String, category: String) {
            val cleaned = sanitizeFact(fact)
            if (cleaned.length in 5..180) {
                val key = cleaned.lowercase()
                if (key !in found) {
                    found[key] = ExtractedMemoryCandidate(cleaned, category)
                }
            }
        }

        myNameRegex.find(raw)?.let { m ->
            val name = m.groupValues[1].trim().trimEnd(',', '.', ';', '!', '?')
            if (name.length in 2..36 && !name.contains("?")) {
                addIfValid("User's name is $name", "Profile")
            }
        }

        locationRegex.find(raw)?.let { m ->
            val loc = trimClause(m.groupValues[1])
            if (loc.length in 2..50) {
                addIfValid("User is from / lives in $loc", "Profile")
            }
        }

        roleOrWorkRegex.find(raw)?.let { m ->
            val role = trimClause(m.groupValues[1])
            if (role.length in 3..72 && !isTransientMood(role)) {
                addIfValid("User works/studies as $role", "Work")
            }
        }

        projectRegex.find(raw)?.let { m ->
            val proj = trimClause(m.groupValues[1])
            if (proj.length in 3..84) {
                addIfValid("User's project/channel: $proj", "Project")
            }
        }

        preferenceRegex.find(raw)?.let { m ->
            val pref = trimClause(m.groupValues[1])
            if (pref.length in 3..84) {
                addIfValid("User preference: ${m.value.trim().trimEnd('.', ',', ';')}", "Preference")
            }
        }

        return found.values.take(2)
    }

    fun classifyCategory(fact: String): String {
        val lower = fact.lowercase()
        return when {
            lower.contains("name") || lower.contains("live") || lower.contains("from") || lower.contains("birthday") -> "Profile"
            lower.contains("prefer") || lower.contains("favorite") || lower.contains("favourite") ||
                lower.contains("telugu") || lower.contains("english") || lower.contains("tone") || lower.contains("style") -> "Preference"
            lower.contains("work") || lower.contains("developer") || lower.contains("student") || lower.contains("job") -> "Work"
            lower.contains("youtube") || lower.contains("channel") || lower.contains("app") || lower.contains("project") -> "Project"
            else -> "General"
        }
    }

    private fun trimClause(input: String): String {
        return input
            .substringBefore(" and i ")
            .substringBefore(" and my ")
            .substringBefore(" but ")
            .substringBefore("\n")
            .trim()
            .trimEnd('.', ',', ';', '!', '?')
    }

    private fun sanitizeFact(input: String): String {
        return input
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd(',', ';')
            .take(180)
    }

    private fun isTransientMood(text: String): Boolean {
        val lower = text.lowercase()
        val transientWords = listOf("tired", "bored", "hungry", "busy", "happy", "sad", "sorry", "ready", "confused", "trying", "asking", "looking for")
        return transientWords.any { lower.startsWith(it) || lower == it }
    }
}
