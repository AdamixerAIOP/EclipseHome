package com.adamixeraiop.android.eclipsehome.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Xml
import androidx.core.graphics.PathParser
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Zero-dependency, Robolectric-safe SVG sanitizer and pure-Android Canvas renderer.
 * Supports gradients (<linearGradient>, <radialGradient>), <g> groups with inherited
 * styles and nested transforms, <rect>, <circle>, <ellipse>, <line>, <polyline>,
 * <polygon>, <path> (via AndroidX PathParser), and <text>.
 */
data class RenderedSvgResult(
    val bitmap: Bitmap,
    val drawnElements: Int,
    val gradientCount: Int
)

object SvgVectorRenderer {

    private val SVG_TAG_REGEX = Regex("""<svg\b[^>]*>.*</svg>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val XML_COMMENT_REGEX = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val DANGEROUS_BLOCK_REGEX = Regex(
        """<(script|foreignObject|iframe|object|embed|style|link|meta)\b[^>]*>.*?</\1\s*>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val DANGEROUS_SELF_CLOSING_REGEX = Regex(
        """<(script|foreignObject|iframe|object|embed|image|link|meta)\b[^>]*/?>""",
        RegexOption.IGNORE_CASE
    )
    private val EVENT_ATTR_REGEX = Regex("""\s+on[a-zA-Z0-9_-]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""", RegexOption.IGNORE_CASE)
    private val EXTERNAL_URI_ATTR_REGEX = Regex(
        """\s+(?:xlink:)?(?:href|src)\s*=\s*(?:"\s*(?:https?:|javascript:|data:|file:)[^"]*"|'\s*(?:https?:|javascript:|data:|file:)[^']*')""",
        RegexOption.IGNORE_CASE
    )
    private val CSS_URL_EXTERNAL_REGEX = Regex("""url\(\s*['"]?\s*(?!#)[^)]+\)""", RegexOption.IGNORE_CASE)
    private val VIEW_BOX_REGEX = Regex("""viewBox\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val TRANSFORM_OP_REGEX = Regex("""(translate|scale|rotate|matrix)\s*\(([^)]*)\)""", RegexOption.IGNORE_CASE)
    private val NUMBER_REGEX = Regex("""[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""")
    private val RGB_REGEX = Regex("""rgba?\(([^)]+)\)""", RegexOption.IGNORE_CASE)
    private val URL_REF_REGEX = Regex("""url\(\s*['"]?#([^)'"\s]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)

    private val NAMED_COLORS = mapOf(
        "black" to Color.BLACK,
        "white" to Color.WHITE,
        "red" to Color.rgb(239, 68, 68),
        "green" to Color.rgb(16, 185, 129),
        "blue" to Color.rgb(59, 130, 246),
        "cyan" to Color.rgb(6, 182, 212),
        "aqua" to Color.rgb(0, 255, 255),
        "teal" to Color.rgb(20, 184, 166),
        "gold" to Color.rgb(245, 198, 112),
        "yellow" to Color.rgb(250, 204, 21),
        "amber" to Color.rgb(245, 158, 11),
        "orange" to Color.rgb(249, 115, 22),
        "purple" to Color.rgb(139, 92, 246),
        "violet" to Color.rgb(124, 58, 237),
        "indigo" to Color.rgb(99, 102, 241),
        "pink" to Color.rgb(236, 72, 153),
        "magenta" to Color.rgb(217, 70, 239),
        "silver" to Color.rgb(203, 213, 225),
        "gray" to Color.rgb(148, 163, 184),
        "grey" to Color.rgb(148, 163, 184),
        "navy" to Color.rgb(15, 23, 42),
        "lime" to Color.rgb(132, 204, 22),
        "emerald" to Color.rgb(16, 185, 129),
        "transparent" to Color.TRANSPARENT
    )

    fun sanitizeSvg(raw: String): String {
        val trimmed = raw.trim()
        val extracted = SVG_TAG_REGEX.find(trimmed)?.value ?: trimmed
        var clean = extracted
            .replace(XML_COMMENT_REGEX, "")
            .replace(DANGEROUS_BLOCK_REGEX, "")
            .replace(DANGEROUS_SELF_CLOSING_REGEX, "")
            .replace(EVENT_ATTR_REGEX, "")
            .replace(EXTERNAL_URI_ATTR_REGEX, "")
            .replace(CSS_URL_EXTERNAL_REGEX, "none")
            .trim()

        if (!clean.startsWith("<svg", ignoreCase = true)) {
            clean = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">$clean</svg>"""
        }
        if (!clean.contains("xmlns=", ignoreCase = true)) {
            clean = clean.replaceFirst(
                Regex("^<svg", RegexOption.IGNORE_CASE),
                """<svg xmlns="http://www.w3.org/2000/svg""""
            )
        }
        if (!VIEW_BOX_REGEX.containsMatchIn(clean)) {
            clean = clean.replaceFirst(
                Regex("^<svg", RegexOption.IGNORE_CASE),
                """<svg viewBox="0 0 512 512""""
            )
        }
        return clean
    }

    fun renderSvgToBitmap(
        rawSvg: String,
        sizePx: Int = 512,
        backgroundColor: Int = Color.TRANSPARENT
    ): Bitmap = renderSvgWithMetrics(rawSvg, sizePx, backgroundColor).bitmap

    fun renderSvgWithMetrics(
        rawSvg: String,
        sizePx: Int = 512,
        backgroundColor: Int = Color.TRANSPARENT
    ): RenderedSvgResult {
        val safeSize = sizePx.coerceIn(64, 2048)
        val cleanSvg = sanitizeSvg(rawSvg)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)

        val gradients = mutableMapOf<String, GradientDef>()
        var viewBox = RectF(0f, 0f, 512f, 512f)
        var didTransformCanvas = false
        var drawnElements = 0

        val styleStack = ArrayDeque<StyleState>()
        styleStack.addLast(StyleState())

        val parser = Xml.newPullParser()
        parser.setInput(StringReader(cleanSvg))

        var currentGradient: GradientDef? = null
        var inDefs = false
        var insideText = false
        var textAttrs: Map<String, String> = emptyMap()
        val textBuffer = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.orEmpty().substringAfter(':').lowercase(Locale.ROOT)
                    val attrs = readAttributes(parser)

                    when (tag) {
                        "svg" -> {
                            viewBox = parseViewBox(attrs["viewbox"], attrs["width"], attrs["height"])
                            if (!didTransformCanvas) {
                                val vbW = viewBox.width().takeIf { it > 0f } ?: 512f
                                val vbH = viewBox.height().takeIf { it > 0f } ?: 512f
                                val scale = min(safeSize / vbW, safeSize / vbH)
                                val dx = (safeSize - vbW * scale) / 2f - viewBox.left * scale
                                val dy = (safeSize - vbH * scale) / 2f - viewBox.top * scale
                                canvas.save()
                                canvas.translate(dx, dy)
                                canvas.scale(scale, scale)
                                didTransformCanvas = true
                            }
                            styleStack.addLast(styleStack.last().derive(attrs))
                        }

                        "defs" -> {
                            inDefs = true
                        }

                        "lineargradient" -> {
                            val id = attrs["id"].orEmpty()
                            currentGradient = GradientDef(
                                id = id,
                                isRadial = false,
                                x1 = parseCoord(attrs["x1"], 0f, isRatio = true),
                                y1 = parseCoord(attrs["y1"], 0f, isRatio = true),
                                x2 = parseCoord(attrs["x2"], 1f, isRatio = true),
                                y2 = parseCoord(attrs["y2"], 0f, isRatio = true),
                                userSpace = attrs["gradientunits"].equals("userSpaceOnUse", ignoreCase = true),
                                hrefId = (attrs["href"] ?: attrs["xlink:href"])?.removePrefix("#")
                            )
                        }

                        "radialgradient" -> {
                            val id = attrs["id"].orEmpty()
                            currentGradient = GradientDef(
                                id = id,
                                isRadial = true,
                                cx = parseCoord(attrs["cx"], 0.5f, isRatio = true),
                                cy = parseCoord(attrs["cy"], 0.5f, isRatio = true),
                                r = parseCoord(attrs["r"], 0.5f, isRatio = true),
                                userSpace = attrs["gradientunits"].equals("userSpaceOnUse", ignoreCase = true),
                                hrefId = (attrs["href"] ?: attrs["xlink:href"])?.removePrefix("#")
                            )
                        }

                        "stop" -> {
                            currentGradient?.let { grad ->
                                val styleMap = parseInlineStyle(attrs["style"])
                                val offsetRaw = attrs["offset"] ?: styleMap["offset"] ?: "0"
                                val offset = parseOffset(offsetRaw)
                                val colorStr = attrs["stop-color"] ?: styleMap["stop-color"] ?: "#000000"
                                val opacityStr = attrs["stop-opacity"] ?: styleMap["stop-opacity"] ?: "1"
                                val opacity = opacityStr.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                                val baseColor = parseColor(colorStr) ?: Color.BLACK
                                val finalColor = applyAlpha(baseColor, opacity)
                                grad.stops.add(GradientStop(offset, finalColor))
                            }
                        }

                        "g" -> {
                            val derived = styleStack.last().derive(attrs)
                            styleStack.addLast(derived)
                            if (!inDefs) {
                                canvas.save()
                                applyTransform(canvas, attrs["transform"])
                            }
                        }

                        "text" -> {
                            if (!inDefs) {
                                insideText = true
                                textAttrs = attrs
                                textBuffer.clear()
                                styleStack.addLast(styleStack.last().derive(attrs))
                            }
                        }

                        "rect", "circle", "ellipse", "line", "polyline", "polygon", "path" -> {
                            if (!inDefs) {
                                val style = styleStack.last().derive(attrs)
                                canvas.save()
                                applyTransform(canvas, attrs["transform"])
                                drawShape(tag, attrs, style, gradients, viewBox, canvas)
                                canvas.restore()
                                drawnElements++
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    if (insideText) {
                        textBuffer.append(parser.text.orEmpty())
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().substringAfter(':').lowercase(Locale.ROOT)
                    when (tag) {
                        "defs" -> inDefs = false
                        "lineargradient", "radialgradient" -> {
                            currentGradient?.let { grad ->
                                if (grad.id.isNotBlank()) {
                                    if (grad.stops.isEmpty() && !grad.hrefId.isNullOrBlank()) {
                                        gradients[grad.hrefId]?.stops?.let { grad.stops.addAll(it) }
                                    }
                                    gradients[grad.id] = grad
                                }
                            }
                            currentGradient = null
                        }
                        "g" -> {
                            if (!inDefs) {
                                runCatching { canvas.restore() }
                            }
                            if (styleStack.size > 1) styleStack.removeLast()
                        }
                        "svg" -> {
                            if (styleStack.size > 1) styleStack.removeLast()
                        }
                        "text" -> {
                            if (insideText && !inDefs) {
                                val label = textBuffer.toString().trim()
                                if (label.isNotEmpty()) {
                                    val style = styleStack.last()
                                    canvas.save()
                                    applyTransform(canvas, textAttrs["transform"])
                                    drawTextElement(label, textAttrs, style, gradients, viewBox, canvas)
                                    canvas.restore()
                                    drawnElements++
                                }
                                insideText = false
                                if (styleStack.size > 1) styleStack.removeLast()
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (didTransformCanvas) {
            runCatching { canvas.restore() }
        }
        return RenderedSvgResult(
            bitmap = bitmap,
            drawnElements = drawnElements,
            gradientCount = gradients.size
        )
    }

    /**
     * Checks whether a rendered bitmap contains meaningful visible artwork (not all blank/transparent).
     */
    fun hasVisiblePixels(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        val step = (min(w, h) / 24).coerceAtLeast(1)
        var firstColor: Int? = null
        var distinctCount = 0
        var visibleCount = 0
        var y = step / 2
        while (y < h) {
            var x = step / 2
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                if (Color.alpha(px) > 16) {
                    visibleCount++
                    if (firstColor == null) {
                        firstColor = px
                        distinctCount = 1
                    } else if (px != firstColor) {
                        distinctCount++
                        if (distinctCount >= 2 && visibleCount >= 4) return true
                    }
                }
                x += step
            }
            y += step
        }
        return visibleCount >= 4
    }

    private fun readAttributes(parser: XmlPullParser): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (i in 0 until parser.attributeCount) {
            val name = parser.getAttributeName(i).orEmpty().lowercase(Locale.ROOT)
            val value = parser.getAttributeValue(i).orEmpty()
            map[name] = value
        }
        return map
    }

    private fun parseViewBox(rawViewBox: String?, widthAttr: String?, heightAttr: String?): RectF {
        if (!rawViewBox.isNullOrBlank()) {
            val nums = parseNumberList(rawViewBox)
            if (nums.size >= 4 && nums[2] > 0f && nums[3] > 0f) {
                return RectF(nums[0], nums[1], nums[0] + nums[2], nums[1] + nums[3])
            }
        }
        val w = widthAttr?.let { parseLength(it) }?.takeIf { it > 0f } ?: 512f
        val h = heightAttr?.let { parseLength(it) }?.takeIf { it > 0f } ?: 512f
        return RectF(0f, 0f, w, h)
    }

    private fun drawShape(
        tag: String,
        attrs: Map<String, String>,
        style: StyleState,
        gradients: Map<String, GradientDef>,
        viewBox: RectF,
        canvas: Canvas
    ) {
        val path = Path()
        val bounds = RectF()
        var isStrokeOnlyLine = false

        when (tag) {
            "rect" -> {
                val x = parseLength(attrs["x"], 0f)
                val y = parseLength(attrs["y"], 0f)
                val w = parseLength(attrs["width"], 0f)
                val h = parseLength(attrs["height"], 0f)
                if (w <= 0f || h <= 0f) return
                val rxAttr = attrs["rx"]
                val ryAttr = attrs["ry"]
                var rx = rxAttr?.let { parseLength(it, 0f) } ?: 0f
                var ry = ryAttr?.let { parseLength(it, 0f) } ?: 0f
                if (rxAttr != null && ryAttr == null) ry = rx
                if (ryAttr != null && rxAttr == null) rx = ry
                bounds.set(x, y, x + w, y + h)
                path.addRoundRect(bounds, rx.coerceAtLeast(0f), ry.coerceAtLeast(0f), Path.Direction.CW)
            }
            "circle" -> {
                val cx = parseLength(attrs["cx"], 0f)
                val cy = parseLength(attrs["cy"], 0f)
                val r = parseLength(attrs["r"], 0f)
                if (r <= 0f) return
                bounds.set(cx - r, cy - r, cx + r, cy + r)
                path.addCircle(cx, cy, r, Path.Direction.CW)
            }
            "ellipse" -> {
                val cx = parseLength(attrs["cx"], 0f)
                val cy = parseLength(attrs["cy"], 0f)
                val rx = parseLength(attrs["rx"], 0f)
                val ry = parseLength(attrs["ry"], 0f)
                if (rx <= 0f || ry <= 0f) return
                bounds.set(cx - rx, cy - ry, cx + rx, cy + ry)
                path.addOval(bounds, Path.Direction.CW)
            }
            "line" -> {
                val x1 = parseLength(attrs["x1"], 0f)
                val y1 = parseLength(attrs["y1"], 0f)
                val x2 = parseLength(attrs["x2"], 0f)
                val y2 = parseLength(attrs["y2"], 0f)
                path.moveTo(x1, y1)
                path.lineTo(x2, y2)
                bounds.set(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
                isStrokeOnlyLine = true
            }
            "polyline", "polygon" -> {
                val nums = parseNumberList(attrs["points"].orEmpty())
                if (nums.size < 4) return
                path.moveTo(nums[0], nums[1])
                var i = 2
                while (i + 1 < nums.size) {
                    path.lineTo(nums[i], nums[i + 1])
                    i += 2
                }
                if (tag == "polygon") path.close()
                path.computeBounds(bounds, true)
            }
            "path" -> {
                val d = attrs["d"].orEmpty().trim()
                if (d.isEmpty()) return
                val parsed = runCatching { PathParser.createPathFromPathData(d) }.getOrNull() ?: return
                path.set(parsed)
                if (style.fillRule.equals("evenodd", ignoreCase = true)) {
                    path.fillType = Path.FillType.EVEN_ODD
                }
                path.computeBounds(bounds, true)
            }
            else -> return
        }

        val shapeBounds = if (bounds.width() > 0f || bounds.height() > 0f) bounds else viewBox

        // Fill pass
        if (!isStrokeOnlyLine && !style.fill.equals("none", ignoreCase = true)) {
            val fillAlpha = (style.opacity * style.fillOpacity).coerceIn(0f, 1f)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.FILL
                val shader = resolveShader(style.fill, gradients, shapeBounds)
                if (shader != null) {
                    this.shader = shader
                    this.alpha = (fillAlpha * 255f).toInt().coerceIn(0, 255)
                } else {
                    val c = parseColor(style.fill) ?: Color.BLACK
                    this.color = applyAlpha(c, fillAlpha)
                }
            }
            if (fillPaint.shader != null || Color.alpha(fillPaint.color) > 0) {
                canvas.drawPath(path, fillPaint)
            }
        }

        // Stroke pass
        if (!style.stroke.equals("none", ignoreCase = true) && style.strokeWidth > 0f) {
            val strokeAlpha = (style.opacity * style.strokeOpacity).coerceIn(0f, 1f)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                this.strokeWidth = style.strokeWidth
                this.strokeCap = when (style.strokeLineCap.lowercase(Locale.ROOT)) {
                    "round" -> Paint.Cap.ROUND
                    "square" -> Paint.Cap.SQUARE
                    else -> Paint.Cap.BUTT
                }
                this.strokeJoin = when (style.strokeLineJoin.lowercase(Locale.ROOT)) {
                    "round" -> Paint.Join.ROUND
                    "bevel" -> Paint.Join.BEVEL
                    else -> Paint.Join.MITER
                }
                val shader = resolveShader(style.stroke, gradients, shapeBounds)
                if (shader != null) {
                    this.shader = shader
                    this.alpha = (strokeAlpha * 255f).toInt().coerceIn(0, 255)
                } else {
                    val c = parseColor(style.stroke) ?: Color.TRANSPARENT
                    this.color = applyAlpha(c, strokeAlpha)
                }
            }
            if (strokePaint.shader != null || Color.alpha(strokePaint.color) > 0) {
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    private fun drawTextElement(
        text: String,
        attrs: Map<String, String>,
        style: StyleState,
        gradients: Map<String, GradientDef>,
        viewBox: RectF,
        canvas: Canvas
    ) {
        val x = parseLength(attrs["x"], viewBox.centerX())
        val y = parseLength(attrs["y"], viewBox.centerY())
        val fontSize = parseLength(attrs["font-size"] ?: style.fontSizeAttr, 48f).coerceIn(6f, 360f)
        val isBold = style.fontWeight.lowercase(Locale.ROOT).let {
            it == "bold" || (it.toIntOrNull() ?: 400) >= 600
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, if (isBold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = when (style.textAnchor.lowercase(Locale.ROOT)) {
                "middle" -> Paint.Align.CENTER
                "end" -> Paint.Align.RIGHT
                else -> Paint.Align.LEFT
            }
            style.letterSpacingAttr?.let { raw ->
                val ls = parseLength(raw, 0f)
                if (fontSize > 0f && ls != 0f) {
                    letterSpacing = (ls / fontSize).coerceIn(-0.2f, 0.8f)
                }
            }
        }

        val yDraw = when (attrs["dominant-baseline"]?.lowercase(Locale.ROOT)) {
            "middle", "central" -> {
                val fm = paint.fontMetrics
                y - (fm.ascent + fm.descent) / 2f
            }
            else -> y
        }

        if (!style.fill.equals("none", ignoreCase = true)) {
            val fillAlpha = (style.opacity * style.fillOpacity).coerceIn(0f, 1f)
            val shader = resolveShader(style.fill, gradients, viewBox)
            if (shader != null) {
                paint.shader = shader
                paint.alpha = (fillAlpha * 255f).toInt().coerceIn(0, 255)
            } else {
                paint.color = applyAlpha(parseColor(style.fill) ?: Color.WHITE, fillAlpha)
            }
            paint.style = Paint.Style.FILL
            canvas.drawText(text, x, yDraw, paint)
        }
    }

    private fun resolveShader(
        value: String,
        gradients: Map<String, GradientDef>,
        bounds: RectF
    ): Shader? {
        val id = URL_REF_REGEX.find(value)?.groupValues?.getOrNull(1) ?: return null
        val grad = gradients[id] ?: return null
        if (grad.stops.isEmpty()) return null
        val sortedStops = grad.stops.sortedBy { it.offset }
        val colors = if (sortedStops.size == 1) {
            intArrayOf(sortedStops[0].color, sortedStops[0].color)
        } else {
            sortedStops.map { it.color }.toIntArray()
        }
        val positions = if (sortedStops.size == 1) {
            floatArrayOf(0f, 1f)
        } else {
            sortedStops.map { it.offset.coerceIn(0f, 1f) }.toFloatArray()
        }

        return if (grad.isRadial) {
            val cx = if (grad.userSpace) grad.cx else bounds.left + bounds.width() * grad.cx
            val cy = if (grad.userSpace) grad.cy else bounds.top + bounds.height() * grad.cy
            val radius = (if (grad.userSpace) grad.r else maxOf(bounds.width(), bounds.height()) * grad.r)
                .coerceAtLeast(1f)
            RadialGradient(cx, cy, radius, colors, positions, Shader.TileMode.CLAMP)
        } else {
            val x1 = if (grad.userSpace) grad.x1 else bounds.left + bounds.width() * grad.x1
            val y1 = if (grad.userSpace) grad.y1 else bounds.top + bounds.height() * grad.y1
            val x2 = if (grad.userSpace) grad.x2 else bounds.left + bounds.width() * grad.x2
            val y2 = if (grad.userSpace) grad.y2 else bounds.top + bounds.height() * grad.y2
            val finalX2 = if (x1 == x2 && y1 == y2) x1 + 1f else x2
            LinearGradient(x1, y1, finalX2, y2, colors, positions, Shader.TileMode.CLAMP)
        }
    }

    private fun applyTransform(canvas: Canvas, transform: String?) {
        if (transform.isNullOrBlank()) return
        TRANSFORM_OP_REGEX.findAll(transform).forEach { match ->
            val op = match.groupValues[1].lowercase(Locale.ROOT)
            val nums = parseNumberList(match.groupValues[2])
            when (op) {
                "translate" -> {
                    val tx = nums.getOrElse(0) { 0f }
                    val ty = nums.getOrElse(1) { 0f }
                    canvas.translate(tx, ty)
                }
                "scale" -> {
                    val sx = nums.getOrElse(0) { 1f }
                    val sy = nums.getOrElse(1) { sx }
                    canvas.scale(sx, sy)
                }
                "rotate" -> {
                    val deg = nums.getOrElse(0) { 0f }
                    if (nums.size >= 3) {
                        canvas.rotate(deg, nums[1], nums[2])
                    } else {
                        canvas.rotate(deg)
                    }
                }
                "matrix" -> {
                    if (nums.size >= 6) {
                        val m = Matrix()
                        m.setValues(
                            floatArrayOf(
                                nums[0], nums[2], nums[4],
                                nums[1], nums[3], nums[5],
                                0f, 0f, 1f
                            )
                        )
                        canvas.concat(m)
                    }
                }
            }
        }
    }

    private fun parseInlineStyle(style: String?): Map<String, String> {
        if (style.isNullOrBlank()) return emptyMap()
        val out = mutableMapOf<String, String>()
        style.split(';').forEach { pair ->
            val idx = pair.indexOf(':')
            if (idx > 0) {
                val k = pair.substring(0, idx).trim().lowercase(Locale.ROOT)
                val v = pair.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) out[k] = v
            }
        }
        return out
    }

    private fun parseLength(raw: String?, default: Float = 0f): Float {
        if (raw.isNullOrBlank()) return default
        val cleaned = raw.trim().lowercase(Locale.ROOT)
            .removeSuffix("px")
            .removeSuffix("pt")
            .removeSuffix("dp")
            .removeSuffix("em")
            .trim()
        if (cleaned.endsWith("%")) {
            val pct = cleaned.removeSuffix("%").toFloatOrNull() ?: return default
            return (pct / 100f) * 512f
        }
        return cleaned.toFloatOrNull() ?: default
    }

    private fun parseCoord(raw: String?, default: Float, isRatio: Boolean): Float {
        if (raw.isNullOrBlank()) return default
        val cleaned = raw.trim()
        return if (cleaned.endsWith("%")) {
            (cleaned.removeSuffix("%").toFloatOrNull() ?: (default * 100f)) / 100f
        } else {
            val v = cleaned.removeSuffix("px").toFloatOrNull() ?: default
            if (isRatio && v > 1.5f) (v / 512f) else v
        }
    }

    private fun parseOffset(raw: String): Float {
        val cleaned = raw.trim()
        return if (cleaned.endsWith("%")) {
            ((cleaned.removeSuffix("%").toFloatOrNull() ?: 0f) / 100f).coerceIn(0f, 1f)
        } else {
            (cleaned.toFloatOrNull() ?: 0f).coerceIn(0f, 1f)
        }
    }

    private fun parseNumberList(raw: String): List<Float> =
        NUMBER_REGEX.findAll(raw).mapNotNull { it.value.toFloatOrNull() }.toList()

    private fun parseColor(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().lowercase(Locale.ROOT)
        if (cleaned == "none") return Color.TRANSPARENT
        NAMED_COLORS[cleaned]?.let { return it }
        if (cleaned.startsWith("#")) {
            val hex = cleaned.removePrefix("#")
            val expanded = when (hex.length) {
                3 -> "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
                4 -> "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}${hex[3]}${hex[3]}"
                else -> cleaned
            }
            return runCatching { Color.parseColor(expanded) }.getOrNull()
        }
        val rgbMatch = RGB_REGEX.find(cleaned)
        if (rgbMatch != null) {
            val parts = rgbMatch.groupValues[1].split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 3) {
                val r = parts[0].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: 0
                val g = parts[1].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: 0
                val b = parts[2].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: 0
                val a = parts.getOrNull(3)?.toFloatOrNull()?.let { (it * 255f).toInt().coerceIn(0, 255) } ?: 255
                return Color.argb(a, r, g, b)
            }
        }
        return runCatching { Color.parseColor(cleaned) }.getOrNull()
    }

    private fun applyAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    // Utility retained for future polar geometry callers
    @Suppress("unused")
    private fun polarPoint(cx: Float, cy: Float, radius: Float, deg: Double): Pair<Float, Float> {
        val rad = deg * PI / 180.0
        return (cx + radius * cos(rad)).toFloat() to (cy + radius * sin(rad)).toFloat()
    }

    private data class GradientStop(val offset: Float, val color: Int)

    private data class GradientDef(
        val id: String,
        val isRadial: Boolean,
        val x1: Float = 0f,
        val y1: Float = 0f,
        val x2: Float = 1f,
        val y2: Float = 0f,
        val cx: Float = 0.5f,
        val cy: Float = 0.5f,
        val r: Float = 0.5f,
        val userSpace: Boolean = false,
        val hrefId: String? = null,
        val stops: MutableList<GradientStop> = mutableListOf()
    )

    private data class StyleState(
        val fill: String = "#FFFFFF",
        val stroke: String = "none",
        val strokeWidth: Float = 1f,
        val strokeLineCap: String = "butt",
        val strokeLineJoin: String = "miter",
        val fillRule: String = "nonzero",
        val opacity: Float = 1f,
        val fillOpacity: Float = 1f,
        val strokeOpacity: Float = 1f,
        val fontSizeAttr: String? = null,
        val fontWeight: String = "normal",
        val textAnchor: String = "start",
        val letterSpacingAttr: String? = null
    ) {
        fun derive(attrs: Map<String, String>): StyleState {
            val inline = parseInlineStyle(attrs["style"])
            fun get(key: String): String? = inline[key] ?: attrs[key]
            return copy(
                fill = get("fill") ?: fill,
                stroke = get("stroke") ?: stroke,
                strokeWidth = get("stroke-width")?.let { parseLength(it, strokeWidth) } ?: strokeWidth,
                strokeLineCap = get("stroke-linecap") ?: strokeLineCap,
                strokeLineJoin = get("stroke-linejoin") ?: strokeLineJoin,
                fillRule = get("fill-rule") ?: fillRule,
                opacity = get("opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: opacity,
                fillOpacity = get("fill-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: fillOpacity,
                strokeOpacity = get("stroke-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: strokeOpacity,
                fontSizeAttr = get("font-size") ?: fontSizeAttr,
                fontWeight = get("font-weight") ?: fontWeight,
                textAnchor = get("text-anchor") ?: textAnchor,
                letterSpacingAttr = get("letter-spacing") ?: letterSpacingAttr
            )
        }
    }
}
