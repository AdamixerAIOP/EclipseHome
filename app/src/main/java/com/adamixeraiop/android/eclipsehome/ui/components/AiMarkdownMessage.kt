package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import kotlinx.coroutines.delay

sealed interface AiMarkdownBlock {
    data class Heading(val text: String, val level: Int) : AiMarkdownBlock
    data class Paragraph(val text: String) : AiMarkdownBlock
    data class BulletItem(val marker: String, val text: String) : AiMarkdownBlock
    data class CodeBlock(val language: String, val code: String) : AiMarkdownBlock
}

object AiMarkdownParser {
    private val FENCE_START = Regex("""^\s*```([a-zA-Z0-9_+\-#.]*)\s*$""")
    private val FENCE_END = Regex("""^\s*```\s*$""")
    private val HEADING = Regex("""^\s*(#{1,4})\s+(.+)$""")
    private val NUMBERED_HEADING = Regex("""^\s*(\d+\.\s+[A-Z][^\n:]{2,64})\s*$""")
    private val BULLET = Regex("""^\s*[-*•]\s+(.+)$""")
    private val ORDERED = Regex("""^\s*(\d+)\.\s+(.+)$""")

    fun parse(raw: String): List<AiMarkdownBlock> {
        if (raw.isBlank()) return emptyList()
        val lines = raw.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<AiMarkdownBlock>()
        var inCode = false
        var codeLang = ""
        val codeBuf = StringBuilder()
        val paraBuf = mutableListOf<String>()

        fun flushParagraph() {
            if (paraBuf.isNotEmpty()) {
                blocks += AiMarkdownBlock.Paragraph(paraBuf.joinToString("\n").trim())
                paraBuf.clear()
            }
        }

        for (line in lines) {
            if (inCode) {
                if (FENCE_END.matches(line)) {
                    blocks += AiMarkdownBlock.CodeBlock(
                        language = codeLang.ifBlank { "code" },
                        code = codeBuf.toString().trimEnd()
                    )
                    codeBuf.clear()
                    codeLang = ""
                    inCode = false
                } else {
                    if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                    codeBuf.append(line)
                }
                continue
            }

            val fence = FENCE_START.matchEntire(line)
            if (fence != null) {
                flushParagraph()
                inCode = true
                codeLang = fence.groupValues[1].trim()
                continue
            }

            if (line.isBlank()) {
                flushParagraph()
                continue
            }

            val headingMatch = HEADING.matchEntire(line)
            if (headingMatch != null) {
                flushParagraph()
                blocks += AiMarkdownBlock.Heading(
                    text = headingMatch.groupValues[2].trim(),
                    level = headingMatch.groupValues[1].length
                )
                continue
            }

            val bulletMatch = BULLET.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                blocks += AiMarkdownBlock.BulletItem("•", bulletMatch.groupValues[1].trim())
                continue
            }

            val orderedMatch = ORDERED.matchEntire(line)
            if (orderedMatch != null) {
                flushParagraph()
                if (NUMBERED_HEADING.matches(line) && !line.contains("`") && line.length <= 58) {
                    blocks += AiMarkdownBlock.Heading(line.trim(), level = 3)
                } else {
                    blocks += AiMarkdownBlock.BulletItem("${orderedMatch.groupValues[1]}.", orderedMatch.groupValues[2].trim())
                }
                continue
            }

            paraBuf += line
        }

        if (inCode) {
            blocks += AiMarkdownBlock.CodeBlock(
                language = codeLang.ifBlank { "code" },
                code = codeBuf.toString().trimEnd()
            )
        } else {
            flushParagraph()
        }

        return blocks
    }
}

@Composable
fun AiMarkdownMessageBody(
    text: String,
    textColor: Color = EclipseTheme.palette.inkPrimary,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val blocks = remember(text) { AiMarkdownParser.parse(text) }
    val inlineCodeBg = palette.cardHighlightedColor

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is AiMarkdownBlock.Heading -> {
                    Text(
                        text = buildInlineStyledText(block.text, inlineCodeBg, palette.inkPrimary),
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.titleSmall
                        },
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        lineHeight = 26.sp
                    )
                }

                is AiMarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineStyledText(block.text, inlineCodeBg, palette.inkPrimary),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        lineHeight = 25.sp
                    )
                }

                is AiMarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            modifier = Modifier.width(if (block.marker.length <= 1) 18.dp else 26.dp)
                        )
                        Text(
                            text = buildInlineStyledText(block.text, inlineCodeBg, palette.inkPrimary),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            lineHeight = 25.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is AiMarkdownBlock.CodeBlock -> {
                    AiCodeBlockCard(
                        language = block.language,
                        code = block.code
                    )
                }
            }
        }
    }
}

@Composable
fun AiCodeBlockCard(
    language: String,
    code: String,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_code_block_card"),
        shape = RoundedCornerShape(22.dp),
        color = palette.cardColor
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    },
                    modifier = Modifier.testTag("ai_code_copy_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied code" else "Copy code",
                        tint = if (copied) EmeraldSafe else palette.inkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, bottom = 18.dp, top = 2.dp)
            ) {
                Text(
                    text = code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = palette.inkPrimary
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

private fun buildInlineStyledText(
    raw: String,
    inlineCodeBg: Color,
    inlineCodeFg: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        // Inline code: `...`
        if (raw[i] == '`') {
            val end = raw.indexOf('`', i + 1)
            if (end > i + 1) {
                val content = raw.substring(i + 1, end)
                val start = length
                append(" ")
                append(content)
                append(" ")
                addStyle(
                    style = SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        background = inlineCodeBg,
                        color = inlineCodeFg
                    ),
                    start = start,
                    end = length
                )
                i = end + 1
                continue
            }
        }
        // Bold: **...**
        if (i + 1 < raw.length && raw[i] == '*' && raw[i + 1] == '*') {
            val end = raw.indexOf("**", i + 2)
            if (end > i + 2) {
                val content = raw.substring(i + 2, end)
                val start = length
                append(content)
                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.Bold),
                    start = start,
                    end = length
                )
                i = end + 2
                continue
            }
        }
        append(raw[i])
        i++
    }
}
