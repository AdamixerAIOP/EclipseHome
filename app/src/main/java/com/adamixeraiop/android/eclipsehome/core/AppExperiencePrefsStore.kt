package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class ChatNotebook(
    val id: String,
    val name: String,
    val threadIds: List<String> = emptyList(),
    val createdAtMs: Long = 0L
)

/**
 * Lightweight local persistence for What's New per-version tracking,
 * Full App Tutorial completion, pinned AI conversations, and user Notebooks.
 * Kept outside Room so existing cached devices, routines, and chats are never wiped.
 */
class AppExperiencePrefsStore(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private var activeUserId: String = DEFAULT_USER_ID

    private val _pinnedThreadIds = MutableStateFlow<Set<String>>(emptySet())
    val pinnedThreadIds: StateFlow<Set<String>> = _pinnedThreadIds.asStateFlow()

    private val _notebooks = MutableStateFlow<List<ChatNotebook>>(emptyList())
    val notebooks: StateFlow<List<ChatNotebook>> = _notebooks.asStateFlow()

    init {
        loadForUser(DEFAULT_USER_ID)
    }

    fun loadForUser(userId: String) {
        activeUserId = userId.ifBlank { DEFAULT_USER_ID }
        _pinnedThreadIds.value = readPinnedThreads(activeUserId)
        _notebooks.value = readNotebooks(activeUserId)
    }

    fun lastSeenWhatsNewVersionCode(): Int =
        prefs.getInt(KEY_WHATS_NEW_VERSION_CODE, 0)

    fun shouldShowWhatsNew(currentVersionCode: Int): Boolean =
        currentVersionCode > 0 && lastSeenWhatsNewVersionCode() < currentVersionCode

    fun markWhatsNewSeen(versionCode: Int) {
        prefs.edit().putInt(KEY_WHATS_NEW_VERSION_CODE, versionCode).apply()
    }

    fun hasCompletedTutorial(): Boolean =
        prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)

    fun shouldShowTutorialOnFirstLaunch(): Boolean =
        !hasCompletedTutorial()

    fun markTutorialCompleted() {
        prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, true).apply()
    }

    fun resetTutorialForTesting() {
        prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, false).apply()
    }

    fun seenAnnouncedModelIds(): Set<String> {
        if (!prefs.contains(KEY_ANNOUNCED_MODEL_IDS)) {
            prefs.edit().putStringSet(KEY_ANNOUNCED_MODEL_IDS, LEGACY_BASELINE_MODEL_IDS).apply()
            return LEGACY_BASELINE_MODEL_IDS
        }
        return (prefs.getStringSet(KEY_ANNOUNCED_MODEL_IDS, emptySet()) ?: emptySet()).toSet()
    }

    fun nextUnannouncedModelId(catalogIds: List<String>): String? {
        val seen = seenAnnouncedModelIds()
        // Prefer the newest added model (last in catalog order) first.
        return catalogIds.asReversed().firstOrNull { id -> id.isNotBlank() && id !in seen }
    }

    fun markModelAnnounced(modelId: String) {
        val clean = modelId.trim()
        if (clean.isEmpty()) return
        val updated = seenAnnouncedModelIds().toMutableSet()
        updated.add(clean)
        prefs.edit().putStringSet(KEY_ANNOUNCED_MODEL_IDS, updated).apply()
    }

    fun isThinkingWarningDismissed(level: com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel): Boolean {
        val key = thinkingWarningKey(level) ?: return true
        return prefs.getBoolean(key, false)
    }

    fun setThinkingWarningDismissed(
        level: com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel,
        dismissed: Boolean
    ) {
        val key = thinkingWarningKey(level) ?: return
        prefs.edit().putBoolean(key, dismissed).apply()
    }

    private fun thinkingWarningKey(level: com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel): String? = when (level) {
        com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel.MAX -> KEY_HIDE_MAX_THINKING_WARNING
        com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel.ULTRA -> KEY_HIDE_ULTRA_THINKING_WARNING
        else -> null
    }

    fun togglePinThread(threadId: String): Boolean {
        val cleanId = threadId.trim()
        if (cleanId.isEmpty()) return false
        val updated = _pinnedThreadIds.value.toMutableSet()
        val pinnedNow = if (updated.contains(cleanId)) {
            updated.remove(cleanId)
            false
        } else {
            updated.add(cleanId)
            true
        }
        _pinnedThreadIds.value = updated.toSet()
        writePinnedThreads(activeUserId, updated)
        return pinnedNow
    }

    fun isThreadPinned(threadId: String): Boolean =
        _pinnedThreadIds.value.contains(threadId)

    fun createNotebook(name: String): ChatNotebook? {
        val cleanName = name.trim().take(48)
        if (cleanName.isBlank()) return null
        val created = ChatNotebook(
            id = "nb_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = cleanName,
            threadIds = emptyList(),
            createdAtMs = System.currentTimeMillis()
        )
        val updated = listOf(created) + _notebooks.value
        _notebooks.value = updated
        writeNotebooks(activeUserId, updated)
        return created
    }

    fun deleteNotebook(notebookId: String) {
        val updated = _notebooks.value.filterNot { it.id == notebookId }
        _notebooks.value = updated
        writeNotebooks(activeUserId, updated)
    }

    fun toggleThreadInNotebook(notebookId: String, threadId: String) {
        val cleanThreadId = threadId.trim()
        if (cleanThreadId.isEmpty()) return
        val updated = _notebooks.value.map { nb ->
            if (nb.id != notebookId) {
                nb
            } else {
                val ids = nb.threadIds.toMutableList()
                if (ids.contains(cleanThreadId)) ids.remove(cleanThreadId) else ids.add(0, cleanThreadId)
                nb.copy(threadIds = ids)
            }
        }
        _notebooks.value = updated
        writeNotebooks(activeUserId, updated)
    }

    fun removeThreadMetadata(threadId: String) {
        val cleanId = threadId.trim()
        if (cleanId.isEmpty()) return
        if (_pinnedThreadIds.value.contains(cleanId)) {
            val nextPins = _pinnedThreadIds.value - cleanId
            _pinnedThreadIds.value = nextPins
            writePinnedThreads(activeUserId, nextPins)
        }
        val nextNotebooks = _notebooks.value.map { nb ->
            if (cleanId in nb.threadIds) nb.copy(threadIds = nb.threadIds.filterNot { it == cleanId }) else nb
        }
        if (nextNotebooks != _notebooks.value) {
            _notebooks.value = nextNotebooks
            writeNotebooks(activeUserId, nextNotebooks)
        }
    }

    private fun readPinnedThreads(userId: String): Set<String> {
        val raw = prefs.getStringSet(pinnedKey(userId), emptySet()) ?: emptySet()
        return raw.toSet()
    }

    private fun writePinnedThreads(userId: String, ids: Set<String>) {
        prefs.edit().putStringSet(pinnedKey(userId), ids.toSet()).apply()
    }

    private fun readNotebooks(userId: String): List<ChatNotebook> {
        val raw = prefs.getString(notebooksKey(userId), null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ChatNotebook>>(raw) }.getOrDefault(emptyList())
    }

    private fun writeNotebooks(userId: String, list: List<ChatNotebook>) {
        prefs.edit().putString(notebooksKey(userId), json.encodeToString(list)).apply()
    }

    private fun pinnedKey(userId: String) = "pinned_threads_$userId"
    private fun notebooksKey(userId: String) = "notebooks_$userId"

    companion object {
        const val PREFS_NAME = "eclipse_experience_prefs_v1"
        private const val DEFAULT_USER_ID = "guest"
        private const val KEY_WHATS_NEW_VERSION_CODE = "whats_new_last_seen_version_code"
        private const val KEY_TUTORIAL_COMPLETED = "app_tutorial_completed_v1"
        private const val KEY_ANNOUNCED_MODEL_IDS = "announced_ai_model_ids_v1"
        private const val KEY_HIDE_MAX_THINKING_WARNING = "hide_max_thinking_warning_v1"
        private const val KEY_HIDE_ULTRA_THINKING_WARNING = "hide_ultra_thinking_warning_v1"
        // Legacy baseline so existing users are immediately introduced to the latest added model (H.P.S 4.5)
        // and any future model added to EclipseAiModel triggers a one-time announcement automatically.
        val LEGACY_BASELINE_MODEL_IDS = setOf(
            "carbon", "helium", "hydrogen", "light_3_5", "wave_3_7", "portal_3_9", "radium", "uranium"
        )
    }
}
