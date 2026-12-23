package com.adamixeraiop.android.eclipsehome.core

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

data class IndexedUiNode(
    val index: Int,
    val label: String,
    val bounds: Rect,
    val isClickable: Boolean,
    val isEditable: Boolean
)

/**
 * Accessibility service powering Eclipse AI 4 Radium & Eclipse AI 5 Uranium Voice Access,
 * numbered UI badges overlay, screen reading, text entry, and app launching.
 */
class EclipseAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var overlayContainer: FrameLayout? = null
    private var lastIndexedNodes: List<IndexedUiNode> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        _isConnected.value = true
        if (_overlayEnabled.value) {
            showVoiceAccessOverlayInternal()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _activePackageName.value = pkg
        }
        if (_overlayEnabled.value) {
            refreshOverlayNumbers()
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        removeVoiceAccessOverlayInternal()
        _overlayEnabled.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeVoiceAccessOverlayInternal()
        _overlayEnabled.value = false
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun inspectVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active window visible."
        val indexed = buildIndexedNodes(root)
        lastIndexedNodes = indexed
        val labels = LinkedHashSet<String>()
        collectReadableLabels(root, labels, depth = 0)
        val pkg = root.packageName?.toString().orEmpty()
        return buildString {
            appendLine("Active app: ${pkg.ifBlank { "unknown" }}")
            if (indexed.isNotEmpty()) {
                appendLine(
                    "Numbered Interactive Nodes (${indexed.size}): " +
                        indexed.take(24).joinToString(" | ") { node ->
                            val tag = if (node.isEditable) "input" else "tap"
                            "[${node.index}] ${node.label} ($tag)"
                        }
                )
            }
            appendLine("Visible UI text (${labels.size}): ${labels.take(24).joinToString(" | ")}")
        }
    }

    fun startVoiceAccessOverlay(): Boolean {
        _overlayEnabled.value = true
        return showVoiceAccessOverlayInternal()
    }

    fun stopVoiceAccessOverlay() {
        _overlayEnabled.value = false
        removeVoiceAccessOverlayInternal()
    }

    fun executeDeviceAction(
        action: String,
        targetLabel: String = "",
        extraText: String = ""
    ): Pair<Boolean, String> {
        val normalized = action.trim().uppercase()
        return when (normalized) {
            "HOME" -> performGlobalAction(GLOBAL_ACTION_HOME) to "Pressed Home button"
            "BACK" -> performGlobalAction(GLOBAL_ACTION_BACK) to "Pressed Back button"
            "RECENTS" -> performGlobalAction(GLOBAL_ACTION_RECENTS) to "Opened Recent Apps"
            "NOTIFICATIONS" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) to "Opened Notifications shade"
            "QUICK_SETTINGS" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) to "Opened Quick Settings"
            "SCROLL_DOWN" -> {
                val root = rootInActiveWindow
                val scrolled = root?.let { performScrollAction(it, forward = true) } ?: false
                scrolled to if (scrolled) "Scrolled down" else "Could not find scrollable list"
            }
            "SCROLL_UP" -> {
                val root = rootInActiveWindow
                val scrolled = root?.let { performScrollAction(it, forward = false) } ?: false
                scrolled to if (scrolled) "Scrolled up" else "Could not find scrollable list"
            }
            "CLICK_LABEL" -> {
                val cleanTarget = targetLabel.trim()
                if (cleanTarget.isBlank()) {
                    false to "No target label specified"
                } else {
                    val root = rootInActiveWindow
                    val clicked = root?.let { clickMatchingNode(it, cleanTarget) } ?: false
                    clicked to if (clicked) "Tapped '$cleanTarget'" else "Could not find '$cleanTarget' on screen"
                }
            }
            "CLICK_NUMBER" -> {
                val idx = targetLabel.trim().toIntOrNull()
                if (idx == null || idx <= 0) {
                    false to "Provide a valid node number (e.g. 1, 2, 3)"
                } else {
                    val root = rootInActiveWindow
                    if (root == null) {
                        false to "No active window visible"
                    } else {
                        val nodes = buildIndexedNodes(root)
                        lastIndexedNodes = nodes
                        val target = nodes.firstOrNull { it.index == idx }
                        if (target == null) {
                            false to "Node [$idx] not found on screen"
                        } else {
                            val ok = clickNodeAtBounds(root, target.bounds)
                            ok to if (ok) "Tapped [$idx] ${target.label}" else "Could not tap [$idx] ${target.label}"
                        }
                    }
                }
            }
            "TYPE_TEXT" -> {
                val textToType = extraText.ifBlank { targetLabel }.trim()
                if (textToType.isEmpty()) {
                    false to "No text provided to type"
                } else {
                    val root = rootInActiveWindow
                    val ok = root?.let {
                        typeIntoEditableNode(
                            root = it,
                            targetQuery = if (extraText.isNotBlank()) targetLabel.trim() else "",
                            text = textToType
                        )
                    } ?: false
                    ok to if (ok) "Typed '$textToType'" else "No editable field found on screen"
                }
            }
            "OPEN_APP" -> {
                val query = targetLabel.trim()
                if (query.isBlank()) {
                    false to "No app name specified"
                } else {
                    launchInstalledApp(query)
                }
            }
            "SHOW_VOICE_ACCESS_OVERLAY" -> {
                val ok = startVoiceAccessOverlay()
                ok to if (ok) "Voice Access number overlay enabled" else "Could not start Voice Access overlay"
            }
            "HIDE_VOICE_ACCESS_OVERLAY" -> {
                stopVoiceAccessOverlay()
                true to "Voice Access number overlay hidden"
            }
            else -> false to "Unsupported phone action '$action'"
        }
    }

    private fun launchInstalledApp(query: String): Pair<Boolean, String> {
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrDefault(emptyList())
        val matched = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString()
            label.equals(query, ignoreCase = true)
        } ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString()
            label.contains(query, ignoreCase = true) || info.activityInfo.packageName.contains(query, ignoreCase = true)
        } ?: return false to "App '$query' is not installed"

        val pkg = matched.activityInfo.packageName
        val appLabel = matched.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false to "Could not launch $appLabel"

        return runCatching {
            startActivity(launchIntent)
            true to "Opened $appLabel"
        }.getOrElse { err ->
            false to (err.localizedMessage ?: "Failed to open $appLabel")
        }
    }

    private fun buildIndexedNodes(root: AccessibilityNodeInfo): List<IndexedUiNode> {
        val out = mutableListOf<IndexedUiNode>()
        var nextIndex = 1
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 10 || out.size >= 28) return
            if (node.isVisibleToUser && (node.isClickable || node.isEditable)) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 8 && rect.height() > 8) {
                    val rawLabel = node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: firstChildText(node)
                        ?: if (node.isEditable) "Input Field" else "Button"
                    out += IndexedUiNode(
                        index = nextIndex++,
                        label = rawLabel.take(36),
                        bounds = rect,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable
                    )
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                visit(child, depth + 1)
            }
        }
        visit(root, 0)
        return out
    }

    private fun firstChildText(node: AccessibilityNodeInfo): String? {
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val t = child.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: child.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }
            if (t != null) return t
        }
        return null
    }

    private fun clickNodeAtBounds(node: AccessibilityNodeInfo, targetBounds: Rect): Boolean {
        val r = Rect()
        node.getBoundsInScreen(r)
        if (r == targetBounds && node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (clickNodeAtBounds(child, targetBounds)) return true
        }
        return false
    }

    private fun typeIntoEditableNode(
        root: AccessibilityNodeInfo,
        targetQuery: String,
        text: String
    ): Boolean {
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isEditable && targetQuery.isBlank()) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
        fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (node.isEditable && node.isVisibleToUser) {
                if (targetQuery.isBlank()) return node
                val hint = node.hintText?.toString().orEmpty()
                val desc = node.contentDescription?.toString().orEmpty()
                val existing = node.text?.toString().orEmpty()
                if (hint.contains(targetQuery, ignoreCase = true) ||
                    desc.contains(targetQuery, ignoreCase = true) ||
                    existing.contains(targetQuery, ignoreCase = true)
                ) {
                    return node
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = findEditable(child)
                if (found != null) return found
            }
            return null
        }
        val editable = findEditable(root) ?: focused?.takeIf { it.isEditable } ?: return false
        editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    @SuppressLint("SetTextI18n")
    private fun showVoiceAccessOverlayInternal(): Boolean {
        val wm = windowManager ?: return false
        if (overlayContainer == null) {
            val container = FrameLayout(this)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            val added = runCatching {
                wm.addView(container, params)
                true
            }.getOrDefault(false)
            if (!added) return false
            overlayContainer = container
        }
        refreshOverlayNumbers()
        return true
    }

    @SuppressLint("SetTextI18n")
    private fun refreshOverlayNumbers() {
        val container = overlayContainer ?: return
        container.post {
            container.removeAllViews()
            val root = rootInActiveWindow
            val nodes = if (root != null) buildIndexedNodes(root) else emptyList()
            lastIndexedNodes = nodes

            val density = resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            // Floating Voice Access status pill
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    setColor(Color.argb(225, 16, 24, 48))
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.argb(180, 92, 138, 255))
                }
            }
            val pillText = TextView(this).apply {
                text = "Eclipse Voice Access (${nodes.size} nodes) • Tap to hide"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            pill.addView(pillText)
            pill.setOnClickListener { stopVoiceAccessOverlay() }
            val pillParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = dp(42)
            }
            container.addView(pill, pillParams)

            // Numbered node badges
            nodes.take(24).forEach { node ->
                val badge = TextView(this).apply {
                    text = node.index.toString()
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    background = GradientDrawable().apply {
                        setColor(if (node.isEditable) Color.argb(230, 5, 150, 105) else Color.argb(230, 41, 98, 255))
                        cornerRadius = dp(10).toFloat()
                        setStroke(dp(1), Color.WHITE)
                    }
                    setOnClickListener {
                        executeDeviceAction("CLICK_NUMBER", node.index.toString())
                    }
                }
                val lp = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    leftMargin = node.bounds.left.coerceAtLeast(dp(4))
                    topMargin = node.bounds.top.coerceAtLeast(dp(4))
                }
                container.addView(badge, lp)
            }
        }
    }

    private fun removeVoiceAccessOverlayInternal() {
        val wm = windowManager
        val container = overlayContainer
        overlayContainer = null
        if (wm != null && container != null) {
            runCatching { wm.removeViewImmediate(container) }
        }
    }

    private fun collectReadableLabels(
        node: AccessibilityNodeInfo,
        out: MutableSet<String>,
        depth: Int
    ) {
        if (depth > 8 || out.size >= 36) return
        val txt = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        val chosen = txt?.takeIf { it.isNotBlank() } ?: desc?.takeIf { it.isNotBlank() }
        if (!chosen.isNullOrBlank()) {
            out += chosen.take(48)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectReadableLabels(child, out, depth + 1)
        }
    }

    private fun performScrollAction(node: AccessibilityNodeInfo, forward: Boolean): Boolean {
        if (node.isScrollable) {
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (node.performAction(action)) return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (performScrollAction(child, forward)) return true
        }
        return false
    }

    private fun clickMatchingNode(node: AccessibilityNodeInfo, query: String): Boolean {
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        val matches = text.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)
        if (matches) {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                current = current.parent
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (clickMatchingNode(child, query)) return true
        }
        return false
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<EclipseAccessibilityService>? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activePackageName = MutableStateFlow("")
        val activePackageName: StateFlow<String> = _activePackageName.asStateFlow()

        private val _overlayEnabled = MutableStateFlow(false)
        val overlayEnabled: StateFlow<Boolean> = _overlayEnabled.asStateFlow()

        fun currentInstance(): EclipseAccessibilityService? = instanceRef?.get()

        fun toggleVoiceAccessOverlay(enabled: Boolean): Boolean {
            val svc = currentInstance()
            if (svc == null) {
                _overlayEnabled.value = false
                return false
            }
            return if (enabled) {
                svc.startVoiceAccessOverlay()
            } else {
                svc.stopVoiceAccessOverlay()
                true
            }
        }

        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            if (_isConnected.value && currentInstance() != null) return true
            val expectedComponent = ComponentName(context, EclipseAccessibilityService::class.java)
            val enabledSetting = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledSetting)
            while (splitter.hasNext()) {
                val componentNameString = splitter.next()
                val enabledComponent = ComponentName.unflattenFromString(componentNameString)
                if (enabledComponent == expectedComponent) return true
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
