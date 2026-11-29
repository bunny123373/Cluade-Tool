package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object NetworkUtils {

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Validates a user-configured API base URL.
     * Enforces HTTPS for security and rejects malformed or private-metadata endpoints.
     */
    fun validateSecureApiUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("API URL cannot be empty."))
        }
        val parsed = trimmed.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid API URL format."))
        if (!parsed.isHttps) {
            return Result.failure(IllegalArgumentException("API URL must use HTTPS for secure transmission."))
        }
        val host = parsed.host.lowercase()
        if (host == "169.254.169.254" || host == "metadata.google.internal") {
            return Result.failure(IllegalArgumentException("Blocked restricted metadata host."))
        }
        return Result.success(trimmed)
    }

    /**
     * Strips any potential Bearer tokens or API keys from error text before displaying to UI.
     */
    fun redactSensitive(message: String, secrets: List<String> = emptyList()): String {
        var cleaned = message
        for (secret in secrets) {
            if (secret.length >= 4) {
                cleaned = cleaned.replace(secret, "[REDACTED]")
            }
        }
        cleaned = cleaned.replace(Regex("Bearer\\s+[A-Za-z0-9._\\-]+", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
        cleaned = cleaned.replace(Regex("sk-[A-Za-z0-9_\\-]{8,}"), "[REDACTED]")
        return cleaned
    }
}
