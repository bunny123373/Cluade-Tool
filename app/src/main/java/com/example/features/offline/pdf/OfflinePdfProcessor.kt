package com.example.features.offline.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.FileShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class PdfInfoReport(
    val displayName: String,
    val pageCount: Int,
    val firstPageWidthPts: Int,
    val firstPageHeightPts: Int,
    val fileSizeBytes: Long
)

object OfflinePdfProcessor {

    suspend fun inspectPdf(context: Context, uri: Uri): Result<PdfInfoReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                var name = "Document.pdf"
                var size = 0L
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (c.moveToFirst()) {
                        if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                        if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                    }
                }
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        var w = 0
                        var h = 0
                        if (count > 0) {
                            renderer.openPage(0).use { page ->
                                w = page.width
                                h = page.height
                            }
                        }
                        PdfInfoReport(
                            displayName = name,
                            pageCount = count,
                            firstPageWidthPts = w,
                            firstPageHeightPts = h,
                            fileSizeBytes = size
                        )
                    }
                } ?: error("Unable to open PDF document.")
            }
        }

    suspend fun renderPage(context: Context, uri: Uri, pageIndex: Int): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount == 0) error("PDF has no pages.")
                        val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val scale = 2f
                            val width = (page.width * scale).toInt().coerceIn(300, 1800)
                            val height = (page.height * scale).toInt().coerceIn(300, 2500)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                } ?: error("Unable to open PDF for rendering.")
            }
        }

    suspend fun mergePdfs(context: Context, uris: List<Uri>): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (uris.size < 2) error("Select at least 2 PDF files to merge.")
                val outputDoc = PdfDocument()
                var pageCounter = 1
                try {
                    for (uri in uris) {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                for (i in 0 until renderer.pageCount) {
                                    renderer.openPage(i).use { srcPage ->
                                        val w = srcPage.width.coerceAtLeast(200)
                                        val h = srcPage.height.coerceAtLeast(200)
                                        val bmp = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(Color.WHITE)
                                        try {
                                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                            val pageInfo = PdfDocument.PageInfo.Builder(w, h, pageCounter++).create()
                                            val outPage = outputDoc.startPage(pageInfo)
                                            val canvas: Canvas = outPage.canvas
                                            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                                            canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), paint)
                                            outputDoc.finishPage(outPage)
                                        } finally {
                                            bmp.recycle()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (pageCounter == 1) error("No pages could be read from the selected PDFs.")
                    val outFile = File(
                        FileShareHelper.getExportsDir(context),
                        "merged_${System.currentTimeMillis()}.pdf"
                    )
                    FileOutputStream(outFile).use { fos ->
                        outputDoc.writeTo(fos)
                    }
                    outFile
                } finally {
                    outputDoc.close()
                }
            }
        }

    /**
     * Copies a picked PDF Uri to local exports directory so it can be shared cleanly via FileProvider.
     */
    suspend fun copyPdfToShareFile(context: Context, uri: Uri, filename: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = filename.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
                val dest = File(FileShareHelper.getExportsDir(context), safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to read PDF.")
                dest
            }
        }
}
