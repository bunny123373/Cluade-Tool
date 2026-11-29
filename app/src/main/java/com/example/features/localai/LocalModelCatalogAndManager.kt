package com.example.features.localai

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.core.NetworkUtils
import com.example.data.LocalModelRepository
import com.example.data.SettingsRepository
import com.example.database.LocalModelEntity
import com.example.domain.ChatEngineMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

data class CuratedLocalModelSpec(
    val id: String,
    val displayName: String,
    val repoId: String,
    val approxSizeLabel: String,
    val minRamHint: String,
    val quantizationLabel: String,
    val description: String,
    val requiresHfToken: Boolean = false
)

data class ResolvedModelArtifact(
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

sealed class LocalModelDownloadState {
    data object Idle : LocalModelDownloadState()
    data class Resolving(val label: String) : LocalModelDownloadState()
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val label: String
    ) : LocalModelDownloadState() {
        val progress: Float?
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }

    data class Importing(val label: String) : LocalModelDownloadState()
    data class Error(val message: String) : LocalModelDownloadState()
}

object LocalModelCatalog {
    val curatedModels: List<CuratedLocalModelSpec> = listOf(
        CuratedLocalModelSpec(
            id = "smollm-135m-litert",
            displayName = "SmolLM 135M (Ultra Fast)",
            repoId = "litert-community/SmolLM-135M-Instruct",
            approxSizeLabel = "~140 MB",
            minRamHint = "2 GB+ RAM",
            quantizationLabel = "LiteRT-LM • Tiny",
            description = "Fastest ultra-compact offline model for quick Q&A, drafts, and low-RAM phones."
        ),
        CuratedLocalModelSpec(
            id = "smollm2-360m-litert",
            displayName = "SmolLM2 360M Instruct",
            repoId = "litert-community/SmolLM2-360M-Instruct",
            approxSizeLabel = "~360 MB",
            minRamHint = "3 GB+ RAM",
            quantizationLabel = "LiteRT-LM • Compact",
            description = "Balanced compact offline model with crisp instruction following."
        ),
        CuratedLocalModelSpec(
            id = "qwen25-05b-litert",
            displayName = "Qwen2.5 0.5B Instruct",
            repoId = "litert-community/Qwen2.5-0.5B-Instruct",
            approxSizeLabel = "~520 MB",
            minRamHint = "4 GB+ RAM",
            quantizationLabel = "LiteRT-LM • Qwen",
            description = "Strong multilingual & coding assistant in a compact mobile footprint."
        ),
        CuratedLocalModelSpec(
            id = "qwen25-15b-litert",
            displayName = "Qwen2.5 1.5B Instruct",
            repoId = "litert-community/Qwen2.5-1.5B-Instruct",
            approxSizeLabel = "~1.5 GB",
            minRamHint = "6 GB+ RAM",
            quantizationLabel = "LiteRT-LM • Pro",
            description = "High-quality offline reasoning, writing, and Telugu/English assistance."
        ),
        CuratedLocalModelSpec(
            id = "gemma4-e2b-litert",
            displayName = "Gemma 4 E2B LiteRT-LM",
            repoId = "litert-community/gemma-4-E2B-it-litert-lm",
            approxSizeLabel = "~2.4 GB",
            minRamHint = "8 GB+ RAM",
            quantizationLabel = "LiteRT-LM • Gemma",
            description = "Flagship edge Gemma model for rich offline conversations (may require HF token).",
            requiresHfToken = true
        )
    )

    /**
     * Parses a Hugging Face `/api/models/<repoId>/tree/main` JSON array and picks the best
     * `.litertlm` (or `.task`) downloadable model file.
     */
    fun parseHuggingFaceTreeJson(repoId: String, jsonText: String): ResolvedModelArtifact? {
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return null
        val candidates = mutableListOf<ResolvedModelArtifact>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val path = obj.optString("path").trim()
            val lower = path.lowercase()
            if (lower.endsWith(".litertlm") || lower.endsWith(".task")) {
                val size = obj.optJSONObject("lfs")?.optLong("size")
                    ?.takeIf { it > 0L }
                    ?: obj.optLong("size", 0L)
                val encodedPath = path.split("/").joinToString("/") { segment ->
                    java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                }
                candidates += ResolvedModelArtifact(
                    fileName = path.substringAfterLast("/"),
                    downloadUrl = "https://huggingface.co/$repoId/resolve/main/$encodedPath",
                    sizeBytes = size
                )
            }
        }
        if (candidates.isEmpty()) return null
        // Prefer .litertlm first, then prefer int4/q4/smaller mobile-friendly quantizations
        return candidates.sortedWith(
            compareBy<ResolvedModelArtifact>(
                { if (it.fileName.lowercase().endsWith(".litertlm")) 0 else 1 },
                { if (it.fileName.lowercase().contains("int4") || it.fileName.lowercase().contains("q4") || it.fileName.lowercase().contains("ekv")) 0 else 1 },
                { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE }
            )
        ).first()
    }

    fun slugifyId(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
        return cleaned.ifBlank { "local-model-${System.currentTimeMillis()}" }
    }
}

class LocalModelManager(
    context: Context,
    private val okHttpClient: OkHttpClient,
    private val repository: LocalModelRepository,
    private val settingsRepository: SettingsRepository,
    val runtime: LiteRtLocalLlmRuntime
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    val installedModels: StateFlow<List<LocalModelEntity>> = repository.installedModels.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _downloadStates = MutableStateFlow<Map<String, LocalModelDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, LocalModelDownloadState>> = _downloadStates.asStateFlow()

    val runtimeState: StateFlow<LocalLlmRuntimeState> = runtime.state

    fun getModelsDirectory(): File {
        return File(appContext.filesDir, "local_models").apply { mkdirs() }
    }

    fun availableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(getModelsDirectory().absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    fun installCatalogModel(spec: CuratedLocalModelSpec) {
        if (activeJobs.containsKey(spec.id)) return
        val job = scope.launch {
            try {
                updateDownloadState(spec.id, LocalModelDownloadState.Resolving("Checking Hugging Face repo…"))
                val artifact = resolveRepoArtifact(spec.repoId)
                    ?: error("No .litertlm bundle found in ${spec.repoId}. Try another model or import a .litertlm file.")

                downloadAndRegister(
                    modelId = spec.id,
                    displayName = spec.displayName,
                    repoId = spec.repoId,
                    artifact = artifact,
                    quantizationLabel = spec.quantizationLabel
                )
            } catch (ce: CancellationException) {
                clearDownloadState(spec.id)
                throw ce
            } catch (e: Throwable) {
                updateDownloadState(
                    spec.id,
                    LocalModelDownloadState.Error(e.message ?: "Model installation failed")
                )
            } finally {
                activeJobs.remove(spec.id)
            }
        }
        activeJobs[spec.id] = job
    }

    fun installFromCustomUrlOrRepo(rawInput: String, customName: String = "") {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val modelId = LocalModelCatalog.slugifyId(customName.ifBlank { trimmed.substringAfterLast("/") })
        if (activeJobs.containsKey(modelId)) return

        val job = scope.launch {
            try {
                val isDirectUrl = trimmed.startsWith("https://", ignoreCase = true)
                val artifact: ResolvedModelArtifact
                val repoId: String
                if (isDirectUrl) {
                    NetworkUtils.validateSecureApiUrl(trimmed).getOrThrow()
                    val fileName = trimmed.substringAfterLast("/").substringBefore("?")
                        .ifBlank { "$modelId.litertlm" }
                    artifact = ResolvedModelArtifact(
                        fileName = fileName,
                        downloadUrl = trimmed,
                        sizeBytes = 0L
                    )
                    repoId = "custom-url"
                } else {
                    repoId = trimmed.removePrefix("https://huggingface.co/").trim('/')
                    updateDownloadState(modelId, LocalModelDownloadState.Resolving("Inspecting $repoId…"))
                    artifact = resolveRepoArtifact(repoId)
                        ?: error("No .litertlm file found in Hugging Face repo '$repoId'.")
                }

                val label = customName.trim().ifBlank {
                    artifact.fileName.substringBeforeLast(".").take(36)
                }
                downloadAndRegister(
                    modelId = modelId,
                    displayName = label,
                    repoId = repoId,
                    artifact = artifact,
                    quantizationLabel = "LiteRT-LM • Custom"
                )
            } catch (ce: CancellationException) {
                clearDownloadState(modelId)
                throw ce
            } catch (e: Throwable) {
                updateDownloadState(
                    modelId,
                    LocalModelDownloadState.Error(e.message ?: "Custom model install failed")
                )
            } finally {
                activeJobs.remove(modelId)
            }
        }
        activeJobs[modelId] = job
    }

    fun cancelDownload(modelId: String) {
        activeJobs.remove(modelId)?.cancel()
        val partFile = File(getModelsDirectory(), "$modelId.litertlm.part")
        if (partFile.exists()) partFile.delete()
        clearDownloadState(modelId)
    }

    fun importFromDocumentUri(uri: Uri, rawDisplayName: String) {
        val cleanName = rawDisplayName.trim().ifBlank { "imported_model.litertlm" }
        val modelId = LocalModelCatalog.slugifyId(cleanName.substringBeforeLast("."))
        if (activeJobs.containsKey(modelId)) return

        val job = scope.launch {
            val destFile = File(getModelsDirectory(), "$modelId.litertlm")
            val partFile = File(getModelsDirectory(), "$modelId.litertlm.part")
            try {
                updateDownloadState(modelId, LocalModelDownloadState.Importing("Copying $cleanName locally…"))
                val copiedBytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buf = ByteArray(64 * 1024)
                            var total = 0L
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                output.write(buf, 0, read)
                                total += read
                                if (total % (2 * 1024 * 1024) < buf.size) {
                                    updateDownloadState(
                                        modelId,
                                        LocalModelDownloadState.Importing("Imported ${formatMb(total)}…")
                                    )
                                }
                            }
                            output.flush()
                            total
                        }
                    } ?: error("Cannot open selected model file.")
                }
                if (copiedBytes < 1024L) {
                    partFile.delete()
                    error("Selected file is too small to be a valid .litertlm model.")
                }
                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }
                repository.upsertModel(
                    LocalModelEntity(
                        id = modelId,
                        displayName = cleanName.substringBeforeLast(".").take(42),
                        repoId = "local-import",
                        fileName = cleanName,
                        localFilePath = destFile.absolutePath,
                        sizeBytes = destFile.length(),
                        quantizationLabel = "Imported • Local",
                        sourceUrl = "saf://local"
                    )
                )
                clearDownloadState(modelId)
            } catch (ce: CancellationException) {
                if (partFile.exists()) partFile.delete()
                clearDownloadState(modelId)
                throw ce
            } catch (e: Throwable) {
                if (partFile.exists()) partFile.delete()
                updateDownloadState(
                    modelId,
                    LocalModelDownloadState.Error(e.message ?: "Import failed")
                )
            } finally {
                activeJobs.remove(modelId)
            }
        }
        activeJobs[modelId] = job
    }

    fun activateModelForChat(entity: LocalModelEntity) {
        scope.launch {
            settingsRepository.setActiveLocalModelId(entity.id)
            settingsRepository.setChatEngineMode(ChatEngineMode.LOCAL_LITERT)
            repository.touchLastUsed(entity.id)
            val currentSettings = settingsRepository.settings.first()
            runtime.ensureLoaded(
                modelId = entity.id,
                displayName = entity.displayName,
                modelPath = entity.localFilePath,
                backendPreference = currentSettings.localBackendPreference
            )
        }
    }

    fun switchToCloudXkiro() {
        scope.launch {
            settingsRepository.setChatEngineMode(ChatEngineMode.CLOUD_XKIRO)
        }
    }

    fun unloadModel() {
        scope.launch {
            runtime.unload()
        }
    }

    fun deleteInstalledModel(entity: LocalModelEntity) {
        scope.launch {
            val currentState = runtime.state.value
            val isLoaded = (currentState is LocalLlmRuntimeState.Ready && currentState.modelId == entity.id) ||
                (currentState is LocalLlmRuntimeState.Generating && currentState.modelId == entity.id)
            if (isLoaded) {
                runtime.unload()
            }
            repository.deleteModelAndFile(entity)
            val currentSettings = settingsRepository.settings.first()
            if (currentSettings.activeLocalModelId == entity.id) {
                val remaining = repository.getInstalledOnce().firstOrNull()
                if (remaining != null) {
                    settingsRepository.setActiveLocalModelId(remaining.id)
                } else {
                    settingsRepository.setActiveLocalModelId("")
                    settingsRepository.setChatEngineMode(ChatEngineMode.CLOUD_XKIRO)
                }
            }
        }
    }

    fun clearError(modelId: String) {
        clearDownloadState(modelId)
    }

    private fun resolveRepoArtifact(repoId: String): ResolvedModelArtifact? {
        val treeUrl = "https://huggingface.co/api/models/$repoId/tree/main"
        val reqBuilder = Request.Builder()
            .url(treeUrl)
            .header("Accept", "application/json")
        val hfToken = settingsRepository.getHuggingFaceToken()
        if (hfToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $hfToken")
        }
        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 401 || response.code == 403) {
                error("This Hugging Face repo requires an access token. Add a free HF Read Token below.")
            }
            if (!response.isSuccessful) {
                error("Could not inspect repo $repoId (HTTP ${response.code}).")
            }
            val body = response.body?.string().orEmpty()
            return LocalModelCatalog.parseHuggingFaceTreeJson(repoId, body)
        }
    }

    private suspend fun downloadAndRegister(
        modelId: String,
        displayName: String,
        repoId: String,
        artifact: ResolvedModelArtifact,
        quantizationLabel: String
    ) {
        val available = availableStorageBytes()
        if (artifact.sizeBytes > 0L && available > 0L && available < artifact.sizeBytes + (100L * 1024L * 1024L)) {
            error("Not enough free storage. Need ${formatMb(artifact.sizeBytes)} plus 100 MB headroom.")
        }

        val destFile = File(getModelsDirectory(), "$modelId.litertlm")
        val partFile = File(getModelsDirectory(), "$modelId.litertlm.part")
        if (partFile.exists()) partFile.delete()

        val reqBuilder = Request.Builder().url(artifact.downloadUrl)
        val hfToken = settingsRepository.getHuggingFaceToken()
        if (hfToken.isNotBlank() && artifact.downloadUrl.contains("huggingface.co", ignoreCase = true)) {
            reqBuilder.header("Authorization", "Bearer $hfToken")
        }

        updateDownloadState(
            modelId,
            LocalModelDownloadState.Downloading(
                downloadedBytes = 0L,
                totalBytes = artifact.sizeBytes,
                label = "Downloading ${artifact.fileName}…"
            )
        )

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 401 || response.code == 403) {
                error("Gated model requires a Hugging Face Read Token (add one below and retry).")
            }
            if (!response.isSuccessful) {
                error("Download failed (HTTP ${response.code}).")
            }
            val body = response.body ?: error("Empty download response.")
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: artifact.sizeBytes

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var lastEmit = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 250L) {
                            lastEmit = now
                            updateDownloadState(
                                modelId,
                                LocalModelDownloadState.Downloading(
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    label = if (totalBytes > 0L) {
                                        "${formatMb(downloaded)} / ${formatMb(totalBytes)}"
                                    } else {
                                        "${formatMb(downloaded)} downloaded"
                                    }
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }
        }

        if (destFile.exists()) destFile.delete()
        if (!partFile.renameTo(destFile)) {
            partFile.copyTo(destFile, overwrite = true)
            partFile.delete()
        }

        repository.upsertModel(
            LocalModelEntity(
                id = modelId,
                displayName = displayName,
                repoId = repoId,
                fileName = artifact.fileName,
                localFilePath = destFile.absolutePath,
                sizeBytes = destFile.length(),
                quantizationLabel = quantizationLabel,
                sourceUrl = artifact.downloadUrl
            )
        )
        clearDownloadState(modelId)
    }

    private fun updateDownloadState(modelId: String, state: LocalModelDownloadState) {
        _downloadStates.update { current -> current + (modelId to state) }
    }

    private fun clearDownloadState(modelId: String) {
        _downloadStates.update { current -> current - modelId }
    }

    companion object {
        fun formatMb(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                String.format("%.2f GB", mb / 1024.0)
            } else {
                String.format("%.1f MB", mb)
            }
        }
    }
}
