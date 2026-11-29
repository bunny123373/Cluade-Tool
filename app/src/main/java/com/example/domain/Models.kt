package com.example.domain

import com.example.core.OutputLanguage
import com.example.core.UiLanguage

data class AiProviderConfig(
    val baseUrl: String = "https://api.xkiro.com/v1",
    val apiKey: String = "",
    val modelId: String = ""
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelId.isNotBlank()
}

data class ImageProviderConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val modelId: String = ""
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelId.isNotBlank()
}

data class BgRemovalProviderConfig(
    val endpointUrl: String = "",
    val apiKey: String = "",
    val authHeaderName: String = "X-Api-Key",
    val useBearerPrefix: Boolean = false
) {
    val isConfigured: Boolean
        get() = endpointUrl.isNotBlank() && apiKey.isNotBlank()
}

enum class ChatEngineMode(val label: String) {
    CLOUD_XKIRO("Cloud xKiro"),
    LOCAL_LITERT("On-Device Local")
}

enum class LocalBackendPreference(val label: String) {
    AUTO_GPU("Auto (GPU -> CPU)"),
    CPU("CPU Only")
}

data class AppSettings(
    val darkTheme: Boolean = false,
    val uiLanguage: UiLanguage = UiLanguage.ENGLISH,
    val defaultOutputLanguage: OutputLanguage = OutputLanguage.AUTO,
    val privacyScreenShield: Boolean = false,
    val privateModeNoHistory: Boolean = false,
    val chatEngineMode: ChatEngineMode = ChatEngineMode.CLOUD_XKIRO,
    val activeLocalModelId: String = "",
    val localBackendPreference: LocalBackendPreference = LocalBackendPreference.AUTO_GPU,
    val lastSeenVersionCode: Int = 0,
    val hasHuggingFaceToken: Boolean = false,
    val aiConfig: AiProviderConfig = AiProviderConfig(),
    val imageConfig: ImageProviderConfig = ImageProviderConfig(),
    val bgRemovalConfig: BgRemovalProviderConfig = BgRemovalProviderConfig()
)

data class ChatPromptMessage(
    val role: String,
    val content: String
)

data class ParsedOutputSection(
    val heading: String,
    val body: String
)

sealed class AiStreamEvent {
    data class Delta(val text: String) : AiStreamEvent()
    data object Completed : AiStreamEvent()
    data class Error(val userMessage: String, val isConfigIssue: Boolean = false) : AiStreamEvent()
}
