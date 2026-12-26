package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.adamixeraiop.android.eclipsehome.BuildConfig
import java.io.File
import java.util.Locale

/**
 * Beta-gated visible "Eclipse AI" watermark helper for generated images and SVG exports.
 */
object MediaWatermarkHelper {
    const val WATERMARK_ID = "eclipse-watermark"
    const val WATERMARK_TEXT = "Eclipse AI"

    fun isWatermarkEnabled(context: Context): Boolean =
        BetaFeaturesStore.getInstance(context).state.value.showMediaWatermark

    fun applyWatermarkToBitmapIfEnabled(bitmap: Bitmap, enabled: Boolean): Bitmap {
        if (!enabled) return bitmap
        return applyWatermarkToBitmap(bitmap)
    }

    fun applyWatermarkToBitmap(source: Bitmap, label: String = WATERMARK_TEXT): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val result = if (source.config == Bitmap.Config.ARGB_8888 && source.isMutable) {
            source.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val canvas = Canvas(result)
        val minDim = minOf(w, h).toFloat()
        val pad = (minDim * 0.032f).coerceIn(10f, 36f)
        val textSize = (minDim * 0.036f).coerceIn(14f, 44f)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(242, 245, 247, 251)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metrics = textPaint.fontMetrics
        val textWidth = textPaint.measureText(label)
        val pillHeight = textSize * 1.68f
        val iconRadius = textSize * 0.34f
        val horizPad = textSize * 0.65f
        val pillWidth = horizPad * 2f + iconRadius * 2.2f + textSize * 0.35f + textWidth
        val left = (w - pad - pillWidth).coerceAtLeast(pad)
        val top = (h - pad - pillHeight).coerceAtLeast(pad)
        val rect = RectF(left, top, left + pillWidth, top + pillHeight)
        val corner = pillHeight * 0.5f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(176, 11, 15, 24)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.0025f).coerceIn(1.2f, 3f)
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)
        canvas.drawRoundRect(rect, corner, corner, borderPaint)

        val dotCx = left + horizPad + iconRadius
        val dotCy = rect.centerY()
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 96, 165, 250)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(dotCx, dotCy, iconRadius, accentPaint)

        val textX = dotCx + iconRadius + textSize * 0.42f
        val textY = rect.centerY() - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(label, textX, textY, textPaint)
        return result
    }

    fun applyWatermarkToSvgIfEnabled(svgMarkup: String, enabled: Boolean): String {
        if (!enabled) return svgMarkup
        return applyWatermarkToSvg(svgMarkup)
    }

    fun applyWatermarkToSvg(svgMarkup: String, label: String = WATERMARK_TEXT): String {
        if (svgMarkup.isBlank() || !svgMarkup.contains("<svg", ignoreCase = true)) return svgMarkup
        if (svgMarkup.contains("id=\"$WATERMARK_ID\"", ignoreCase = true) ||
            svgMarkup.contains("id='$WATERMARK_ID'", ignoreCase = true)
        ) {
            return svgMarkup
        }
        val (vbX, vbY, vbW, vbH) = parseSvgViewBox(svgMarkup)
        val minDim = minOf(vbW, vbH).coerceAtLeast(64f)
        val pad = minDim * 0.032f
        val fontSize = (minDim * 0.034f).coerceIn(8f, 40f)
        val pillH = fontSize * 1.72f
        val charW = fontSize * 0.58f
        val pillW = fontSize * 1.85f + label.length * charW
        val rx = (vbX + vbW - pad - pillW).coerceAtLeast(vbX + pad)
        val ry = (vbY + vbH - pad - pillH).coerceAtLeast(vbY + pad)
        val cy = ry + pillH / 2f
        val dotR = fontSize * 0.30f
        val dotX = rx + fontSize * 0.68f
        val textX = dotX + dotR + fontSize * 0.38f
        val textY = cy + fontSize * 0.34f
        val radius = pillH / 2f
        val strokeW = (minDim * 0.0025f).coerceIn(0.8f, 3f)

        val escapedLabel = label
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val group = String.format(
            Locale.US,
            """
  <g id="%s" opacity="0.92">
    <rect x="%.2f" y="%.2f" width="%.2f" height="%.2f" rx="%.2f" fill="#0B0F18" fill-opacity="0.72" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="%.2f"/>
    <circle cx="%.2f" cy="%.2f" r="%.2f" fill="#60A5FA"/>
    <text x="%.2f" y="%.2f" fill="#F5F7FB" font-family="sans-serif" font-size="%.2f" font-weight="700">%s</text>
  </g>
""".trimEnd(),
            WATERMARK_ID,
            rx, ry, pillW, pillH, radius, strokeW,
            dotX, cy, dotR,
            textX, textY, fontSize, escapedLabel
        )

        val closeIdx = svgMarkup.lastIndexOf("</svg>", ignoreCase = true)
        return if (closeIdx >= 0) {
            svgMarkup.substring(0, closeIdx) + "\n" + group + "\n" + svgMarkup.substring(closeIdx)
        } else {
            svgMarkup + "\n" + group
        }
    }

    fun exportBitmapFileWithWatermarkIfEnabled(
        context: Context,
        sourcePath: String,
        enabled: Boolean,
        filePrefix: String = "eclipse_wm"
    ): String {
        if (!enabled) return sourcePath
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists()) return sourcePath
        val decoded = runCatching { BitmapFactory.decodeFile(sourcePath) }.getOrNull() ?: return sourcePath
        val stamped = applyWatermarkToBitmap(decoded)
        val outDir = File(context.cacheDir, "uranium_images").apply { mkdirs() }
        val outFile = File(outDir, "${filePrefix}_${System.currentTimeMillis()}.png")
        return runCatching {
            outFile.outputStream().use { fos ->
                stamped.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
            outFile.absolutePath
        }.getOrDefault(sourcePath)
    }

    private fun parseSvgViewBox(svg: String): FloatArray {
        val vbMatch = Regex(
            """viewBox\s*=\s*["']\s*([\-0-9.]+)[,\s]+([\-0-9.]+)[,\s]+([0-9.]+)[,\s]+([0-9.]+)\s*["']""",
            RegexOption.IGNORE_CASE
        ).find(svg)
        if (vbMatch != null) {
            val x = vbMatch.groupValues[1].toFloatOrNull() ?: 0f
            val y = vbMatch.groupValues[2].toFloatOrNull() ?: 0f
            val w = vbMatch.groupValues[3].toFloatOrNull() ?: 512f
            val h = vbMatch.groupValues[4].toFloatOrNull() ?: 512f
            if (w > 0f && h > 0f) return floatArrayOf(x, y, w, h)
        }
        val wMatch = Regex("""\bwidth\s*=\s*["']\s*([0-9.]+)""", RegexOption.IGNORE_CASE).find(svg)
        val hMatch = Regex("""\bheight\s*=\s*["']\s*([0-9.]+)""", RegexOption.IGNORE_CASE).find(svg)
        val w = wMatch?.groupValues?.get(1)?.toFloatOrNull()?.takeIf { it > 0f } ?: 512f
        val h = hMatch?.groupValues?.get(1)?.toFloatOrNull()?.takeIf { it > 0f } ?: 512f
        return floatArrayOf(0f, 0f, w, h)
    }
}
