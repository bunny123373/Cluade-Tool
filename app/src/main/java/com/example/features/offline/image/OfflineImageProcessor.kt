package com.example.features.offline.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.example.core.FileShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ImageInfoReport(
    val displayName: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val mimeType: String,
    val megapixels: String,
    val colorConfig: String,
    val exifDetails: Map<String, String>
)

data class ImageProcessResult(
    val outputFile: File,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long
)

object OfflineImageProcessor {

    suspend fun inspectImage(context: Context, uri: Uri): Result<ImageInfoReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = "Selected Image"
                var fileSize = 0L
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }
                val mime = resolver.getType(uri) ?: "image/*"

                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                val w = max(opts.outWidth, 0)
                val h = max(opts.outHeight, 0)
                val mp = String.format("%.2f MP", (w.toLong() * h.toLong()) / 1_000_000.0)
                val colorConfig = opts.outConfig?.name ?: "ARGB_8888"

                val exifMap = linkedMapOf<String, String>()
                resolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    fun addExif(label: String, tag: String) {
                        val v = exif.getAttribute(tag)
                        if (!v.isNullOrBlank()) exifMap[label] = v
                    }
                    addExif("Camera Make", ExifInterface.TAG_MAKE)
                    addExif("Camera Model", ExifInterface.TAG_MODEL)
                    addExif("Date Taken", ExifInterface.TAG_DATETIME_ORIGINAL)
                    addExif("Orientation", ExifInterface.TAG_ORIENTATION)
                    addExif("Aperture", ExifInterface.TAG_F_NUMBER)
                    addExif("ISO", ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    addExif("Focal Length", ExifInterface.TAG_FOCAL_LENGTH)
                    addExif("Software", ExifInterface.TAG_SOFTWARE)
                }

                ImageInfoReport(
                    displayName = displayName,
                    width = w,
                    height = h,
                    fileSizeBytes = fileSize,
                    mimeType = mime,
                    megapixels = mp,
                    colorConfig = colorConfig,
                    exifDetails = exifMap
                )
            }
        }

    suspend fun compressImage(
        context: Context,
        uri: Uri,
        quality: Int
    ): Result<ImageProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            val origSize = queryUriSize(context, uri)
            val bitmap = decodeScaledBitmap(context, uri, maxDim = 2400)
                ?: error("Could not decode image")
            try {
                val outFile = File(
                    FileShareHelper.getExportsDir(context),
                    "compressed_${System.currentTimeMillis()}.jpg"
                )
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), out)
                }
                ImageProcessResult(
                    outputFile = outFile,
                    mimeType = "image/jpeg",
                    width = bitmap.width,
                    height = bitmap.height,
                    originalSizeBytes = origSize,
                    outputSizeBytes = outFile.length()
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun resizeImage(
        context: Context,
        uri: Uri,
        targetWidth: Int,
        targetHeight: Int,
        quality: Int = 92
    ): Result<ImageProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeW = targetWidth.coerceIn(32, 4096)
            val safeH = targetHeight.coerceIn(32, 4096)
            val origSize = queryUriSize(context, uri)
            val src = decodeScaledBitmap(context, uri, maxDim = 3200)
                ?: error("Could not decode image")
            val resized = Bitmap.createScaledBitmap(src, safeW, safeH, true)
            try {
                val outFile = File(
                    FileShareHelper.getExportsDir(context),
                    "resized_${safeW}x${safeH}_${System.currentTimeMillis()}.jpg"
                )
                FileOutputStream(outFile).use { out ->
                    resized.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), out)
                }
                ImageProcessResult(
                    outputFile = outFile,
                    mimeType = "image/jpeg",
                    width = resized.width,
                    height = resized.height,
                    originalSizeBytes = origSize,
                    outputSizeBytes = outFile.length()
                )
            } finally {
                if (resized !== src) resized.recycle()
                src.recycle()
            }
        }
    }

    suspend fun cropImage(
        context: Context,
        uri: Uri,
        aspectLabel: String,
        zoomFactor: Float = 1f
    ): Result<ImageProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            val origSize = queryUriSize(context, uri)
            val src = decodeScaledBitmap(context, uri, maxDim = 2800)
                ?: error("Could not decode image")
            val ratio = when (aspectLabel) {
                "1:1" -> 1f
                "16:9" -> 16f / 9f
                "9:16" -> 9f / 16f
                "4:3" -> 4f / 3f
                "3:4" -> 3f / 4f
                else -> src.width.toFloat() / max(1, src.height).toFloat()
            }
            val srcRatio = src.width.toFloat() / max(1, src.height).toFloat()
            var cropW: Int
            var cropH: Int
            if (srcRatio > ratio) {
                cropH = src.height
                cropW = (cropH * ratio).roundToInt()
            } else {
                cropW = src.width
                cropH = (cropW / ratio).roundToInt()
            }
            val zoom = zoomFactor.coerceIn(1f, 2.5f)
            cropW = (cropW / zoom).roundToInt().coerceIn(32, src.width)
            cropH = (cropH / zoom).roundToInt().coerceIn(32, src.height)
            val x = ((src.width - cropW) / 2).coerceAtLeast(0)
            val y = ((src.height - cropH) / 2).coerceAtLeast(0)

            val cropped = Bitmap.createBitmap(src, x, y, cropW, cropH)
            try {
                val outFile = File(
                    FileShareHelper.getExportsDir(context),
                    "cropped_${System.currentTimeMillis()}.png"
                )
                FileOutputStream(outFile).use { out ->
                    cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                ImageProcessResult(
                    outputFile = outFile,
                    mimeType = "image/png",
                    width = cropped.width,
                    height = cropped.height,
                    originalSizeBytes = origSize,
                    outputSizeBytes = outFile.length()
                )
            } finally {
                if (cropped !== src) cropped.recycle()
                src.recycle()
            }
        }
    }

    suspend fun convertImageFormat(
        context: Context,
        uri: Uri,
        targetFormat: String,
        quality: Int
    ): Result<ImageProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            val origSize = queryUriSize(context, uri)
            val bitmap = decodeScaledBitmap(context, uri, maxDim = 2800)
                ?: error("Could not decode image")
            try {
                val (ext, mime, compressFormat) = when (targetFormat.uppercase()) {
                    "PNG" -> Triple("png", "image/png", Bitmap.CompressFormat.PNG)
                    "WEBP" -> {
                        val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        Triple("webp", "image/webp", webpFormat)
                    }
                    else -> Triple("jpg", "image/jpeg", Bitmap.CompressFormat.JPEG)
                }
                val outFile = File(
                    FileShareHelper.getExportsDir(context),
                    "converted_${System.currentTimeMillis()}.$ext"
                )
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(compressFormat, quality.coerceIn(10, 100), out)
                }
                ImageProcessResult(
                    outputFile = outFile,
                    mimeType = mime,
                    width = bitmap.width,
                    height = bitmap.height,
                    originalSizeBytes = origSize,
                    outputSizeBytes = outFile.length()
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun imagesToPdf(
        context: Context,
        uris: List<Uri>
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (uris.isEmpty()) error("Select at least one image.")
            val document = PdfDocument()
            val pageWidth = 595 // Standard A4 at 72 DPI
            val pageHeight = 842
            val margin = 24

            try {
                uris.forEachIndexed { idx, uri ->
                    val bmp = decodeScaledBitmap(context, uri, maxDim = 1600) ?: return@forEachIndexed
                    try {
                        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                        val page = document.startPage(pageInfo)
                        val canvas: Canvas = page.canvas
                        canvas.drawColor(Color.WHITE)

                        val availW = pageWidth - margin * 2
                        val availH = pageHeight - margin * 2
                        val scale = min(availW.toFloat() / bmp.width, availH.toFloat() / bmp.height)
                        val drawW = (bmp.width * scale).roundToInt()
                        val drawH = (bmp.height * scale).roundToInt()
                        val left = (pageWidth - drawW) / 2
                        val top = (pageHeight - drawH) / 2

                        val dest = Rect(left, top, left + drawW, top + drawH)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(bmp, null, dest, paint)
                        document.finishPage(page)
                    } finally {
                        bmp.recycle()
                    }
                }
                val outFile = File(
                    FileShareHelper.getExportsDir(context),
                    "images_to_pdf_${System.currentTimeMillis()}.pdf"
                )
                FileOutputStream(outFile).use { out ->
                    document.writeTo(out)
                }
                outFile
            } finally {
                document.close()
            }
        }
    }

    /**
     * Pure bitmap compression helper that also works in Robolectric unit tests.
     */
    fun compressBitmapToFile(bitmap: Bitmap, destination: File, quality: Int): File {
        FileOutputStream(destination).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(10, 100), out)
        }
        return destination
    }

    private fun queryUriSize(context: Context, uri: Uri): Long {
        var size = 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) size = c.getLong(0)
        }
        return size
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }
}
