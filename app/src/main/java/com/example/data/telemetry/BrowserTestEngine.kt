package com.example.data.telemetry

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.webkit.WebView
import java.io.File
import java.io.FileOutputStream

/**
 * Handles real screenshot bitmap capture from active Android WebView instances,
 * screenshot persistence to filesDir/screenshots, and authorized external Chrome launches.
 */
object BrowserTestEngine {

    fun screenshotDirectory(context: Context): File {
        val dir = File(context.filesDir, "screenshots")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getScreenshotFile(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(screenshotDirectory(context), fileName)
        return if (file.exists()) file else null
    }

    fun captureWebViewScreenshot(context: Context, webView: WebView, prefix: String = "qf_shot"): String? {
        return try {
            val width = webView.width.coerceAtLeast(360)
            val height = webView.height.coerceAtLeast(640)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            webView.draw(canvas)

            val fileName = "${prefix}_${System.currentTimeMillis()}.png"
            val outFile = File(screenshotDirectory(context), fileName)
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
            }
            bitmap.recycle()
            fileName
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeTestUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return "https://www.youtube.com"
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun detectPlatformLabel(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("tiktok.com") -> "TikTok"
            lower.contains("youtube.com") || lower.contains("youtu.be") -> "YouTube"
            else -> "Chrome Web"
        }
    }

    fun openInExternalBrowser(context: Context, rawUrl: String): Result<Unit> {
        return try {
            val url = normalizeTestUrl(rawUrl)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
