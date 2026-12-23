package com.adamixeraiop.android.eclipsehome.core

import android.app.assist.AssistStructure
import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AssistScreenSnapshot(
    val capturedAtMs: Long = 0L,
    val summaryText: String = "",
    val screenshot: Bitmap? = null
)

/**
 * Holds transient assist screen text and optional screenshot captured by
 * [EclipseVoiceInteractionSession] when the user long-presses the phone Home button.
 */
object EclipseAssistContextHolder {
    private val _snapshot = MutableStateFlow(AssistScreenSnapshot())
    val snapshot: StateFlow<AssistScreenSnapshot> = _snapshot.asStateFlow()

    fun updateFromAssistText(summary: String) {
        val clean = summary.trim()
        if (clean.isEmpty()) return
        val current = _snapshot.value
        _snapshot.value = current.copy(
            capturedAtMs = System.currentTimeMillis(),
            summaryText = clean
        )
    }

    fun updateScreenshot(bitmap: Bitmap?) {
        if (bitmap == null) return
        val current = _snapshot.value
        _snapshot.value = current.copy(
            capturedAtMs = System.currentTimeMillis(),
            screenshot = bitmap
        )
    }

    fun clear() {
        _snapshot.value = AssistScreenSnapshot()
    }

    fun extractAssistSummary(structure: AssistStructure?, fallbackDescription: String = ""): String {
        val lines = LinkedHashSet<String>()
        if (structure != null) {
            val count = structure.windowNodeCount.coerceAtMost(4)
            for (i in 0 until count) {
                val window = structure.getWindowNodeAt(i)
                collectNodeText(window.rootViewNode, lines, maxItems = 40)
                if (lines.size >= 40) break
            }
        }
        val joined = lines.joinToString(" | ")
        return when {
            joined.isNotBlank() && fallbackDescription.isNotBlank() -> "$fallbackDescription\n$joined"
            joined.isNotBlank() -> joined
            else -> fallbackDescription.trim()
        }
    }

    private fun collectNodeText(
        node: AssistStructure.ViewNode?,
        out: LinkedHashSet<String>,
        maxItems: Int
    ) {
        if (node == null || out.size >= maxItems) return
        val txt = node.text?.toString()?.trim()
            ?: node.contentDescription?.toString()?.trim()
        if (!txt.isNullOrBlank() && txt.length in 2..120) {
            out.add(txt)
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectNodeText(node.getChildAt(i), out, maxItems)
        }
    }
}
