package com.example.features.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class ChatAttachmentType(val badgeLabel: String) {
    PHOTO("Photo OCR"),
    PDF("PDF Doc")
}

data class ChatAttachmentDraft(
    val type: ChatAttachmentType,
    val displayName: String,
    val sourceUri: Uri,
    val pageCount: Int = 1,
    val extractedText: String = "",
    val isExtracting: Boolean = false,
    val progressLabel: String = "",
    val errorMessage: String? = null
)

/**
 * Zero-permission on-device extractor for AI Chat photo and PDF attachments.
 * Uses bundled ML Kit Text Recognition for photos and Android's native PdfRenderer + ML Kit OCR
 * for up to 12 PDF pages so any xKiro text model can perform grounded Q&A locally.
 */
object ChatAttachmentExtractor {
    const val MAX_PDF_PAGES = 12
    const val MAX_GROUNDING_CHARS = 18_000

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: fallback
    }

    suspend fun extractFromPhoto(
        context: Context,
        uri: Uri,
        onProgress: (String) -> Unit = {}
    ): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress("Scanning photo text on-device…")
            val image = InputImage.fromFilePath(context, uri)
            val text = recognizeImage(image).trim()
            val clipped = text.take(MAX_GROUNDING_CHARS)
            clipped to 1
        }
    }

    suspend fun extractFromPdf(
        context: Context,
        uri: Uri,
        onProgress: (String) -> Unit = {}
    ): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("Unable to open selected PDF document.")
            val combined = StringBuilder()
            var totalPages = 0
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    totalPages = renderer.pageCount
                    if (totalPages == 0) error("This PDF has 0 pages.")
                    val pagesToScan = totalPages.coerceAtMost(MAX_PDF_PAGES)
                    for (index in 0 until pagesToScan) {
                        onProgress("Scanning PDF page ${index + 1} of $pagesToScan…")
                        renderer.openPage(index).use { page ->
                            val scale = 2.0f
                            val width = (page.width * scale).toInt().coerceIn(640, 2000)
                            val height = (page.height * scale).toInt().coerceIn(640, 2600)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageText = recognizeImage(InputImage.fromBitmap(bitmap, 0)).trim()
                                if (pageText.isNotEmpty()) {
                                    combined.append("--- Page ${index + 1} ---\n")
                                    combined.append(pageText)
                                    combined.append("\n\n")
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        if (combined.length >= MAX_GROUNDING_CHARS) break
                    }
                }
            }
            combined.toString().trim().take(MAX_GROUNDING_CHARS) to totalPages
        }
    }

    fun buildGroundedPromptPayload(
        userQuestion: String,
        attachment: ChatAttachmentDraft
    ): String {
        val header = when (attachment.type) {
            ChatAttachmentType.PHOTO -> "[Attached Photo: ${attachment.displayName}]"
            ChatAttachmentType.PDF -> "[Attached PDF: ${attachment.displayName} • ${attachment.pageCount} page(s)]"
        }
        val body = attachment.extractedText.trim().take(MAX_GROUNDING_CHARS)
        return buildString {
            appendLine(header)
            appendLine("Extracted document/image text (on-device):")
            appendLine("\"\"\"")
            appendLine(body)
            appendLine("\"\"\"")
            appendLine()
            appendLine("User question:")
            append(userQuestion.trim())
        }
    }

    fun buildVisibleUserMessage(
        userQuestion: String,
        attachment: ChatAttachmentDraft
    ): String {
        val badge = when (attachment.type) {
            ChatAttachmentType.PHOTO -> "📎 Photo: ${attachment.displayName}"
            ChatAttachmentType.PDF -> "📄 PDF: ${attachment.displayName} (${attachment.pageCount}p)"
        }
        return "$badge\n${userQuestion.trim()}"
    }

    private suspend fun recognizeImage(inputImage: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(result.text)
                }
                .addOnFailureListener { err ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }
}
