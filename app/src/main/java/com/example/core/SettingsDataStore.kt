package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.AiProviderConfig
import com.example.domain.AppSettings
import com.example.domain.BgRemovalProviderConfig
import com.example.domain.ChatEngineMode
import com.example.domain.ImageProviderConfig
import com.example.domain.LocalBackendPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "balu_ai_tools_settings"
)

class SettingsDataStore(
    context: Context,
    private val secretStore: SecretStore
) {
    private val dataStore = context.settingsDataStore
    private val secretVersion = MutableStateFlow(0L)

    val settingsFlow: Flow<AppSettings> = combine(
        dataStore.data,
        secretVersion
    ) { prefs, _ ->
        val uiLang = UiLanguage.entries.firstOrNull {
            it.code == prefs[KEY_UI_LANGUAGE]
        } ?: UiLanguage.ENGLISH

        val outputLang = OutputLanguage.entries.firstOrNull {
            it.name == prefs[KEY_OUTPUT_LANGUAGE]
        } ?: OutputLanguage.AUTO

        val storedXkiroKey = secretStore.getSecret(AndroidKeystoreSecretStore.KEY_XKIRO_API)
        val envFallbackKey = BuildConfig.XKIRO_API_KEY
            .trim()
            .takeIf { it.isNotEmpty() && it != PLACEHOLDER_XKIRO_KEY }
            .orEmpty()
        val resolvedXkiroBaseUrl = prefs[KEY_XKIRO_BASE_URL]?.ifBlank { null } ?: DEFAULT_XKIRO_BASE_URL
        val resolvedXkiroApiKey = storedXkiroKey.ifBlank { envFallbackKey }

        val storedImageKey = secretStore.getSecret(AndroidKeystoreSecretStore.KEY_IMAGE_API)
        val resolvedImageBaseUrl = prefs[KEY_IMAGE_BASE_URL]?.ifBlank { null } ?: resolvedXkiroBaseUrl
        val rawStoredImageModel = prefs[KEY_IMAGE_MODEL_ID]?.trim().orEmpty()
        val resolvedImageModel = when {
            rawStoredImageModel.isEmpty() -> DEFAULT_IMAGE_MODEL_ID
            rawStoredImageModel.equals("sensenova", ignoreCase = true) -> DEFAULT_IMAGE_MODEL_ID
            rawStoredImageModel.equals("sensenova ui.5 lite", ignoreCase = true) -> DEFAULT_IMAGE_MODEL_ID
            rawStoredImageModel.equals("sensenova u1.5 lite", ignoreCase = true) -> DEFAULT_IMAGE_MODEL_ID
            else -> rawStoredImageModel
        }

        val engineMode = ChatEngineMode.entries.firstOrNull {
            it.name == prefs[KEY_CHAT_ENGINE_MODE]
        } ?: ChatEngineMode.CLOUD_XKIRO

        val backendPref = LocalBackendPreference.entries.firstOrNull {
            it.name == prefs[KEY_LOCAL_BACKEND_PREF]
        } ?: LocalBackendPreference.AUTO_GPU

        val hfTokenPresent = secretStore.getSecret(AndroidKeystoreSecretStore.KEY_HF_TOKEN).isNotBlank()

        AppSettings(
            darkTheme = prefs[KEY_DARK_THEME] ?: false,
            uiLanguage = uiLang,
            defaultOutputLanguage = outputLang,
            privacyScreenShield = prefs[KEY_PRIVACY_SCREEN_SHIELD] ?: false,
            privateModeNoHistory = prefs[KEY_PRIVATE_MODE_NO_HISTORY] ?: false,
            chatEngineMode = engineMode,
            activeLocalModelId = prefs[KEY_ACTIVE_LOCAL_MODEL_ID].orEmpty(),
            localBackendPreference = backendPref,
            lastSeenVersionCode = prefs[KEY_LAST_SEEN_VERSION_CODE] ?: 0,
            hasHuggingFaceToken = hfTokenPresent,
            aiConfig = AiProviderConfig(
                baseUrl = resolvedXkiroBaseUrl,
                apiKey = resolvedXkiroApiKey,
                modelId = prefs[KEY_XKIRO_MODEL_ID] ?: ""
            ),
            imageConfig = ImageProviderConfig(
                baseUrl = resolvedImageBaseUrl,
                apiKey = storedImageKey.ifBlank { resolvedXkiroApiKey },
                modelId = resolvedImageModel
            ),
            bgRemovalConfig = BgRemovalProviderConfig(
                endpointUrl = prefs[KEY_BG_ENDPOINT_URL] ?: "",
                apiKey = secretStore.getSecret(AndroidKeystoreSecretStore.KEY_BG_REMOVAL_API),
                authHeaderName = prefs[KEY_BG_AUTH_HEADER] ?: "X-Api-Key",
                useBearerPrefix = prefs[KEY_BG_USE_BEARER] ?: false
            )
        )
    }

    val savedModelsFlow: Flow<List<String>> = dataStore.data.map { prefs ->
        prefs[KEY_CACHED_MODELS]
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    suspend fun isPrivateModeNoHistory(): Boolean =
        dataStore.data.map { it[KEY_PRIVATE_MODE_NO_HISTORY] ?: false }.first()

    suspend fun setDarkTheme(enabled: Boolean) {
        dataStore.edit { it[KEY_DARK_THEME] = enabled }
    }

    suspend fun setUiLanguage(language: UiLanguage) {
        dataStore.edit { it[KEY_UI_LANGUAGE] = language.code }
    }

    suspend fun setDefaultOutputLanguage(language: OutputLanguage) {
        dataStore.edit { it[KEY_OUTPUT_LANGUAGE] = language.name }
    }

    suspend fun setPrivacyScreenShield(enabled: Boolean) {
        dataStore.edit { it[KEY_PRIVACY_SCREEN_SHIELD] = enabled }
    }

    suspend fun setPrivateModeNoHistory(enabled: Boolean) {
        dataStore.edit { it[KEY_PRIVATE_MODE_NO_HISTORY] = enabled }
    }

    suspend fun saveAiConfig(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        preserveExistingKeyIfBlank: Boolean = true
    ) {
        val sanitizedUrl = baseUrl.trim().trimEnd('/').ifEmpty { DEFAULT_XKIRO_BASE_URL }
        if (apiKey.isNotBlank() || !preserveExistingKeyIfBlank) {
            secretStore.putSecret(AndroidKeystoreSecretStore.KEY_XKIRO_API, apiKey)
        }
        dataStore.edit {
            it[KEY_XKIRO_BASE_URL] = sanitizedUrl
            it[KEY_XKIRO_MODEL_ID] = modelId.trim()
        }
        secretVersion.value = System.nanoTime()
    }

    suspend fun clearXkiroApiKey() {
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_XKIRO_API)
        secretVersion.value = System.nanoTime()
    }

    suspend fun saveSelectedModel(modelId: String) {
        dataStore.edit { it[KEY_XKIRO_MODEL_ID] = modelId.trim() }
    }

    suspend fun saveSelectedImageModel(modelId: String) {
        dataStore.edit { it[KEY_IMAGE_MODEL_ID] = modelId.trim().ifEmpty { DEFAULT_IMAGE_MODEL_ID } }
    }

    suspend fun saveCachedModels(models: List<String>) {
        dataStore.edit { it[KEY_CACHED_MODELS] = models.distinct().joinToString("\n") }
    }

    suspend fun saveImageConfig(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        preserveExistingKeyIfBlank: Boolean = true
    ) {
        if (apiKey.isNotBlank() || !preserveExistingKeyIfBlank) {
            secretStore.putSecret(AndroidKeystoreSecretStore.KEY_IMAGE_API, apiKey)
        }
        dataStore.edit {
            it[KEY_IMAGE_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[KEY_IMAGE_MODEL_ID] = modelId.trim().ifEmpty { DEFAULT_IMAGE_MODEL_ID }
        }
        secretVersion.value = System.nanoTime()
    }

    suspend fun clearImageApiKey() {
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_IMAGE_API)
        secretVersion.value = System.nanoTime()
    }

    suspend fun saveBgRemovalConfig(
        endpointUrl: String,
        apiKey: String,
        authHeaderName: String,
        useBearerPrefix: Boolean,
        preserveExistingKeyIfBlank: Boolean = true
    ) {
        if (apiKey.isNotBlank() || !preserveExistingKeyIfBlank) {
            secretStore.putSecret(AndroidKeystoreSecretStore.KEY_BG_REMOVAL_API, apiKey)
        }
        dataStore.edit {
            it[KEY_BG_ENDPOINT_URL] = endpointUrl.trim()
            it[KEY_BG_AUTH_HEADER] = authHeaderName.trim().ifEmpty { "X-Api-Key" }
            it[KEY_BG_USE_BEARER] = useBearerPrefix
        }
        secretVersion.value = System.nanoTime()
    }

    suspend fun clearBgRemovalApiKey() {
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_BG_REMOVAL_API)
        secretVersion.value = System.nanoTime()
    }

    suspend fun setChatEngineMode(mode: ChatEngineMode) {
        dataStore.edit { it[KEY_CHAT_ENGINE_MODE] = mode.name }
    }

    suspend fun setActiveLocalModelId(modelId: String) {
        dataStore.edit { it[KEY_ACTIVE_LOCAL_MODEL_ID] = modelId.trim() }
    }

    suspend fun setLocalBackendPreference(pref: LocalBackendPreference) {
        dataStore.edit { it[KEY_LOCAL_BACKEND_PREF] = pref.name }
    }

    suspend fun setLastSeenVersionCode(versionCode: Int) {
        dataStore.edit { it[KEY_LAST_SEEN_VERSION_CODE] = versionCode }
    }

    fun getHuggingFaceToken(): String = secretStore.getSecret(AndroidKeystoreSecretStore.KEY_HF_TOKEN)

    fun saveHuggingFaceToken(token: String) {
        secretStore.putSecret(AndroidKeystoreSecretStore.KEY_HF_TOKEN, token)
        secretVersion.value = System.nanoTime()
    }

    fun clearHuggingFaceToken() {
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_HF_TOKEN)
        secretVersion.value = System.nanoTime()
    }

    suspend fun wipeAllStoredApiKeys() {
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_XKIRO_API)
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_IMAGE_API)
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_BG_REMOVAL_API)
        secretStore.clearSecret(AndroidKeystoreSecretStore.KEY_HF_TOKEN)
        secretVersion.value = System.nanoTime()
    }

    companion object {
        const val DEFAULT_XKIRO_BASE_URL = "https://api.xkiro.com/v1"
        const val DEFAULT_IMAGE_MODEL_ID = "sensenova/sensenova-u1.5-lite"
        private const val PLACEHOLDER_XKIRO_KEY = "MY_XKIRO_API_KEY"

        private val KEY_DARK_THEME = booleanPreferencesKey("claude_dark_theme_v3")
        private val KEY_UI_LANGUAGE = stringPreferencesKey("ui_language")
        private val KEY_OUTPUT_LANGUAGE = stringPreferencesKey("output_language")
        private val KEY_PRIVACY_SCREEN_SHIELD = booleanPreferencesKey("privacy_screen_shield_v2")
        private val KEY_PRIVATE_MODE_NO_HISTORY = booleanPreferencesKey("private_mode_no_history")
        private val KEY_CHAT_ENGINE_MODE = stringPreferencesKey("chat_engine_mode")
        private val KEY_ACTIVE_LOCAL_MODEL_ID = stringPreferencesKey("active_local_model_id")
        private val KEY_LOCAL_BACKEND_PREF = stringPreferencesKey("local_backend_pref")
        private val KEY_LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        private val KEY_XKIRO_BASE_URL = stringPreferencesKey("xkiro_base_url")
        private val KEY_XKIRO_MODEL_ID = stringPreferencesKey("xkiro_model_id")
        private val KEY_CACHED_MODELS = stringPreferencesKey("cached_models")
        private val KEY_IMAGE_BASE_URL = stringPreferencesKey("image_base_url")
        private val KEY_IMAGE_MODEL_ID = stringPreferencesKey("image_model_id")
        private val KEY_BG_ENDPOINT_URL = stringPreferencesKey("bg_endpoint_url")
        private val KEY_BG_AUTH_HEADER = stringPreferencesKey("bg_auth_header")
        private val KEY_BG_USE_BEARER = booleanPreferencesKey("bg_use_bearer")
    }
}
