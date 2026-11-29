package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppContainer
import com.example.core.LocalAppCopy
import com.example.core.copyFor
import com.example.domain.AppSettings
import com.example.navigation.BaluAiToolsRoot
import com.example.ui.theme.BaluAiToolsTheme

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ensure FLAG_SECURE is never stuck on during startup (only enabled when opted-in)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        appContainer = AppContainer(applicationContext)

        setContent {
            val settings by appContainer.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val appCopy = copyFor(settings.uiLanguage)

            LaunchedEffect(settings.darkTheme) {
                if (settings.darkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            LaunchedEffect(settings.privacyScreenShield) {
                if (settings.privacyScreenShield) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // When an API key is configured (via Secrets panel or Settings) and no model is selected yet,
            // automatically fetch supported models from the provider and pick a free-tier model if available.
            LaunchedEffect(settings.aiConfig.apiKey, settings.aiConfig.baseUrl, settings.aiConfig.modelId) {
                val cfg = settings.aiConfig
                if (cfg.apiKey.isNotBlank() && cfg.modelId.isBlank()) {
                    runCatching {
                        appContainer.aiService.fetchModels(cfg.baseUrl, cfg.apiKey).onSuccess { models ->
                            appContainer.settingsRepository.saveCachedModels(models)
                            val preferredFree = models.firstOrNull { it.contains("free", ignoreCase = true) }
                                ?: models.firstOrNull()
                            if (!preferredFree.isNullOrBlank()) {
                                appContainer.settingsRepository.saveSelectedModel(preferredFree)
                            }
                        }
                    }
                }
            }

            BaluAiToolsTheme(darkTheme = settings.darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    CompositionLocalProvider(LocalAppCopy provides appCopy) {
                        BaluAiToolsRoot(
                            container = appContainer,
                            settings = settings
                        )
                    }
                }
            }
        }
    }
}
