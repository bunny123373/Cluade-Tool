package com.example.features.offline.thumbnail

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

enum class ThumbnailAspectRatio(
    val label: String,
    val exportWidth: Int,
    val exportHeight: Int,
    val previewRatio: Float
) {
    YOUTUBE_16_9("16:9 YouTube", 1280, 720, 16f / 9f),
    SHORTS_9_16("9:16 Shorts", 1080, 1920, 9f / 16f),
    POST_1_1("1:1 Square", 1080, 1080, 1f)
}

enum class CollageLayoutMode(val label: String, val maxSlots: Int) {
    SINGLE_HERO("Single Hero", 1),
    SPLIT_VERTICAL("2-Split Side", 2),
    SPLIT_HORIZONTAL("2-Split Stack", 2),
    FEATURE_THREE("3-Panel", 3),
    GRID_FOUR("2×2 Grid", 4)
}

enum class ThumbnailColorPreset(
    val label: String,
    val canvasBgArgb: Int,
    val headlineArgb: Int,
    val strokeArgb: Int,
    val sublineArgb: Int,
    val badgeBgArgb: Int,
    val badgeTextArgb: Int,
    val highlightBarArgb: Int
) {
    TERRACOTTA_PUNCH(
        label = "Terracotta",
        canvasBgArgb = 0xFF141413.toInt(),
        headlineArgb = 0xFFFAF9F5.toInt(),
        strokeArgb = 0xFF141413.toInt(),
        sublineArgb = 0xFFF2D0B8.toInt(),
        badgeBgArgb = 0xFFD97757.toInt(),
        badgeTextArgb = 0xFFFFFFFF.toInt(),
        highlightBarArgb = 0xCC141413.toInt()
    ),
    YOUTUBE_BOLD(
        label = "YT Red/Gold",
        canvasBgArgb = 0xFF121212.toInt(),
        headlineArgb = 0xFFFFD60A.toInt(),
        strokeArgb = 0xFF000000.toInt(),
        sublineArgb = 0xFFFFFFFF.toInt(),
        badgeBgArgb = 0xFFDC2626.toInt(),
        badgeTextArgb = 0xFFFFFFFF.toInt(),
        highlightBarArgb = 0xD90B0B0B.toInt()
    ),
    OBSIDIAN_NEON(
        label = "Neon Mint",
        canvasBgArgb = 0xFF0F172A.toInt(),
        headlineArgb = 0xFF34D399.toInt(),
        strokeArgb = 0xFF020617.toInt(),
        sublineArgb = 0xFFF8FAFC.toInt(),
        badgeBgArgb = 0xFF2563EB.toInt(),
        badgeTextArgb = 0xFFFFFFFF.toInt(),
        highlightBarArgb = 0xCC020617.toInt()
    ),
    EDITORIAL_WHITE(
        label = "Clean White",
        canvasBgArgb = 0xFF1E1D1B.toInt(),
        headlineArgb = 0xFFFFFFFF.toInt(),
        strokeArgb = 0xFF111827.toInt(),
        sublineArgb = 0xFFE5E7EB.toInt(),
        badgeBgArgb = 0xFFF59E0B.toInt(),
        badgeTextArgb = 0xFF111827.toInt(),
        highlightBarArgb = 0xC81A1918.toInt()
    )
}

enum class TextVerticalPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom")
}

data class CollageSlotRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class ThumbnailRenderConfig(
    val aspectRatio: ThumbnailAspectRatio = ThumbnailAspectRatio.YOUTUBE_16_9,
    val layoutMode: CollageLayoutMode = CollageLayoutMode.SINGLE_HERO,
    val colorPreset: ThumbnailColorPreset = ThumbnailColorPreset.TERRACOTTA_PUNCH,
    val headline: String = "TOP 5 AI TOOLS",
    val subheadline: String = "తెలుగు & English • 100% Offline",
    val badgeText: String = "NEW",
    val textPosition: TextVerticalPosition = TextVerticalPosition.BOTTOM,
    val textSizeScale: Float = 1.0f,
    val gapFraction: Float = 0.015f,
    val cornerRadiusFraction: Float = 0.025f,
    val scrimStrength: Float = 0.65f,
    val showHighlightBar: Boolean = false
)

/**
 * 100% offline Android Canvas/Bitmap YouTube Thumbnail & Multi-Photo Collage Renderer.
 * Supports Telugu & English scripts, bold outline strokes, soft scrim gradients, corner pill badges,
 * and crisp 1280×720 / 1080×1920 / 1080×1080 exports.
 */
object ThumbnailStudioEngine {

    fun computeCollageSlots(
        width: Float,
        height: Float,
        layoutMode: CollageLayoutMode,
        photoCount: Int,
        gapPx: Float
    ): List<CollageSlotRect> {
        val count = photoCount.coerceIn(0, layoutMode.maxSlots)
        if (count == 0) return emptyList()

        val effectiveLayout = when {
            count == 1 -> CollageLayoutMode.SINGLE_HERO
            count == 2 && layoutMode != CollageLayoutMode.SPLIT_HORIZONTAL -> CollageLayoutMode.SPLIT_VERTICAL
            count == 2 -> CollageLayoutMode.SPLIT_HORIZONTAL
            count == 3 -> CollageLayoutMode.FEATURE_THREE
            else -> layoutMode
        }

        val pad = gapPx
        val usableW = (width - pad * 2f).coerceAtLeast(1f)
        val usableH = (height - pad * 2f).coerceAtLeast(1f)

        return when (effectiveLayout) {
            CollageLayoutMode.SINGLE_HERO -> listOf(
                CollageSlotRect(0f, 0f, width, height)
            )
            CollageLayoutMode.SPLIT_VERTICAL -> {
                val cellW = (usableW - gapPx) / 2f
                listOf(
                    CollageSlotRect(pad, pad, pad + cellW, pad + usableH),
                    CollageSlotRect(pad + cellW + gapPx, pad, pad + usableW, pad + usableH)
                )
            }
            CollageLayoutMode.SPLIT_HORIZONTAL -> {
                val cellH = (usableH - gapPx) / 2f
                listOf(
                    CollageSlotRect(pad, pad, pad + usableW, pad + cellH),
                    CollageSlotRect(pad, pad + cellH + gapPx, pad + usableW, pad + usableH)
                )
            }
            CollageLayoutMode.FEATURE_THREE -> {
                val leftW = (usableW - gapPx) * 0.56f
                val rightX = pad + leftW + gapPx
                val rightH = (usableH - gapPx) / 2f
                listOf(
                    CollageSlotRect(pad, pad, pad + leftW, pad + usableH),
                    CollageSlotRect(rightX, pad, pad + usableW, pad + rightH),
                    CollageSlotRect(rightX, pad + rightH + gapPx, pad + usableW, pad + usableH)
                )
            }
            CollageLayoutMode.GRID_FOUR -> {
                val cellW = (usableW - gapPx) / 2f
                val cellH = (usableH - gapPx) / 2f
                listOf(
                    CollageSlotRect(pad, pad, pad + cellW, pad + cellH),
                    CollageSlotRect(pad + cellW + gapPx, pad, pad + usableW, pad + cellH),
                    CollageSlotRect(pad, pad + cellH + gapPx, pad + cellW, pad + usableH),
                    CollageSlotRect(pad + cellW + gapPx, pad + cellH + gapPx, pad + usableW, pad + usableH)
                )
            }
        }
    }

    fun renderThumbnail(
        photos: List<Bitmap>,
        config: ThumbnailRenderConfig,
        outputWidth: Int = config.aspectRatio.exportWidth,
        outputHeight: Int = config.aspectRatio.exportHeight
    ): Bitmap {
        val w = outputWidth.coerceAtLeast(320)
        val h = outputHeight.coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Base canvas background (editorial gradient if no photos)
        val preset = config.colorPreset
        if (photos.isEmpty()) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    preset.canvasBgArgb,
                    darkenColor(preset.badgeBgArgb, 0.32f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        } else {
            canvas.drawColor(preset.canvasBgArgb)
            val minDim = minOf(w, h).toFloat()
            val gapPx = if (photos.size == 1 && config.layoutMode == CollageLayoutMode.SINGLE_HERO) 0f else minDim * config.gapFraction
            val radiusPx = if (photos.size == 1 && config.layoutMode == CollageLayoutMode.SINGLE_HERO) 0f else minDim * config.cornerRadiusFraction
            val slots = computeCollageSlots(w.toFloat(), h.toFloat(), config.layoutMode, photos.size, gapPx)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            slots.forEachIndexed { idx, slot ->
                val photo = photos.getOrNull(idx) ?: return@forEachIndexed
                val destRectF = RectF(slot.left, slot.top, slot.right, slot.bottom)
                canvas.save()
                if (radiusPx > 0f) {
                    val clipPath = Path().apply {
                        addRoundRect(destRectF, radiusPx, radiusPx, Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)
                }
                val srcRect = centerCropSourceRect(
                    srcW = photo.width,
                    srcH = photo.height,
                    destW = destRectF.width(),
                    destH = destRectF.height()
                )
                canvas.drawBitmap(photo, srcRect, destRectF, imgPaint)
                canvas.restore()
            }
        }

        // 2. Contrast scrim gradient aligned with text vertical position
        val scrimAlpha = (config.scrimStrength.coerceIn(0f, 0.92f) * 235f).toInt()
        if (scrimAlpha > 0) {
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val dark = Color.argb(scrimAlpha, 10, 10, 10)
            val clear = Color.argb(0, 10, 10, 10)
            scrimPaint.shader = when (config.textPosition) {
                TextVerticalPosition.TOP -> LinearGradient(0f, 0f, 0f, h * 0.62f, dark, clear, Shader.TileMode.CLAMP)
                TextVerticalPosition.BOTTOM -> LinearGradient(0f, h * 0.35f, 0f, h.toFloat(), clear, dark, Shader.TileMode.CLAMP)
                TextVerticalPosition.CENTER -> LinearGradient(
                    0f, h * 0.15f, 0f, h * 0.85f,
                    intArrayOf(clear, dark, clear),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrimPaint)
        }

        val minDim = minOf(w, h).toFloat()
        val horizontalMargin = w * 0.06f
        val textMaxWidth = (w - horizontalMargin * 2f).toInt().coerceAtLeast(100)

        // 3. Corner Pill Badge (Top-Left)
        val badge = config.badgeText.trim()
        if (badge.isNotEmpty()) {
            val badgeTextSize = (minDim * 0.046f * config.textSizeScale.coerceIn(0.75f, 1.35f)).coerceAtLeast(20f)
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.badgeTextArgb
                textSize = badgeTextSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textW = badgeTextPaint.measureText(badge)
            val fm = badgeTextPaint.fontMetrics
            val textH = fm.descent - fm.ascent
            val padX = badgeTextSize * 0.72f
            val padY = badgeTextSize * 0.36f
            val badgeLeft = horizontalMargin
            val badgeTop = minDim * 0.055f
            val badgeRect = RectF(
                badgeLeft,
                badgeTop,
                badgeLeft + textW + padX * 2f,
                badgeTop + textH + padY * 2f
            )
            val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.badgeBgArgb
                setShadowLayer(minDim * 0.014f, 0f, minDim * 0.008f, Color.argb(130, 0, 0, 0))
            }
            canvas.drawRoundRect(badgeRect, badgeRect.height() * 0.28f, badgeRect.height() * 0.28f, badgeBgPaint)
            val baseline = badgeRect.top + padY - fm.ascent
            canvas.drawText(badge, badgeRect.left + padX, baseline, badgeTextPaint)
        }

        // 4. Main Headline & Subheadline (full Telugu & English StaticLayout wrapping)
        val headlineText = config.headline.trim()
        val subText = config.subheadline.trim()
        if (headlineText.isNotEmpty() || subText.isNotEmpty()) {
            val scale = config.textSizeScale.coerceIn(0.65f, 1.55f)
            val headSize = (minDim * 0.115f * scale).coerceAtLeast(32f)
            val subSize = (minDim * 0.052f * scale).coerceAtLeast(20f)
            val strokeWidthPx = (headSize * 0.13f).coerceAtLeast(4f)

            val headFillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.headlineArgb
                textSize = headSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(headSize * 0.14f, 0f, headSize * 0.07f, Color.argb(190, 0, 0, 0))
            }
            val headStrokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.strokeArgb
                textSize = headSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                style = Paint.Style.STROKE
                strokeWidth = strokeWidthPx
                strokeJoin = Paint.Join.ROUND
            }
            val subFillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = preset.sublineArgb
                textSize = subSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(subSize * 0.15f, 0f, subSize * 0.06f, Color.argb(180, 0, 0, 0))
            }

            val headFillLayout = if (headlineText.isNotEmpty()) {
                buildStaticLayout(headlineText, headFillPaint, textMaxWidth)
            } else null
            val headStrokeLayout = if (headlineText.isNotEmpty()) {
                buildStaticLayout(headlineText, headStrokePaint, textMaxWidth)
            } else null
            val subLayout = if (subText.isNotEmpty()) {
                buildStaticLayout(subText, subFillPaint, textMaxWidth)
            } else null

            val spacing = if (headFillLayout != null && subLayout != null) minDim * 0.024f else 0f
            val totalBlockH = (headFillLayout?.height ?: 0) + spacing + (subLayout?.height ?: 0)

            val topMargin = if (badge.isNotEmpty()) minDim * 0.21f else minDim * 0.08f
            val bottomMargin = minDim * 0.075f
            val blockTopY = when (config.textPosition) {
                TextVerticalPosition.TOP -> topMargin
                TextVerticalPosition.CENTER -> ((h - totalBlockH) / 2f).coerceAtLeast(topMargin)
                TextVerticalPosition.BOTTOM -> (h - bottomMargin - totalBlockH).coerceAtLeast(topMargin)
            }

            if (config.showHighlightBar) {
                val barPadX = minDim * 0.035f
                val barPadY = minDim * 0.028f
                val barRect = RectF(
                    (horizontalMargin - barPadX).coerceAtLeast(minDim * 0.02f),
                    (blockTopY - barPadY).coerceAtLeast(minDim * 0.02f),
                    (w - horizontalMargin + barPadX).coerceAtMost(w - minDim * 0.02f),
                    (blockTopY + totalBlockH + barPadY).coerceAtMost(h - minDim * 0.02f)
                )
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = preset.highlightBarArgb
                }
                canvas.drawRoundRect(barRect, minDim * 0.028f, minDim * 0.028f, barPaint)
            }

            var cursorY = blockTopY
            if (headFillLayout != null && headStrokeLayout != null) {
                canvas.save()
                canvas.translate(horizontalMargin, cursorY)
                headStrokeLayout.draw(canvas)
                headFillLayout.draw(canvas)
                canvas.restore()
                cursorY += headFillLayout.height + spacing
            }

            if (subLayout != null) {
                canvas.save()
                canvas.translate(horizontalMargin, cursorY)
                subLayout.draw(canvas)
                canvas.restore()
            }
        }

        return bitmap
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.08f)
            .setIncludePad(false)
            .build()
    }

    private fun centerCropSourceRect(srcW: Int, srcH: Int, destW: Float, destH: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.coerceAtLeast(1).toFloat()
        val destRatio = destW / destH.coerceAtLeast(1f)
        return if (srcRatio > destRatio) {
            val newW = (srcH * destRatio).toInt().coerceIn(1, srcW)
            val left = (srcW - newW) / 2
            Rect(left, 0, left + newW, srcH)
        } else {
            val newH = (srcW / destRatio).toInt().coerceIn(1, srcH)
            val top = (srcH - newH) / 2
            Rect(0, top, srcW, top + newH)
        }
    }

    private fun darkenColor(argb: Int, factor: Float): Int {
        val r = (Color.red(argb) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(argb) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(argb) * factor).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
