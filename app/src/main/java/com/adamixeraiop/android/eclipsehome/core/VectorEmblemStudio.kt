package com.adamixeraiop.android.eclipsehome.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Hexagon
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import java.util.Locale

enum class VectorEmblemMotif(
    val id: String,
    val label: String,
    val description: String
) {
    SOLAR_ECLIPSE(
        id = "solar_eclipse",
        label = "Solar Eclipse",
        description = "Luminous solar corona ring with eclipsed obsidian core"
    ),
    COSMIC_PRISM(
        id = "cosmic_prism",
        label = "Cosmic Prism",
        description = "Interlocking triangular faceted prism facets"
    ),
    SMART_SHIELD(
        id = "smart_shield",
        label = "Smart Shield",
        description = "Geometric crest with smart home node pathways"
    ),
    ORBIT_HALO(
        id = "orbit_halo",
        label = "Orbit Halo",
        description = "Dual planetary orbits encircling a luminous core"
    ),
    OBSIDIAN_STAR(
        id = "obsidian_star",
        label = "Obsidian Star",
        description = "8-point astronomical celestial emblem"
    ),
    MINIMAL_HEX(
        id = "minimal_hex",
        label = "Minimal Hex",
        description = "Hexagonal telemetry chamber with monogram"
    );

    companion object {
        fun fromId(id: String?): VectorEmblemMotif =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SOLAR_ECLIPSE
    }
}

enum class VectorEmblemPalette(
    val id: String,
    val label: String,
    val bgHex: Long,
    val primaryHex: Long,
    val accentHex: Long,
    val glowHex: Long
) {
    OBSIDIAN_GOLD(
        id = "obsidian_gold",
        label = "Obsidian Gold",
        bgHex = 0xFF0B101D,
        primaryHex = 0xFFF59E0B,
        accentHex = 0xFFFBBF24,
        glowHex = 0x66FDE68A
    ),
    URANIUM_CYAN(
        id = "uranium_cyan",
        label = "Uranium Cyan",
        bgHex = 0xFF07121F,
        primaryHex = 0xFF06B6D4,
        accentHex = 0xFF38BDF8,
        glowHex = 0x6667E8F9
    ),
    VIOLET_ORCHID(
        id = "violet_orchid",
        label = "Electric Violet",
        bgHex = 0xFF130924,
        primaryHex = 0xFFA855F7,
        accentHex = 0xFFC084FC,
        glowHex = 0x66E9D5FF
    ),
    EMERALD_PULSE(
        id = "emerald_pulse",
        label = "Emerald Pulse",
        bgHex = 0xFF041A14,
        primaryHex = 0xFF10B981,
        accentHex = 0xFF34D399,
        glowHex = 0x66A7F3D0
    ),
    SOLAR_AMBER(
        id = "solar_amber",
        label = "Solar Amber",
        bgHex = 0xFF180E09,
        primaryHex = 0xFFF97316,
        accentHex = 0xFFFB923C,
        glowHex = 0x66FED7AA
    ),
    TITANIUM_STEALTH(
        id = "titanium_stealth",
        label = "Titanium Stealth",
        bgHex = 0xFF0D1117,
        primaryHex = 0xFFFFFFFF,
        accentHex = 0xFF94A3B8,
        glowHex = 0x55E2E8F0
    );

    companion object {
        fun fromId(id: String?): VectorEmblemPalette =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OBSIDIAN_GOLD
    }
}

data class VectorEmblemSpec(
    val motif: VectorEmblemMotif = VectorEmblemMotif.SOLAR_ECLIPSE,
    val palette: VectorEmblemPalette = VectorEmblemPalette.OBSIDIAN_GOLD,
    val initials: String = "EH",
    val showGlowRing: Boolean = true,
    val showMonogram: Boolean = true
)

object VectorEmblemRenderer {

    fun suggestSpecFromPrompt(prompt: String): VectorEmblemSpec {
        val lower = prompt.lowercase(Locale.ROOT)

        val motif = when {
            "shield" in lower || "guard" in lower || "secure" in lower || "lock" in lower -> VectorEmblemMotif.SMART_SHIELD
            "star" in lower || "celestial" in lower || "spark" in lower || "nova" in lower -> VectorEmblemMotif.OBSIDIAN_STAR
            "prism" in lower || "triangle" in lower || "crystal" in lower || "facet" in lower -> VectorEmblemMotif.COSMIC_PRISM
            "orbit" in lower || "planet" in lower || "ring" in lower || "atom" in lower -> VectorEmblemMotif.ORBIT_HALO
            "hex" in lower || "hive" in lower || "mesh" in lower || "cube" in lower -> VectorEmblemMotif.MINIMAL_HEX
            else -> VectorEmblemMotif.SOLAR_ECLIPSE
        }

        val palette = when {
            "cyan" in lower || "blue" in lower || "teal" in lower || "neon" in lower || "uranium" in lower -> VectorEmblemPalette.URANIUM_CYAN
            "violet" in lower || "purple" in lower || "orchid" in lower || "magenta" in lower -> VectorEmblemPalette.VIOLET_ORCHID
            "green" in lower || "emerald" in lower || "lime" in lower || "mint" in lower -> VectorEmblemPalette.EMERALD_PULSE
            "amber" in lower || "orange" in lower || "fire" in lower || "warm" in lower -> VectorEmblemPalette.SOLAR_AMBER
            "white" in lower || "black" in lower || "monochrome" in lower || "silver" in lower || "titanium" in lower -> VectorEmblemPalette.TITANIUM_STEALTH
            else -> VectorEmblemPalette.OBSIDIAN_GOLD
        }

        val cleanInitials = extractInitials(prompt).ifBlank { "EH" }

        return VectorEmblemSpec(
            motif = motif,
            palette = palette,
            initials = cleanInitials.take(2).uppercase(Locale.ROOT),
            showGlowRing = true,
            showMonogram = cleanInitials.isNotBlank()
        )
    }

    private fun extractInitials(prompt: String): String {
        val words = prompt.trim().split(Regex("[^A-Za-z0-9]+")).filter { it.isNotBlank() }
        val acronymWord = words.firstOrNull { it.length in 2..3 && it.all { ch -> ch.isUpperCase() } }
        if (acronymWord != null) return acronymWord.take(2)
        val meaningful = words.filterNot { it.lowercase(Locale.ROOT) in listOf("logo", "icon", "app", "custom", "sleek", "modern", "glow", "for", "the", "and", "emblem") }
        return when {
            meaningful.size >= 2 -> "${meaningful[0].first()}${meaningful[1].first()}"
            meaningful.size == 1 && meaningful[0].length >= 2 -> meaningful[0].take(2)
            else -> "EH"
        }
    }

    fun renderToBitmap(spec: VectorEmblemSpec, sizePx: Int = 512): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val size = sizePx.toFloat()
        val center = size / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center,
                center,
                size * 0.7f,
                spec.palette.bgHex.toInt(),
                Color.BLACK,
                Shader.TileMode.CLAMP
            )
        }

        // Draw rounded squircle badge base
        val squircleRect = RectF(size * 0.04f, size * 0.04f, size * 0.96f, size * 0.96f)
        val cornerRadius = size * 0.26f
        canvas.drawRoundRect(squircleRect, cornerRadius, cornerRadius, bgPaint)

        // Draw ambient glow corona
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center,
                center,
                size * 0.46f,
                intArrayOf(spec.palette.glowHex.toInt(), Color.TRANSPARENT),
                floatArrayOf(0.4f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(center, center, size * 0.46f, glowPaint)

        // Draw outer hairline border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.015f
            shader = LinearGradient(
                0f, 0f, size, size,
                spec.palette.accentHex.toInt(),
                spec.palette.primaryHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(squircleRect, cornerRadius, cornerRadius, borderPaint)

        // Draw outer accent glow ring if enabled
        if (spec.showGlowRing) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.018f
                color = spec.palette.primaryHex.toInt()
                alpha = 210
            }
            canvas.drawCircle(center, center, size * 0.38f, ringPaint)

            val fineRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.006f
                color = spec.palette.accentHex.toInt()
                alpha = 140
            }
            canvas.drawCircle(center, center, size * 0.405f, fineRingPaint)
        }

        // Render selected geometric motif
        renderMotif(canvas, spec, center, size)

        // Render monogram if specified
        if (spec.showMonogram && spec.initials.isNotBlank()) {
            renderMonogram(canvas, spec, center, size)
        }

        return bitmap
    }

    private fun renderMotif(canvas: Canvas, spec: VectorEmblemSpec, center: Float, size: Float) {
        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.032f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                center - size * 0.3f, center - size * 0.3f,
                center + size * 0.3f, center + size * 0.3f,
                spec.palette.accentHex.toInt(),
                spec.palette.primaryHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }

        val fillAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                center, center, size * 0.28f,
                spec.palette.accentHex.toInt(),
                spec.palette.primaryHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }

        when (spec.motif) {
            VectorEmblemMotif.SOLAR_ECLIPSE -> {
                // Sun corona arc
                val oval = RectF(center - size * 0.24f, center - size * 0.24f, center + size * 0.24f, center + size * 0.24f)
                canvas.drawArc(oval, -60f, 240f, false, primaryPaint)

                // Corona beads
                val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = spec.palette.accentHex.toInt()
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(center + size * 0.24f * 0.5f, center - size * 0.24f * 0.866f, size * 0.024f, beadPaint)

                // Eclipsing obsidian circle
                val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = spec.palette.bgHex.toInt()
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(center + size * 0.02f, center + size * 0.02f, size * 0.17f, moonPaint)
            }

            VectorEmblemMotif.COSMIC_PRISM -> {
                val path = Path().apply {
                    moveTo(center, center - size * 0.26f)
                    lineTo(center + size * 0.24f, center + size * 0.18f)
                    lineTo(center - size * 0.24f, center + size * 0.18f)
                    close()
                }
                canvas.drawPath(path, primaryPaint)

                // Internal prism facet line
                val innerPath = Path().apply {
                    moveTo(center, center - size * 0.26f)
                    lineTo(center, center + size * 0.18f)
                }
                canvas.drawPath(innerPath, primaryPaint.apply { strokeWidth = size * 0.016f })
            }

            VectorEmblemMotif.SMART_SHIELD -> {
                val shieldPath = Path().apply {
                    moveTo(center, center - size * 0.26f)
                    cubicTo(
                        center + size * 0.22f, center - size * 0.26f,
                        center + size * 0.24f, center - size * 0.05f,
                        center + size * 0.20f, center + size * 0.08f
                    )
                    cubicTo(
                        center + size * 0.16f, center + size * 0.18f,
                        center + size * 0.06f, center + size * 0.24f,
                        center, center + size * 0.28f
                    )
                    cubicTo(
                        center - size * 0.06f, center + size * 0.24f,
                        center - size * 0.16f, center + size * 0.18f,
                        center - size * 0.20f, center + size * 0.08f
                    )
                    cubicTo(
                        center - size * 0.24f, center - size * 0.05f,
                        center - size * 0.22f, center - size * 0.26f,
                        center, center - size * 0.26f
                    )
                    close()
                }
                canvas.drawPath(shieldPath, primaryPaint)

                // Core node
                val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = spec.palette.accentHex.toInt()
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(center, center - size * 0.06f, size * 0.035f, nodePaint)
            }

            VectorEmblemMotif.ORBIT_HALO -> {
                val orbitRect1 = RectF(center - size * 0.28f, center - size * 0.12f, center + size * 0.28f, center + size * 0.12f)
                canvas.save()
                canvas.rotate(-32f, center, center)
                canvas.drawOval(orbitRect1, primaryPaint)
                canvas.restore()

                val orbitRect2 = RectF(center - size * 0.28f, center - size * 0.12f, center + size * 0.28f, center + size * 0.12f)
                canvas.save()
                canvas.rotate(38f, center, center)
                canvas.drawOval(orbitRect2, primaryPaint)
                canvas.restore()

                // Center nucleus
                canvas.drawCircle(center, center, size * 0.045f, fillAccentPaint)
            }

            VectorEmblemMotif.OBSIDIAN_STAR -> {
                val starPath = Path()
                val outerR = size * 0.28f
                val innerR = size * 0.11f
                for (i in 0 until 16) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = (i * Math.PI / 8.0) - (Math.PI / 2.0)
                    val x = center + (r * Math.cos(angle)).toFloat()
                    val y = center + (r * Math.sin(angle)).toFloat()
                    if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
                }
                starPath.close()
                canvas.drawPath(starPath, primaryPaint)
            }

            VectorEmblemMotif.MINIMAL_HEX -> {
                val hexPath = Path()
                val hexR = size * 0.26f
                for (i in 0 until 6) {
                    val angle = (i * Math.PI / 3.0) - (Math.PI / 6.0)
                    val x = center + (hexR * Math.cos(angle)).toFloat()
                    val y = center + (hexR * Math.sin(angle)).toFloat()
                    if (i == 0) hexPath.moveTo(x, y) else hexPath.lineTo(x, y)
                }
                hexPath.close()
                canvas.drawPath(hexPath, primaryPaint)

                val innerHexPath = Path()
                val innerR = size * 0.16f
                for (i in 0 until 6) {
                    val angle = (i * Math.PI / 3.0) - (Math.PI / 6.0)
                    val x = center + (innerR * Math.cos(angle)).toFloat()
                    val y = center + (innerR * Math.sin(angle)).toFloat()
                    if (i == 0) innerHexPath.moveTo(x, y) else innerHexPath.lineTo(x, y)
                }
                innerHexPath.close()
                canvas.drawPath(innerHexPath, primaryPaint.apply { strokeWidth = size * 0.014f })
            }
        }
    }

    private fun renderMonogram(canvas: Canvas, spec: VectorEmblemSpec, center: Float, size: Float) {
        val clean = spec.initials.trim().take(2).uppercase(Locale.ROOT)
        if (clean.isEmpty()) return

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = size * (if (clean.length == 1) 0.16f else 0.13f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(size * 0.02f, 0f, 0f, spec.palette.primaryHex.toInt())
        }

        // Draw subtle dark backing pill so monogram remains perfectly legible over any motif
        val textWidth = textPaint.measureText(clean)
        val pillRect = RectF(
            center - textWidth * 0.72f,
            center + size * 0.14f - size * 0.08f,
            center + textWidth * 0.72f,
            center + size * 0.14f + size * 0.04f
        )
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.palette.bgHex.toInt()
            alpha = 230
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, size * 0.04f, size * 0.04f, pillPaint)

        // Draw monogram letters
        val yOffset = center + size * 0.14f
        canvas.drawText(clean, center, yOffset, textPaint)
    }
}
