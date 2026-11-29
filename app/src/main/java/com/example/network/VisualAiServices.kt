package com.example.network

import android.content.Context
import android.util.Base64
import com.example.core.NetworkUtils
import com.example.core.SettingsDataStore
import com.example.domain.BgRemovalProviderConfig
import com.example.domain.ImageProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class ImageModelCheckResult(
    val isApiKeyValid: Boolean,
    val isModelVerified: Boolean,
    val requestedModelId: String,
    val resolvedModelId: String,
    val imageModels: List<String>,
    val totalModelsCount: Int,
    val message: String
)

sealed class ParsedImageApiResponse {
    data class ReadyBase64(val base64: String) : ParsedImageApiResponse()
    data class ReadyUrl(val url: String) : ParsedImageApiResponse()
    data class PendingJob(val jobId: String, val status: String) : ParsedImageApiResponse()
    data class FailedJob(val status: String, val reason: String) : ParsedImageApiResponse()
    data object Empty : ParsedImageApiResponse()
}

/**
 * Pure helper for normalizing xKiro / SenseNova image model IDs and parsing both
 * synchronous OpenAI-style responses and asynchronous xKiro image job responses.
 */
object ImageModelResolver {
    const val DEFAULT_SENSENOVA_MODEL_ID = SettingsDataStore.DEFAULT_IMAGE_MODEL_ID
    val KNOWN_XKIRO_IMAGE_MODELS = listOf(
        DEFAULT_SENSENOVA_MODEL_ID,
        "openai/gpt-image-2.5"
    )

    private val imageModelKeywords = listOf(
        "sensenova",
        "image",
        "flux",
        "dall",
        "imagen",
        "sdxl",
        "stable-diffusion",
        "ideogram",
        "recraft"
    )

    fun normalizeImageModelId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT_SENSENOVA_MODEL_ID
        val collapsed = trimmed.lowercase()
            .replace("_", "-")
            .replace(" ", "-")
            .replace(Regex("-+"), "-")
        return when {
            collapsed == "sensenova" -> DEFAULT_SENSENOVA_MODEL_ID
            collapsed == "sensenova-u1.5-lite" -> DEFAULT_SENSENOVA_MODEL_ID
            collapsed == "sensenova-ui.5-lite" -> DEFAULT_SENSENOVA_MODEL_ID
            collapsed == "sensenova/sensenova-ui.5-lite" -> DEFAULT_SENSENOVA_MODEL_ID
            collapsed.contains("sensenova") &&
                (collapsed.contains("u1.5") || collapsed.contains("ui.5")) &&
                collapsed.contains("lite") -> DEFAULT_SENSENOVA_MODEL_ID
            else -> trimmed
        }
    }

    fun matchModelFromCatalog(
        requestedModelId: String,
        availableModels: List<String>
    ): Pair<String, Boolean> {
        val normalized = normalizeImageModelId(requestedModelId)
        if (availableModels.isEmpty()) return normalized to false

        val exact = availableModels.firstOrNull { it.equals(normalized, ignoreCase = true) }
        if (exact != null) return exact to true

        val rawExact = availableModels.firstOrNull { it.equals(requestedModelId.trim(), ignoreCase = true) }
        if (rawExact != null) return rawExact to true

        if (normalized.contains("sensenova", ignoreCase = true)) {
            val senseNovaLite = availableModels.firstOrNull { id ->
                val lower = id.lowercase()
                lower.contains("sensenova") && (lower.contains("u1.5") || lower.contains("ui.5") || lower.contains("lite"))
            }
            if (senseNovaLite != null) return senseNovaLite to true

            val anySenseNova = availableModels.firstOrNull { it.contains("sensenova", ignoreCase = true) }
            if (anySenseNova != null) return anySenseNova to true
        }

        return normalized to false
    }

    fun extractImageModels(availableModels: List<String>): List<String> {
        val discovered = availableModels.filter { id ->
            val lower = id.lowercase()
            imageModelKeywords.any { kw -> lower.contains(kw) }
        }
        return (listOf(DEFAULT_SENSENOVA_MODEL_ID) + discovered + KNOWN_XKIRO_IMAGE_MODELS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun parseImageApiJson(rawJson: String): ParsedImageApiResponse {
        if (rawJson.isBlank()) return ParsedImageApiResponse.Empty
        val root = JSONObject(rawJson)

        val status = root.optString("status").trim().lowercase()
        val jobId = root.optString("id").trim()
            .ifEmpty { root.optString("job_id").trim() }
            .ifEmpty { root.optString("task_id").trim() }

        if (status in setOf("failed", "blocked", "error", "cancelled", "canceled", "rejected")) {
            val reason = root.optJSONObject("error")?.optString("message").orEmpty().trim()
                .ifEmpty { root.optString("error").takeIf { !it.startsWith("{") }.orEmpty().trim() }
                .ifEmpty { root.optString("message").trim() }
                .ifEmpty { root.optString("reason").trim() }
                .ifEmpty { "Image generation $status on provider." }
            return ParsedImageApiResponse.FailedJob(status = status, reason = reason)
        }

        // Check standard OpenAI/xKiro data[], images[], output[] arrays and top-level fields
        val firstObj = root.optJSONArray("data")?.optJSONObject(0)
            ?: root.optJSONArray("images")?.optJSONObject(0)
            ?: root.optJSONArray("output")?.optJSONObject(0)
            ?: root.optJSONObject("result")?.optJSONArray("data")?.optJSONObject(0)

        val rawB64 = firstObj?.optString("b64_json").orEmpty().trim()
            .ifEmpty { firstObj?.optString("b64").orEmpty().trim() }
            .ifEmpty { firstObj?.optString("base64").orEmpty().trim() }
            .ifEmpty { root.optString("b64_json").trim() }

        if (rawB64.isNotEmpty()) {
            return ParsedImageApiResponse.ReadyBase64(rawB64)
        }

        val rawUrl = firstObj?.optString("url").orEmpty().trim()
            .ifEmpty { firstObj?.optString("image_url").orEmpty().trim() }
            .ifEmpty { root.optString("url").trim() }
            .ifEmpty { root.optString("image_url").trim() }
            .ifEmpty {
                val arr = root.optJSONArray("images") ?: root.optJSONArray("output")
                if (arr != null && arr.length() > 0 && arr.optString(0).startsWith("http", ignoreCase = true)) {
                    arr.optString(0).trim()
                } else ""
            }

        if (rawUrl.isNotEmpty()) {
            return ParsedImageApiResponse.ReadyUrl(rawUrl)
        }

        // Async xKiro job queued/processing (202 Accepted or poll still running)
        if (jobId.isNotEmpty() && (status.isEmpty() || status in setOf("queued", "pending", "processing", "running", "in_progress", "created", "accepted"))) {
            return ParsedImageApiResponse.PendingJob(
                jobId = jobId,
                status = status.ifEmpty { "processing" }
            )
        }

        return ParsedImageApiResponse.Empty
    }
}

/**
 * AI Image Generation service integrated with xKiro (/v1/images/generations)
 * supporting SenseNova U1.5 Lite (sensenova/sensenova-u1.5-lite), async 202 job polling,
 * synchronous OpenAI-compatible responses, and live API key + model verification.
 * Never displays fake or placeholder generated images.
 */
class ImageGenerationService(
    private val context: Context,
    private val okHttpClient: OkHttpClient = XKiroAiService.defaultOkHttpClient()
) {
    /**
     * Checks the configured xKiro/Image API key and verifies whether the target
     * SenseNova U1.5 Lite model (or selected image model) is reachable on the provider.
     */
    suspend fun checkApiKeyAndModel(
        config: ImageProviderConfig
    ): Result<ImageModelCheckResult> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("API key is missing. Add your xKiro API key in Settings (or AI Studio Secrets as XKIRO_API_KEY).")
            )
        }
        if (!NetworkUtils.isNetworkAvailable(context)) {
            return@withContext Result.failure(IOException("No internet connection."))
        }
        val validatedUrl = NetworkUtils.validateSecureApiUrl(
            config.baseUrl.ifBlank { SettingsDataStore.DEFAULT_XKIRO_BASE_URL }
        ).getOrElse {
            return@withContext Result.failure(it)
        }

        val normalizedRequested = ImageModelResolver.normalizeImageModelId(config.modelId)
        val trimmedKey = config.apiKey.trim()

        val modelsReq = Request.Builder()
            .url("$validatedUrl/models")
            .addHeader("Authorization", "Bearer $trimmedKey")
            .addHeader("Accept", "application/json")
            .get()
            .build()

        try {
            val catalogModels = mutableListOf<String>()
            okHttpClient.newCall(modelsReq).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return@withContext Result.failure(
                        IOException("API key rejected by provider (HTTP ${response.code}). Verify your xKiro API key in Settings.")
                    )
                }
                if (!response.isSuccessful) {
                    val detail = extractSafeErrorDetail(rawBody, trimmedKey)
                    val msg = if (detail.isNotEmpty()) {
                        "Model check failed (HTTP ${response.code}): $detail"
                    } else {
                        "Provider returned HTTP ${response.code} while checking models."
                    }
                    return@withContext Result.failure(IOException(msg))
                }

                val root = runCatching { JSONObject(rawBody) }.getOrNull()
                val dataArray = root?.optJSONArray("data") ?: root?.optJSONArray("models")
                if (dataArray != null) {
                    for (i in 0 until dataArray.length()) {
                        val obj = dataArray.optJSONObject(i)
                        val id = obj?.optString("id").orEmpty().trim()
                            .ifEmpty { dataArray.optString(i).trim() }
                        if (id.isNotEmpty()) catalogModels += id
                    }
                }
            }

            val (resolvedModelId, foundInModelsList) = ImageModelResolver.matchModelFromCatalog(
                requestedModelId = normalizedRequested,
                availableModels = catalogModels
            )
            val imageCandidates = ImageModelResolver.extractImageModels(catalogModels)

            // Also probe GET /images/generations (xKiro recent jobs listing) to confirm image API auth
            var imageEndpointReachable = false
            val probeReq = Request.Builder()
                .url("$validatedUrl/images/generations")
                .addHeader("Authorization", "Bearer $trimmedKey")
                .addHeader("Accept", "application/json")
                .get()
                .build()
            runCatching {
                okHttpClient.newCall(probeReq).execute().use { probeResp ->
                    if (probeResp.code == 401 || probeResp.code == 403) {
                        return@withContext Result.failure(
                            IOException("API key is not authorized for /images/generations (HTTP ${probeResp.code}).")
                        )
                    }
                    imageEndpointReachable = probeResp.isSuccessful
                }
            }

            val statusMessage = when {
                foundInModelsList ->
                    "xKiro API key verified • Model '$resolvedModelId' confirmed in live catalog (${catalogModels.size} models)."
                imageEndpointReachable ->
                    "xKiro API key & image endpoint verified • Ready to generate with '$resolvedModelId'."
                else ->
                    "xKiro API key verified (${catalogModels.size} catalog models) • Ready to use '$resolvedModelId'."
            }

            Result.success(
                ImageModelCheckResult(
                    isApiKeyValid = true,
                    isModelVerified = foundInModelsList || imageEndpointReachable,
                    requestedModelId = config.modelId.trim(),
                    resolvedModelId = resolvedModelId,
                    imageModels = imageCandidates,
                    totalModelsCount = catalogModels.size,
                    message = statusMessage
                )
            )
        } catch (e: Exception) {
            val safeMsg = NetworkUtils.redactSensitive(
                e.message ?: "Unable to verify API key and model.",
                listOf(config.apiKey)
            )
            Result.failure(IOException(safeMsg))
        }
    }

    suspend fun generateImage(
        config: ImageProviderConfig,
        prompt: String,
        style: String,
        aspectRatio: String,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Image generation provider is not configured. Configure your xKiro API key in Settings (or XKIRO_API_KEY in AI Studio Secrets).")
            )
        }
        if (!NetworkUtils.isNetworkAvailable(context)) {
            return@withContext Result.failure(IOException("No internet connection."))
        }
        val validatedUrl = NetworkUtils.validateSecureApiUrl(config.baseUrl).getOrElse {
            return@withContext Result.failure(it)
        }

        val normalizedModel = ImageModelResolver.normalizeImageModelId(config.modelId)
        val trimmedKey = config.apiKey.trim()

        val size = when (aspectRatio) {
            "16:9" -> "1792x1024"
            "9:16" -> "1024x1792"
            else -> "1024x1024"
        }

        val combinedPrompt = if (style == "Default" || style.isBlank()) {
            prompt.trim()
        } else {
            "${prompt.trim()}, style: $style"
        }

        val bodyJson = JSONObject().apply {
            put("model", normalizedModel)
            put("prompt", combinedPrompt)
            put("n", 1)
            put("size", size)
        }.toString()

        onStatusUpdate("Submitting to xKiro ($normalizedModel)…")

        val request = Request.Builder()
            .url("$validatedUrl/images/generations")
            .addHeader("Authorization", "Bearer $trimmedKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        try {
            var parsed: ParsedImageApiResponse
            okHttpClient.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (!response.isSuccessful && response.code != 202) {
                    val rawErr = response.body?.string().orEmpty()
                    val safeDetail = extractSafeErrorDetail(rawErr, trimmedKey)
                    val msg = if (safeDetail.isNotEmpty()) {
                        "Image provider error (HTTP ${response.code}): $safeDetail"
                    } else {
                        "Image provider returned HTTP ${response.code}. Tap 'Check API Key & Model' to verify $normalizedModel."
                    }
                    return@withContext Result.failure(IOException(msg))
                }

                // Direct binary image response support
                if (contentType.startsWith("image/")) {
                    val bytes = response.body?.bytes()
                        ?: return@withContext Result.failure(IOException("Provider returned empty image bytes."))
                    val outFile = createPermanentImageFile()
                    outFile.writeBytes(bytes)
                    return@withContext Result.success(outFile)
                }

                val raw = response.body?.string().orEmpty()
                parsed = ImageModelResolver.parseImageApiJson(raw)
            }

            // Poll asynchronous xKiro image generation job (GET /v1/images/generations/{id})
            if (parsed is ParsedImageApiResponse.PendingJob) {
                var currentJob = parsed as ParsedImageApiResponse.PendingJob
                var attempt = 0
                val maxAttempts = 36 // Up to ~2 minutes with gentle backoff
                while (attempt < maxAttempts) {
                    attempt++
                    val waitMs = when {
                        attempt <= 3 -> 1500L
                        attempt <= 10 -> 2500L
                        else -> 4000L
                    }
                    onStatusUpdate("Generating with SenseNova U1.5 Lite (${currentJob.status}, check $attempt)…")
                    delay(waitMs)

                    val pollReq = Request.Builder()
                        .url("$validatedUrl/images/generations/${currentJob.jobId}")
                        .addHeader("Authorization", "Bearer $trimmedKey")
                        .addHeader("Accept", "application/json")
                        .get()
                        .build()

                    okHttpClient.newCall(pollReq).execute().use { pollResp ->
                        val pollBody = pollResp.body?.string().orEmpty()
                        if (!pollResp.isSuccessful && pollResp.code != 202) {
                            val safeDetail = extractSafeErrorDetail(pollBody, trimmedKey)
                            return@withContext Result.failure(
                                IOException(
                                    if (safeDetail.isNotEmpty()) "Image job error (HTTP ${pollResp.code}): $safeDetail"
                                    else "Image job polling failed (HTTP ${pollResp.code})."
                                )
                            )
                        }
                        parsed = ImageModelResolver.parseImageApiJson(pollBody)
                    }

                    when (val p = parsed) {
                        is ParsedImageApiResponse.PendingJob -> currentJob = p
                        is ParsedImageApiResponse.ReadyBase64,
                        is ParsedImageApiResponse.ReadyUrl,
                        is ParsedImageApiResponse.FailedJob -> break
                        is ParsedImageApiResponse.Empty -> {
                            return@withContext Result.failure(IOException("Provider returned an empty job status response."))
                        }
                    }
                }
            }

            val outFile = createPermanentImageFile()
            when (val finalResult = parsed) {
                is ParsedImageApiResponse.ReadyBase64 -> {
                    val cleaned = finalResult.base64.substringAfter("base64,", finalResult.base64)
                    val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                    outFile.writeBytes(bytes)
                    Result.success(outFile)
                }
                is ParsedImageApiResponse.ReadyUrl -> {
                    val rawUrl = finalResult.url
                    if (rawUrl.startsWith("data:image/", ignoreCase = true)) {
                        val cleaned = rawUrl.substringAfter("base64,", "")
                        if (cleaned.isBlank()) {
                            Result.failure(IOException("Invalid inline image data from provider."))
                        } else {
                            outFile.writeBytes(Base64.decode(cleaned, Base64.DEFAULT))
                            Result.success(outFile)
                        }
                    } else {
                        onStatusUpdate("Downloading generated image…")
                        val safeImageUrl = NetworkUtils.validateSecureApiUrl(rawUrl).getOrElse {
                            return@withContext Result.failure(IOException("Provider returned an insecure image URL."))
                        }
                        val downloadReq = Request.Builder().url(safeImageUrl).get().build()
                        okHttpClient.newCall(downloadReq).execute().use { imgResp ->
                            if (!imgResp.isSuccessful) {
                                return@withContext Result.failure(IOException("Failed to download generated image (HTTP ${imgResp.code})."))
                            }
                            val bytes = imgResp.body?.bytes()
                                ?: return@withContext Result.failure(IOException("Downloaded image was empty."))
                            outFile.writeBytes(bytes)
                            Result.success(outFile)
                        }
                    }
                }
                is ParsedImageApiResponse.FailedJob -> {
                    val safeReason = NetworkUtils.redactSensitive(finalResult.reason, listOf(trimmedKey)).take(200)
                    Result.failure(IOException("Image generation ${finalResult.status}: $safeReason"))
                }
                is ParsedImageApiResponse.PendingJob -> {
                    Result.failure(IOException("Image generation timed out while processing on xKiro. Please try again."))
                }
                is ParsedImageApiResponse.Empty -> {
                    Result.failure(IOException("Provider response did not include image bytes, URL, or job ID."))
                }
            }
        } catch (e: Exception) {
            val safeMsg = NetworkUtils.redactSensitive(
                e.message ?: "Image generation failed.",
                listOf(config.apiKey)
            )
            Result.failure(IOException(safeMsg))
        }
    }

    private fun createPermanentImageFile(): File {
        val dir = File(context.filesDir, "generated_images")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "sensenova_${System.currentTimeMillis()}.png")
    }

    private fun extractSafeErrorDetail(rawErr: String, apiKey: String): String {
        val detail = try {
            val root = JSONObject(rawErr)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("message")
                ?: root.optString("detail")
        } catch (_: Exception) {
            ""
        }.orEmpty().trim()
        return NetworkUtils.redactSensitive(detail, listOf(apiKey)).take(180)
    }
}

/**
 * Configurable Background Removal API service (compatible with remove.bg and custom
 * multipart background-removal endpoints returning transparent PNG bytes).
 * Never simulates or fakes background removal.
 */
class BackgroundRemovalService(
    private val context: Context,
    private val okHttpClient: OkHttpClient = XKiroAiService.defaultOkHttpClient()
) {
    suspend fun removeBackground(
        config: BgRemovalProviderConfig,
        sourceImageFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Background removal provider is not configured. Configure Endpoint URL and API Key in Settings.")
            )
        }
        if (!NetworkUtils.isNetworkAvailable(context)) {
            return@withContext Result.failure(IOException("No internet connection."))
        }
        val validatedUrl = NetworkUtils.validateSecureApiUrl(config.endpointUrl).getOrElse {
            return@withContext Result.failure(it)
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "image_file",
                sourceImageFile.name,
                sourceImageFile.asRequestBody("image/*".toMediaType())
            )
            .addFormDataPart("size", "auto")
            .build()

        val authValue = if (config.useBearerPrefix) {
            "Bearer ${config.apiKey.trim()}"
        } else {
            config.apiKey.trim()
        }

        val request = Request.Builder()
            .url(validatedUrl)
            .addHeader(config.authHeaderName.ifBlank { "X-Api-Key" }, authValue)
            .addHeader("Accept", "image/png")
            .post(multipart)
            .build()

        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val safe = NetworkUtils.redactSensitive(
                        "Background removal API failed (HTTP ${response.code}). Verify endpoint URL, auth header, and API key in Settings.",
                        listOf(config.apiKey)
                    )
                    return@withContext Result.failure(IOException(safe))
                }
                val bytes = response.body?.bytes()
                    ?: return@withContext Result.failure(IOException("Provider returned empty image output."))
                val outFile = File(context.cacheDir, "bg_removed_${System.currentTimeMillis()}.png")
                outFile.writeBytes(bytes)
                Result.success(outFile)
            }
        } catch (e: Exception) {
            val safeMsg = NetworkUtils.redactSensitive(
                e.message ?: "Background removal failed.",
                listOf(config.apiKey)
            )
            Result.failure(IOException(safeMsg))
        }
    }
}
