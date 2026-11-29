package com.example.features.offline.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.example.core.FileShareHelper
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object QrCodeHelper {

    fun buildWifiPayload(ssid: String, password: String, security: String): String {
        fun escape(v: String) = v
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")

        val secCode = when (security) {
            "WPA/WPA2" -> "WPA"
            "WEP" -> "WEP"
            else -> "nopass"
        }
        return if (secCode == "nopass") {
            "WIFI:T:nopass;S:${escape(ssid)};;"
        } else {
            "WIFI:T:$secCode;S:${escape(ssid)};P:${escape(password)};;"
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Result<Bitmap> = runCatching {
        if (content.isBlank()) error("Enter content to generate a QR code.")
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 2
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun saveQrBitmapToCache(context: Context, bitmap: Bitmap): File {
        val outFile = File(
            FileShareHelper.getExportsDir(context),
            "qr_${System.currentTimeMillis()}.png"
        )
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        return outFile
    }
}
