package com.example.core

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Accessibility service supporting Eclipse AI 4 Radium device assistance.
 * Only executes explicit user-requested actions when Accessibility is granted in Android Settings.
 */
class EclipseAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _activePackageName.value = pkg
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun inspectVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active window visible."
        val labels = LinkedHashSet<String>()
        collectReadableLabels(root, labels, depth = 0)
        val pkg = root.packageName?.toString().orEmpty()
        return buildString {
            appendLine("Active app: ${pkg.ifBlank { "unknown" }}")
            appendLine("Visible UI elements (${labels.size}): ${labels.take(28).joinToString(" | ")}")
        }
    }

    fun executeDeviceAction(action: String, targetLabel: String = ""): Pair<Boolean, String> {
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
            else -> false to "Unsupported phone action '$action'"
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

        fun currentInstance(): EclipseAccessibilityService? = instanceRef?.get()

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
