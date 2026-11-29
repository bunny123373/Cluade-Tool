package com.example.features.localai

import android.content.Context
import android.os.Build
import android.os.Process
import com.example.domain.AiStreamEvent
import com.example.domain.LocalBackendPreference
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

sealed class LocalLlmRuntimeState {
    data object Unloaded : LocalLlmRuntimeState()
    data class Loading(
        val modelId: String,
        val displayName: String,
        val backendLabel: String
    ) : LocalLlmRuntimeState()

    data class Ready(
        val modelId: String,
        val displayName: String,
        val modelPath: String,
        val backendLabel: String
    ) : LocalLlmRuntimeState()

    data class Generating(
        val modelId: String,
        val displayName: String,
        val backendLabel: String
    ) : LocalLlmRuntimeState()

    data class Error(
        val message: String
    ) : LocalLlmRuntimeState()
}

/**
 * Application-scoped Google LiteRT-LM on-device LLM runtime.
 * Enforces single-thread background execution and Mutex-guarded lifecycle transitions
 * for initialize(), sendMessageAsync(), cancelProcess(), and close().
 */
class LiteRtLocalLlmRuntime(context: Context) {

    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "balu-litert-lm").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    private val runtimeScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelId: String? = null
    private var loadedModelPath: String? = null
    private var loadedDisplayName: String = ""
    private var activeBackendLabel: String = "CPU"
    private var activeSystemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION
    @Volatile
    private var isGeneratingFlag: Boolean = false

    private val _state = MutableStateFlow<LocalLlmRuntimeState>(LocalLlmRuntimeState.Unloaded)
    val state: StateFlow<LocalLlmRuntimeState> = _state.asStateFlow()

    suspend fun ensureLoaded(
        modelId: String,
        displayName: String,
        modelPath: String,
        backendPreference: LocalBackendPreference,
        systemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION
    ): Result<String> = withContext(dispatcher) {
        mutex.withLock {
            val file = File(modelPath)
            if (!file.exists() || file.length() <= 0L) {
                releaseLocked()
                val msg = "Model file is missing on device. Please re-install or import a .litertlm file."
                _state.value = LocalLlmRuntimeState.Error(msg)
                return@withLock Result.failure(IllegalStateException(msg))
            }

            // Explicitly load liblitertlm_jni.so BEFORE touching LiteRtLmJni / Engine so
            // NativeLibraryLoader.load()'s nativeCheckLoaded() probe succeeds immediately
            // without emitting ART "No implementation found" errors.
            val nativeLoadResult = ensureNativeLibraryLoaded()
            if (nativeLoadResult.isFailure) {
                releaseLocked()
                val msg = nativeLoadResult.exceptionOrNull()?.message
                    ?: "On-device LiteRT-LM runtime is not supported on this device."
                _state.value = LocalLlmRuntimeState.Error(msg)
                return@withLock Result.failure(
                    nativeLoadResult.exceptionOrNull() ?: UnsupportedOperationException(msg)
                )
            }

            // Already loaded with exact same file path — reuse engine and refresh conversation only if system prompt changed
            if (loadedModelPath == modelPath && engine != null && conversation != null) {
                if (activeSystemInstruction != systemInstruction) {
                    recreateConversationLocked(systemInstruction)
                }
                loadedModelId = modelId
                loadedDisplayName = displayName
                _state.value = LocalLlmRuntimeState.Ready(
                    modelId = modelId,
                    displayName = displayName,
                    modelPath = modelPath,
                    backendLabel = activeBackendLabel
                )
                return@withLock Result.success(activeBackendLabel)
            }

            releaseLocked()

            val attempts = when {
                backendPreference == LocalBackendPreference.CPU || isLikelyEmulator() ->
                    listOf("CPU" to Backend.CPU())
                else ->
                    listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())
            }

            var lastError: Throwable? = null
            for ((label, backend) in attempts) {
                _state.value = LocalLlmRuntimeState.Loading(
                    modelId = modelId,
                    displayName = displayName,
                    backendLabel = label
                )
                try {
                    val config = EngineConfig(
                        modelPath = modelPath,
                        backend = backend,
                        cacheDir = appContext.cacheDir.path
                    )
                    val newEngine = Engine(config)
                    newEngine.initialize()
                    engine = newEngine
                    activeBackendLabel = label
                    loadedModelId = modelId
                    loadedModelPath = modelPath
                    loadedDisplayName = displayName
                    recreateConversationLocked(systemInstruction)
                    _state.value = LocalLlmRuntimeState.Ready(
                        modelId = modelId,
                        displayName = displayName,
                        modelPath = modelPath,
                        backendLabel = label
                    )
                    return@withLock Result.success(label)
                } catch (e: Throwable) {
                    lastError = e
                    // Never call close() on an engine whose initialize() threw
                    engine = null
                    conversation = null
                }
            }

            val friendly = buildString {
                append("Unable to load local model \"$displayName\". ")
                append(lastError?.message ?: "Check that the file is a valid .litertlm bundle and device RAM is sufficient.")
            }
            _state.value = LocalLlmRuntimeState.Error(friendly)
            Result.failure(lastError ?: IllegalStateException(friendly))
        }
    }

    fun streamChat(
        modelId: String,
        displayName: String,
        modelPath: String,
        backendPreference: LocalBackendPreference,
        systemInstruction: String,
        userPrompt: String
    ): Flow<AiStreamEvent> = flow {
        val loaded = ensureLoaded(
            modelId = modelId,
            displayName = displayName,
            modelPath = modelPath,
            backendPreference = backendPreference,
            systemInstruction = systemInstruction
        )
        if (loaded.isFailure) {
            emit(
                AiStreamEvent.Error(
                    userMessage = loaded.exceptionOrNull()?.message ?: "Local model failed to load.",
                    isConfigIssue = false
                )
            )
            return@flow
        }

        val activeConv = mutex.withLock {
            if (activeSystemInstruction != systemInstruction) {
                recreateConversationLocked(systemInstruction)
            }
            conversation
        }

        if (activeConv == null) {
            emit(AiStreamEvent.Error("Local conversation could not be created."))
            return@flow
        }

        isGeneratingFlag = true
        _state.value = LocalLlmRuntimeState.Generating(
            modelId = modelId,
            displayName = displayName,
            backendLabel = activeBackendLabel
        )

        try {
            activeConv.sendMessageAsync(userPrompt).collect { chunk ->
                val text = chunk.toString()
                if (text.isNotEmpty()) {
                    emit(AiStreamEvent.Delta(text))
                }
            }
            emit(AiStreamEvent.Completed)
        } catch (ce: CancellationException) {
            runCatching { activeConv.cancelProcess() }
            throw ce
        } catch (e: Throwable) {
            emit(
                AiStreamEvent.Error(
                    userMessage = "Local model inference error: ${e.message ?: "Generation interrupted"}",
                    isConfigIssue = false
                )
            )
        } finally {
            isGeneratingFlag = false
            val curId = loadedModelId
            val curPath = loadedModelPath
            if (curId != null && curPath != null && engine != null) {
                _state.value = LocalLlmRuntimeState.Ready(
                    modelId = curId,
                    displayName = loadedDisplayName,
                    modelPath = curPath,
                    backendLabel = activeBackendLabel
                )
            }
        }
    }.flowOn(dispatcher)

    fun stopGeneration() {
        runtimeScope.launch {
            runCatching { conversation?.cancelProcess() }
        }
    }

    suspend fun resetConversation(systemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION) {
        withContext(dispatcher) {
            mutex.withLock {
                if (engine != null) {
                    recreateConversationLocked(systemInstruction)
                }
            }
        }
    }

    suspend fun unload() {
        withContext(dispatcher) {
            mutex.withLock {
                releaseLocked()
            }
        }
    }

    private fun recreateConversationLocked(systemInstruction: String) {
        val currentEngine = engine ?: return
        runCatching { conversation?.close() }
        conversation = null
        activeSystemInstruction = systemInstruction.ifBlank { DEFAULT_SYSTEM_INSTRUCTION }
        conversation = currentEngine.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(activeSystemInstruction),
                samplerConfig = SamplerConfig(
                    topK = 40,
                    topP = 0.92,
                    temperature = 0.7
                )
            )
        )
    }

    private suspend fun releaseLocked() {
        while (isGeneratingFlag) {
            runCatching { conversation?.cancelProcess() }
            delay(80)
        }
        runCatching { conversation?.close() }
        conversation = null
        runCatching { engine?.close() }
        engine = null
        loadedModelId = null
        loadedModelPath = null
        loadedDisplayName = ""
        _state.value = LocalLlmRuntimeState.Unloaded
    }

    companion object {
        const val DEFAULT_SYSTEM_INSTRUCTION =
            "You are Balu AI Tools running 100% offline on-device. Give clear, concise, helpful responses in Telugu or English matching the user's language."

        private const val LITERTLM_JNI_LIB = "litertlm_jni"
        private val nativeLoadLock = Any()

        @Volatile
        private var nativeLibLoaded: Boolean = false

        fun isDeviceAbiSupported(
            supported64BitAbis: Array<String> = Build.SUPPORTED_64_BIT_ABIS ?: emptyArray(),
            is64BitProcess: Boolean = runCatching { Process.is64Bit() }.getOrDefault(true)
        ): Boolean {
            if (!is64BitProcess) return false
            return supported64BitAbis.any { abi ->
                abi.equals("arm64-v8a", ignoreCase = true) ||
                    abi.equals("x86_64", ignoreCase = true)
            }
        }

        internal fun isLikelyEmulator(
            fingerprint: String = Build.FINGERPRINT.orEmpty(),
            model: String = Build.MODEL.orEmpty(),
            hardware: String = Build.HARDWARE.orEmpty(),
            product: String = Build.PRODUCT.orEmpty()
        ): Boolean {
            val fp = fingerprint.lowercase()
            val m = model.lowercase()
            val hw = hardware.lowercase()
            val p = product.lowercase()
            return fp.startsWith("generic") ||
                fp.startsWith("unknown") ||
                fp.contains("emulator") ||
                m.contains("emulator") ||
                m.contains("android sdk built for") ||
                hw.contains("goldfish") ||
                hw.contains("ranchu") ||
                p.contains("sdk_gphone") ||
                p.contains("emulator") ||
                p.contains("simulator")
        }

        internal fun ensureNativeLibraryLoadedWith(
            supported64BitAbis: Array<String>,
            is64BitProcess: Boolean,
            libraryLoader: (String) -> Unit
        ): Result<Unit> {
            if (!isDeviceAbiSupported(supported64BitAbis, is64BitProcess)) {
                return Result.failure(
                    UnsupportedOperationException(
                        "On-device LiteRT-LM models require a 64-bit Android device (arm64-v8a or x86_64). Switch to Cloud AI mode on 32-bit devices."
                    )
                )
            }
            return try {
                libraryLoader(LITERTLM_JNI_LIB)
                Result.success(Unit)
            } catch (e: UnsatisfiedLinkError) {
                Result.failure(
                    IllegalStateException(
                        "On-device LiteRT-LM native library could not be loaded on this device (${e.message ?: "missing 64-bit native library"}).",
                        e
                    )
                )
            } catch (e: SecurityException) {
                Result.failure(
                    IllegalStateException(
                        "Security policy blocked loading the on-device LiteRT-LM native library.",
                        e
                    )
                )
            }
        }

        /**
         * Explicitly calls System.loadLibrary("litertlm_jni") before LiteRtLmJni initializes.
         * This registers Java_com_google_ai_edge_litertlm_NativeLibraryLoader_nativeCheckLoaded
         * ahead of NativeLibraryLoader.load() so ART does not emit an UnsatisfiedLinkError log.
         */
        fun ensureNativeLibraryLoaded(): Result<Unit> {
            if (nativeLibLoaded) return Result.success(Unit)
            synchronized(nativeLoadLock) {
                if (nativeLibLoaded) return Result.success(Unit)
                val result = ensureNativeLibraryLoadedWith(
                    supported64BitAbis = Build.SUPPORTED_64_BIT_ABIS ?: emptyArray(),
                    is64BitProcess = runCatching { Process.is64Bit() }.getOrDefault(true),
                    libraryLoader = { libName -> System.loadLibrary(libName) }
                )
                if (result.isSuccess) {
                    nativeLibLoaded = true
                }
                return result
            }
        }
    }
}
