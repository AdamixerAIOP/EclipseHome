package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import java.io.File
import java.util.UUID

data class AiSvgMetadata(
    val filePath: String,
    val svgContent: String,
    val title: String,
    val prompt: String,
    val styleLabel: String = "Illustration"
)

/**
 * Deterministic multi-layer fallback SVG generator used when cloud generation
 * returns unparseable XML or when local previews are required offline.
 */
object AiSvgSynth {

    fun generateFallbackSvg(
        context: Context,
        prompt: String,
        rawGeneratedText: String = "",
        styleLabel: String = "Illustration",
        transparentBackground: Boolean = false
    ): AiSvgMetadata {
        val cleanPrompt = prompt.ifBlank { "Vector Graphic Illustration" }
        val title = cleanPrompt.split(Regex("\\s+")).take(4).joinToString(" ").take(32).ifBlank { "AI Vector Art" }
        val extractedSvg = extractSvgTag(rawGeneratedText)
        val svgContent = extractedSvg.ifBlank {
            buildStyledSvg(
                title = title,
                prompt = cleanPrompt,
                styleLabel = styleLabel,
                transparentBackground = transparentBackground
            )
        }

        val dir = File(context.cacheDir, "uranium_images").apply { mkdirs() }
        val file = File(dir, "vector_${UUID.randomUUID().toString().take(8)}.svg")
        file.writeText(svgContent, Charsets.UTF_8)

        return AiSvgMetadata(
            filePath = file.absolutePath,
            svgContent = svgContent,
            title = title,
            prompt = cleanPrompt,
            styleLabel = styleLabel
        )
    }

    fun buildStyledSvg(
        title: String,
        prompt: String,
        styleLabel: String = "Illustration",
        transparentBackground: Boolean = false
    ): String {
        val lower = prompt.lowercase()
        val (c1, c2, bg1, bg2) = when {
            "neon" in lower || "cyber" in lower -> listOf("#22D3EE", "#E879F9", "#090D1A", "#1E1B4B")
            "pastel" in lower || "soft" in lower -> listOf("#A5B4FC", "#FBCFE8", "#F8FAFC", "#E0E7FF")
            "gold" in lower || "solar" in lower || "eclipse" in lower -> listOf("#FCD34D", "#F97316", "#0B1120", "#1E293B")
            "emerald" in lower || "nature" in lower || "green" in lower -> listOf("#34D399", "#06B6D4", "#052E16", "#0F172A")
            else -> listOf("#38BDF8", "#818CF8", "#0F172A", "#1E293B")
        }
        val escapedTitle = title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val bgLayer = if (transparentBackground) {
            ""
        } else {
            val rx = when (styleLabel.lowercase()) {
                "logo", "icon" -> "112"
                "badge" -> "256"
                else -> "48"
            }
            """<rect x="0" y="0" width="512" height="512" rx="$rx" fill="url(#bgGrad)" />"""
        }

        return when (styleLabel.lowercase()) {
            "badge" -> """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                  <defs>
                    <radialGradient id="bgGrad" cx="50%" cy="40%" r="65%">
                      <stop offset="0%" stop-color="$bg2" />
                      <stop offset="100%" stop-color="$bg1" />
                    </radialGradient>
                    <linearGradient id="accentGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$c1" />
                      <stop offset="100%" stop-color="$c2" />
                    </linearGradient>
                  </defs>
                  $bgLayer
                  <circle cx="256" cy="256" r="208" fill="none" stroke="url(#accentGrad)" stroke-width="14" />
                  <circle cx="256" cy="256" r="184" fill="none" stroke="$c1" stroke-width="3" opacity="0.5" />
                  <polygon points="256,118 352,248 256,368 160,248" fill="url(#accentGrad)" opacity="0.92" />
                  <circle cx="256" cy="240" r="46" fill="$bg1" />
                  <circle cx="256" cy="240" r="22" fill="$c1" />
                  <text x="256" y="424" font-size="26" font-weight="bold" fill="#F8FAFC" text-anchor="middle">$escapedTitle</text>
                </svg>
            """.trimIndent()

            "minimal" -> """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                  <defs>
                    <linearGradient id="bgGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$bg1" />
                      <stop offset="100%" stop-color="$bg2" />
                    </linearGradient>
                    <linearGradient id="accentGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$c1" />
                      <stop offset="100%" stop-color="$c2" />
                    </linearGradient>
                  </defs>
                  $bgLayer
                  <circle cx="256" cy="256" r="120" fill="none" stroke="url(#accentGrad)" stroke-width="24" />
                  <circle cx="292" cy="220" r="56" fill="$bg1" />
                  <circle cx="292" cy="220" r="18" fill="$c1" />
                </svg>
            """.trimIndent()

            "isometric" -> """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                  <defs>
                    <linearGradient id="bgGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$bg1" />
                      <stop offset="100%" stop-color="$bg2" />
                    </linearGradient>
                    <linearGradient id="topFace" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$c1" />
                      <stop offset="100%" stop-color="$c2" />
                    </linearGradient>
                  </defs>
                  $bgLayer
                  <polygon points="256,116 392,194 256,272 120,194" fill="url(#topFace)" />
                  <polygon points="120,194 256,272 256,404 120,326" fill="$c2" opacity="0.72" />
                  <polygon points="392,194 256,272 256,404 392,326" fill="$c1" opacity="0.55" />
                  <polygon points="256,164 316,198 256,232 196,198" fill="#F8FAFC" opacity="0.82" />
                </svg>
            """.trimIndent()

            else -> """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                  <defs>
                    <linearGradient id="bgGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$bg2" />
                      <stop offset="100%" stop-color="$bg1" />
                    </linearGradient>
                    <radialGradient id="haloGrad" cx="50%" cy="42%" r="50%">
                      <stop offset="0%" stop-color="$c1" stop-opacity="0.48" />
                      <stop offset="100%" stop-color="$c2" stop-opacity="0" />
                    </radialGradient>
                    <linearGradient id="accentGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$c1" />
                      <stop offset="100%" stop-color="$c2" />
                    </linearGradient>
                  </defs>
                  $bgLayer
                  <circle cx="256" cy="224" r="176" fill="url(#haloGrad)" />
                  <circle cx="256" cy="224" r="118" fill="none" stroke="url(#accentGrad)" stroke-width="14" />
                  <path d="M256 128 L334 276 L178 276 Z" fill="url(#accentGrad)" opacity="0.92" />
                  <circle cx="256" cy="224" r="44" fill="$bg1" />
                  <circle cx="256" cy="224" r="18" fill="#F8FAFC" />
                  <text x="256" y="420" font-size="24" font-weight="bold" fill="#F1F5F9" text-anchor="middle">$escapedTitle</text>
                </svg>
            """.trimIndent()
        }
    }

    private fun extractSvgTag(text: String): String {
        if (text.isBlank()) return ""
        val start = text.indexOf("<svg", ignoreCase = true)
        val end = text.lastIndexOf("</svg>", ignoreCase = true)
        if (start != -1 && end != -1 && end > start) {
            return text.substring(start, end + 6).trim()
        }
        return ""
    }
}
