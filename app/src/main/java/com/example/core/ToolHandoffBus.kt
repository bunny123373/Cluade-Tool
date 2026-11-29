package com.example.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ImageGenPrefill(
    val prompt: String = "",
    val style: String? = null,
    val aspectRatio: String? = null
)

data class TextToolPrefill(
    val toolId: String,
    val primaryInput: String
)

data class ThumbnailPrefill(
    val headline: String? = null,
    val sourceImagePath: String? = null
)

data class WatermarkPrefill(
    val sourceImagePath: String
)

/**
 * In-memory cross-feature handoff bus connecting AI Chat slash commands,
 * AI Image Gallery, SenseNova Generator, Thumbnail Studio, and Watermark Studio
 * cleanly without fragile long URI arguments.
 */
class ToolHandoffBus {
    private val _imageGenPrefill = MutableStateFlow<ImageGenPrefill?>(null)
    val imageGenPrefill: StateFlow<ImageGenPrefill?> = _imageGenPrefill.asStateFlow()

    private val _textToolPrefill = MutableStateFlow<TextToolPrefill?>(null)
    val textToolPrefill: StateFlow<TextToolPrefill?> = _textToolPrefill.asStateFlow()

    private val _thumbnailPrefill = MutableStateFlow<ThumbnailPrefill?>(null)
    val thumbnailPrefill: StateFlow<ThumbnailPrefill?> = _thumbnailPrefill.asStateFlow()

    private val _watermarkPrefill = MutableStateFlow<WatermarkPrefill?>(null)
    val watermarkPrefill: StateFlow<WatermarkPrefill?> = _watermarkPrefill.asStateFlow()

    fun setImageGenPrefill(prompt: String, style: String? = null, aspectRatio: String? = null) {
        _imageGenPrefill.value = ImageGenPrefill(prompt = prompt.trim(), style = style, aspectRatio = aspectRatio)
    }

    fun consumeImageGenPrefill(): ImageGenPrefill? {
        val current = _imageGenPrefill.value
        _imageGenPrefill.value = null
        return current
    }

    fun setTextToolPrefill(toolId: String, primaryInput: String) {
        if (primaryInput.isNotBlank()) {
            _textToolPrefill.value = TextToolPrefill(toolId = toolId, primaryInput = primaryInput.trim())
        }
    }

    fun consumeTextToolPrefill(toolId: String): String? {
        val current = _textToolPrefill.value
        return if (current != null && current.toolId == toolId) {
            _textToolPrefill.value = null
            current.primaryInput
        } else null
    }

    fun setThumbnailPrefill(headline: String? = null, sourceImagePath: String? = null) {
        _thumbnailPrefill.value = ThumbnailPrefill(
            headline = headline?.trim()?.takeIf { it.isNotEmpty() },
            sourceImagePath = sourceImagePath?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun consumeThumbnailPrefill(): ThumbnailPrefill? {
        val current = _thumbnailPrefill.value
        _thumbnailPrefill.value = null
        return current
    }

    fun setWatermarkPrefill(sourceImagePath: String) {
        if (sourceImagePath.isNotBlank()) {
            _watermarkPrefill.value = WatermarkPrefill(sourceImagePath = sourceImagePath)
        }
    }

    fun consumeWatermarkPrefill(): WatermarkPrefill? {
        val current = _watermarkPrefill.value
        _watermarkPrefill.value = null
        return current
    }
}
