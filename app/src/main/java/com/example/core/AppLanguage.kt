package com.example.core

import androidx.compose.runtime.staticCompositionLocalOf

enum class UiLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    TELUGU("te", "తెలుగు (Telugu)")
}

enum class OutputLanguage(val displayName: String) {
    AUTO("Auto (Telugu + English)"),
    ENGLISH("English"),
    TELUGU("Telugu (తెలుగు)"),
    BILINGUAL("Bilingual (Telugu + English)")
}

data class LocalizedCopy(
    val appTitle: String,
    val developerTag: String,
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val searchPlaceholder: String,
    val aiAssistantCta: String,
    val aiAssistantDesc: String,
    val featuredTools: String,
    val recentlyUsed: String,
    val popularTools: String,
    val imageTools: String,
    val audioTools: String,
    val creatorTools: String,
    val documentTools: String,
    val navHome: String,
    val navTools: String,
    val navChat: String,
    val navHistory: String,
    val navSettings: String,
    val newChat: String,
    val typeMessage: String,
    val setupRequired: String,
    val openSettings: String,
    val offlineBadge: String,
    val onlineAiBadge: String
)

val EnglishCopy = LocalizedCopy(
    appTitle = "Balu AI Tools",
    developerTag = "By Balu Jeswanth",
    welcomeTitle = "Welcome to Balu AI Tools",
    welcomeSubtitle = "AI workspace & offline creator utilities for Telugu and English",
    searchPlaceholder = "Search AI & offline tools…",
    aiAssistantCta = "Open AI Chat Assistant",
    aiAssistantDesc = "Telugu & English streaming chat via xKiro API",
    featuredTools = "Featured AI Tools",
    recentlyUsed = "Recently Used",
    popularTools = "Popular Tools",
    imageTools = "Image Tools",
    audioTools = "Audio Tools",
    creatorTools = "Creator Tools",
    documentTools = "Document & QR Tools",
    navHome = "Home",
    navTools = "AI Tools",
    navChat = "AI Chat",
    navHistory = "History",
    navSettings = "Settings",
    newChat = "New Chat",
    typeMessage = "Ask anything in Telugu or English…",
    setupRequired = "Provider Setup Required",
    openSettings = "Configure in Settings",
    offlineBadge = "Offline",
    onlineAiBadge = "AI"
)

val TeluguCopy = LocalizedCopy(
    appTitle = "Balu AI Tools",
    developerTag = "బాలు జశ్వంత్ (Balu Jeswanth)",
    welcomeTitle = "Balu AI Tools కు స్వాగతం",
    welcomeSubtitle = "తెలుగు మరియు ఇంగ్లీష్ కోసం AI & ఆఫ్‌లైన్ క్రియేటర్ టూల్స్",
    searchPlaceholder = "AI & ఆఫ్‌లైన్ టూల్స్ వెతకండి…",
    aiAssistantCta = "AI చాట్ అసిస్టెంట్ ప్రారంభించండి",
    aiAssistantDesc = "xKiro API ద్వారా తెలుగు & ఇంగ్లీష్ స్ట్రీమింగ్ చాట్",
    featuredTools = "ప్రముఖ AI టూల్స్",
    recentlyUsed = "ఇటీవల ఉపయోగించినవి",
    popularTools = "జనాదరణ పొందిన టూల్స్",
    imageTools = "ఇమేజ్ టూల్స్",
    audioTools = "ఆడియో టూల్స్",
    creatorTools = "క్రియేటర్ టూల్స్",
    documentTools = "డాక్యుమెంట్ & QR టూల్స్",
    navHome = "హోమ్",
    navTools = "AI టూల్స్",
    navChat = "AI చాట్",
    navHistory = "చరిత్ర",
    navSettings = "సెట్టింగ్స్",
    newChat = "కొత్త చాట్",
    typeMessage = "తెలుగు లేదా ఇంగ్లీష్‌లో అడగండి…",
    setupRequired = "ప్రొవైడర్ సెటప్ అవసరం",
    openSettings = "సెట్టింగ్స్‌లో సెట్ చేయండి",
    offlineBadge = "ఆఫ్‌లైన్",
    onlineAiBadge = "AI"
)

fun copyFor(language: UiLanguage): LocalizedCopy = when (language) {
    UiLanguage.ENGLISH -> EnglishCopy
    UiLanguage.TELUGU -> TeluguCopy
}

val LocalAppCopy = staticCompositionLocalOf { EnglishCopy }
