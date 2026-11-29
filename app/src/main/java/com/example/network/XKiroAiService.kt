package com.example.network

import android.content.Context
import com.example.core.NetworkUtils
import com.example.domain.AiProviderConfig
import com.example.domain.AiStreamEvent
import com.example.domain.ChatPromptMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Centralized OpenAI-compatible AI API service for xKiro and custom compatible endpoints.
 * Supports real-time SSE streaming, cancellation, model discovery (/models), retry on transient
 * failures, and strict credential safety (never logs keys or exposes tokens in errors).
 */
class XKiroAiService(
    private val context: Context,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient()
) {

    /**
     * Fetches supported model IDs from GET {baseUrl}/models.
     * Never invents or hardcodes fake model IDs.
     */
    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Enter your API key first to fetch supported models.")
                )
            }
            val validatedUrl = NetworkUtils.validateSecureApiUrl(baseUrl).getOrElse {
                return@withContext Result.failure(it)
            }
            if (!NetworkUtils.isNetworkAvailable(context)) {
                return@withContext Result.failure(
                    IOException("No internet connection. Please reconnect and try again.")
                )
            }

            val request = Request.Builder()
                .url("$validatedUrl/models")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException(mapHttpError(response.code, rawBody, apiKey))
                        )
                    }
                    val models = parseModelIds(rawBody)
                    if (models.isEmpty()) {
                        Result.failure(
                            IOException("Provider returned no model list. You can enter a Model ID manually.")
                        )
                    } else {
                        Result.success(models)
                    }
                }
            } catch (e: UnknownHostException) {
                Result.failure(IOException("Could not reach API host. Check your Base URL and internet connection."))
            } catch (e: SocketTimeoutException) {
                Result.failure(IOException("Connection timed out while fetching models."))
            } catch (e: Exception) {
                val safeMsg = NetworkUtils.redactSensitive(e.message ?: "Failed to fetch models.", listOf(apiKey))
                Result.failure(IOException(safeMsg))
            }
        }

    /**
     * Streams chat completions via OpenAI-compatible POST {baseUrl}/chat/completions with SSE.
     * Cancelling the collecting coroutine immediately cancels the underlying OkHttp Call.
     */
    fun streamChatCompletion(
        config: AiProviderConfig,
        messages: List<ChatPromptMessage>,
        temperature: Double = 0.7
    ): Flow<AiStreamEvent> = callbackFlow {
        val validationError = validateConfig(config)
        if (validationError != null) {
            trySend(AiStreamEvent.Error(validationError, isConfigIssue = true))
            close()
            return@callbackFlow
        }

        if (!NetworkUtils.isNetworkAvailable(context)) {
            trySend(
                AiStreamEvent.Error(
                    "No internet connection. Online AI tools require internet, while offline tools remain available."
                )
            )
            close()
            return@callbackFlow
        }

        val validatedUrl = NetworkUtils.validateSecureApiUrl(config.baseUrl).getOrElse {
            trySend(AiStreamEvent.Error(it.message ?: "Invalid API Base URL.", isConfigIssue = true))
            close()
            return@callbackFlow
        }

        val payload = buildChatPayload(config.modelId, messages, stream = true, temperature = temperature)
        val request = Request.Builder()
            .url("$validatedUrl/chat/completions")
            .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream, application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val activeCallRef = AtomicReference<Call?>(null)

        var attempt = 0
        val maxAttempts = 2
        var finished = false

        while (attempt < maxAttempts && !finished) {
            attempt++
            val call = okHttpClient.newCall(request)
            activeCallRef.set(call)
            var emittedAnyToken = false

            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val errBody = response.body?.string().orEmpty()
                        val shouldRetry = response.code in listOf(502, 503, 504) && attempt < maxAttempts
                        if (shouldRetry) {
                            delay(900L * attempt)
                        } else {
                            trySend(
                                AiStreamEvent.Error(
                                    mapHttpError(response.code, errBody, config.apiKey),
                                    isConfigIssue = response.code in listOf(401, 403, 404)
                                )
                            )
                            finished = true
                        }
                    } else {
                        val contentType = response.header("Content-Type").orEmpty().lowercase()
                        val body = response.body
                        if (body == null) {
                            trySend(AiStreamEvent.Error("Empty response received from AI provider."))
                            finished = true
                        } else if (!contentType.contains("text/event-stream")) {
                            // Some compatible endpoints return a single JSON completion even when stream=true
                            val jsonText = body.string()
                            val singleContent = parseNonStreamingContent(jsonText)
                            if (singleContent != null) {
                                trySend(AiStreamEvent.Delta(singleContent))
                                trySend(AiStreamEvent.Completed)
                            } else {
                                trySend(AiStreamEvent.Error("Unexpected response format from AI provider."))
                            }
                            finished = true
                        } else {
                            val source = body.source()
                            while (!source.exhausted()) {
                                val line = source.readUtf8Line() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isEmpty() || trimmed.startsWith(":")) continue
                                if (trimmed.startsWith("data:")) {
                                    val data = trimmed.removePrefix("data:").trim()
                                    if (data == "[DONE]") {
                                        break
                                    }
                                    val delta = parseStreamDelta(data)
                                    if (!delta.isNullOrEmpty()) {
                                        emittedAnyToken = true
                                        trySend(AiStreamEvent.Delta(delta))
                                    }
                                }
                            }
                            trySend(AiStreamEvent.Completed)
                            finished = true
                        }
                    }
                }
            } catch (e: IOException) {
                if (call.isCanceled()) {
                    finished = true
                } else if (!emittedAnyToken && attempt < maxAttempts && e is SocketTimeoutException) {
                    delay(800L * attempt)
                } else {
                    val friendly = when (e) {
                        is UnknownHostException -> "Unable to reach AI server. Check your Base URL and network."
                        is SocketTimeoutException -> "Request timed out. Please retry."
                        else -> NetworkUtils.redactSensitive(
                            e.message ?: "Network error while contacting AI provider.",
                            listOf(config.apiKey)
                        )
                    }
                    trySend(AiStreamEvent.Error(friendly))
                    finished = true
                }
            } catch (e: Exception) {
                val safeMsg = NetworkUtils.redactSensitive(
                    e.message ?: "Unexpected error while streaming response.",
                    listOf(config.apiKey)
                )
                trySend(AiStreamEvent.Error(safeMsg))
                finished = true
            }
        }

        close()
        awaitClose {
            activeCallRef.get()?.cancel()
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Reusable single-shot completion helper used by AI text tools.
     */
    suspend fun generateText(
        config: AiProviderConfig,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.7
    ): Result<String> = withContext(Dispatchers.IO) {
        val validationError = validateConfig(config)
        if (validationError != null) {
            return@withContext Result.failure(IllegalStateException(validationError))
        }
        if (!NetworkUtils.isNetworkAvailable(context)) {
            return@withContext Result.failure(
                IOException("No internet connection. Please connect to the internet to run AI tools.")
            )
        }
        val validatedUrl = NetworkUtils.validateSecureApiUrl(config.baseUrl).getOrElse {
            return@withContext Result.failure(it)
        }

        val messages = listOf(
            ChatPromptMessage("system", systemPrompt),
            ChatPromptMessage("user", userPrompt)
        )
        val payload = buildChatPayload(config.modelId, messages, stream = false, temperature = temperature)
        val request = Request.Builder()
            .url("$validatedUrl/chat/completions")
            .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var lastError: Exception? = null
        repeat(2) { attempt ->
            try {
                okHttpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        if (response.code in listOf(502, 503, 504) && attempt == 0) {
                            delay(900L)
                            return@use
                        }
                        return@withContext Result.failure(
                            IOException(mapHttpError(response.code, rawBody, config.apiKey))
                        )
                    }
                    val content = parseNonStreamingContent(rawBody)
                    if (content.isNullOrBlank()) {
                        return@withContext Result.failure(
                            IOException("AI provider returned an empty response.")
                        )
                    }
                    return@withContext Result.success(content.trim())
                }
            } catch (e: SocketTimeoutException) {
                lastError = IOException("AI request timed out. Please retry.")
                if (attempt == 0) delay(900L)
            } catch (e: UnknownHostException) {
                return@withContext Result.failure(
                    IOException("Unable to reach AI server. Check your Base URL and internet connection.")
                )
            } catch (e: Exception) {
                val safeMsg = NetworkUtils.redactSensitive(
                    e.message ?: "Request failed.",
                    listOf(config.apiKey)
                )
                return@withContext Result.failure(IOException(safeMsg))
            }
        }
        Result.failure(lastError ?: IOException("AI request failed after retry."))
    }

    private fun validateConfig(config: AiProviderConfig): String? {
        if (config.baseUrl.isBlank()) {
            return "API Base URL is not set. Configure xKiro API in Settings."
        }
        if (config.apiKey.isBlank()) {
            return "API Key is missing. Add your xKiro API key in Settings to use AI features."
        }
        if (config.modelId.isBlank()) {
            return "No Model ID selected. Fetch supported models or enter a Model ID in Settings."
        }
        return null
    }

    private fun buildChatPayload(
        modelId: String,
        messages: List<ChatPromptMessage>,
        stream: Boolean,
        temperature: Double
    ): String {
        val msgArray = JSONArray()
        for (msg in messages) {
            msgArray.put(
                JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                }
            )
        }
        return JSONObject().apply {
            put("model", modelId.trim())
            put("messages", msgArray)
            put("stream", stream)
            put("temperature", temperature)
        }.toString()
    }

    private fun parseModelIds(rawJson: String): List<String> {
        return try {
            val root = JSONObject(rawJson)
            val data = root.optJSONArray("data") ?: return emptyList()
            val list = mutableListOf<String>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i)
                val id = obj?.optString("id")?.trim().orEmpty()
                if (id.isNotEmpty()) list.add(id)
            }
            list.distinct().sorted()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseStreamDelta(dataJson: String): String? {
        return try {
            val root = JSONObject(dataJson)
            val choices = root.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val first = choices.optJSONObject(0) ?: return null
            val delta = first.optJSONObject("delta")
            if (delta != null && delta.has("content") && !delta.isNull("content")) {
                delta.optString("content")
            } else {
                val msg = first.optJSONObject("message")
                if (msg != null && msg.has("content") && !msg.isNull("content")) {
                    msg.optString("content")
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseNonStreamingContent(rawJson: String): String? {
        return try {
            val root = JSONObject(rawJson)
            val choices = root.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val first = choices.optJSONObject(0) ?: return null
            val message = first.optJSONObject("message")
            message?.optString("content")?.takeIf { it.isNotBlank() }
                ?: first.optString("text").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapHttpError(code: Int, rawBody: String, apiKey: String): String {
        val providerMsg = try {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("message")
        } catch (_: Exception) {
            ""
        }.orEmpty().trim()

        val safeDetail = NetworkUtils.redactSensitive(providerMsg, listOf(apiKey))
            .take(180)

        return when (code) {
            401, 403 -> "Invalid API key or unauthorized access (HTTP $code). Verify your API key in Settings."
            404 -> "Model or endpoint not found (HTTP 404). Check your Base URL and Model ID in Settings."
            429 -> "Rate limit exceeded (HTTP 429). Please wait a moment before retrying."
            in 400..499 -> {
                if (safeDetail.isNotEmpty()) "Request rejected (HTTP $code): $safeDetail"
                else "Invalid request or unsupported model (HTTP $code). Check your Model ID in Settings."
            }
            in 500..599 -> "AI provider service error (HTTP $code). Please retry shortly."
            else -> "AI request failed (HTTP $code)."
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
