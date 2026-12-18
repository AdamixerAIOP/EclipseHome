package com.example.core

import android.content.Context
import java.io.File
import java.util.UUID

data class AiSvgMetadata(
    val filePath: String,
    val svgContent: String,
    val title: String,
    val prompt: String
)

object AiSvgSynth {
    private const val TAG = "AiSvgSynth"

    fun generateFallbackSvg(context: Context, prompt: String, rawGeneratedText: String = ""): AiSvgMetadata {
        val cleanPrompt = prompt.ifBlank { "Vector Graphic Illustration" }
        val title = cleanPrompt.take(30)
        val extractedSvg = extractSvgTag(rawGeneratedText)
        val svgContent = extractedSvg.ifBlank {
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="100%" height="100%">
              <defs>
                <linearGradient id="bgGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stop-color="#1E293B" />
                  <stop offset="100%" stop-color="#0F172A" />
                </linearGradient>
                <linearGradient id="accentGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                  <stop offset="0%" stop-color="#38BDF8" />
                  <stop offset="100%" stop-color="#818CF8" />
                </linearGradient>
              </defs>
              <rect width="512" height="512" rx="64" fill="url(#bgGrad)" />
              <circle cx="256" cy="220" r="110" fill="none" stroke="url(#accentGrad)" stroke-width="14" stroke-dasharray="20 10" />
              <path d="M256 150 L310 260 L202 260 Z" fill="url(#accentGrad)" opacity="0.9" />
              <circle cx="256" cy="220" r="45" fill="#F8FAFC" />
              <text x="256" y="410" font-family="system-ui, -apple-system, sans-serif" font-size="24" font-weight="bold" fill="#F1F5F9" text-anchor="middle">$title</text>
            </svg>
            """.trimIndent()
        }

        val dir = File(context.cacheDir, "uranium_svgs").apply { mkdirs() }
        val file = File(dir, "vector_${UUID.randomUUID().toString().take(8)}.svg")
        file.writeText(svgContent, Charsets.UTF_8)

        return AiSvgMetadata(
            filePath = file.absolutePath,
            svgContent = svgContent,
            title = title,
            prompt = cleanPrompt
        )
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
