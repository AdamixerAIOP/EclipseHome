package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

enum class TranslationPhase {
    IDLE,
    TRANSLATING_SCREEN,
    TRANSLATING_BACKGROUND
}

data class AppLanguageUiState(
    val language: SupportedLanguage = GoogleTranslateLanguages.ALL.first(),
    val translations: Map<String, String> = emptyMap(),
    val phase: TranslationPhase = TranslationPhase.IDLE,
    val pendingCount: Int = 0,
    val isTranslating: Boolean = false,
    val errorMessage: String? = null,
    val cachedLanguageCodes: Set<String> = emptySet(),
    val revision: Int = 0
) {
    val isRtl: Boolean get() = language.isRtl

    val cachedPhraseCount: Int get() = translations.size

    fun tr(english: String): String {
        if (language.code == GoogleTranslateLanguages.ENGLISH_CODE) return english
        if (english.isEmpty()) return english
        return translations[english]?.takeIf { it.isNotBlank() } ?: english
    }
}

val LocalAppLanguageState = compositionLocalOf { AppLanguageUiState() }
val LocalAppLanguageManager = compositionLocalOf<AppLanguageManager?> { null }

/**
 * Convenience composable string resolver backed by [AppLanguageManager].
 * Automatically enqueues unseen UI phrases for screen-first batched translation.
 */
@Composable
fun tr(english: String): String {
    val state = LocalAppLanguageState.current
    if (state.language.code == GoogleTranslateLanguages.ENGLISH_CODE || english.isBlank()) {
        return english
    }
    val cached = state.translations[english]
    if (!cached.isNullOrBlank()) return cached
    LocalAppLanguageManager.current?.requestTranslation(english)
    return english
}

/**
 * Returns false for strings that should never be sent to the translator
 * (blank text, pure numbers/metrics, versions, timestamps, URLs, emails, paths, acronyms).
 */
internal fun shouldTranslateUiString(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.length < 2 || trimmed.length > 360) return false
    if (trimmed.none { it.isLetter() }) return false
    if (trimmed in NON_TRANSLATABLE_TOKENS) return false
    if (EMAIL_REGEX.matches(trimmed)) return false
    if (URL_SCHEME_REGEX.containsMatchIn(trimmed)) return false
    if (IPV4_REGEX.matches(trimmed)) return false
    if (VERSION_REGEX.matches(trimmed)) return false
    if (METRIC_REGEX.matches(trimmed)) return false
    if (TIME_REGEX.matches(trimmed)) return false
    if (FILE_PATH_REGEX.matches(trimmed) && ' ' !in trimmed) return false
    return true
}

private val NON_TRANSLATABLE_TOKENS = setOf(
    "RTL", "LTR", "APK", "PDF", "ZIP", "RAR", "GZ", "TGZ", "SVG", "PNG", "JPG", "JPEG",
    "WEBP", "MP3", "MP4", "WAV", "AAC", "M4A", "JSON", "CSV", "XML", "HTML", "CSS",
    "SQL", "YAML", "YML", "TXT", "URL", "URI", "ID", "IP", "MAC", "DNS", "LAN", "WAN",
    "API", "AI", "HD", "FHD", "UHD", "4K", "2K", "1K", "UI", "UX", "OK", "H.P.S", "SOS",
    "TV", "KB", "MB", "GB", "MS", "HZ", "RPM", "FPS", "UTF-8"
)
private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val URL_SCHEME_REGEX = Regex("^(?:https?://|www\\.|content://|file://)", RegexOption.IGNORE_CASE)
private val IPV4_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d+)?$")
private val VERSION_REGEX = Regex("^v?\\d+(?:\\.\\d+)+(?:[-+][\\w.]+)?$", RegexOption.IGNORE_CASE)
private val METRIC_REGEX = Regex("^[×x+-]?\\d+(?:[.,]\\d+)*\\s*(?:%|°[CF]?|ms|s|m|h|d|KB|MB|GB|TB|kW|W|V|A|Hz|kHz|dB|x|×|pts|px|dp|sp)?$", RegexOption.IGNORE_CASE)
private val TIME_REGEX = Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?\\s*(?:AM|PM)?$", RegexOption.IGNORE_CASE)
private val FILE_PATH_REGEX = Regex("^(?:/\\S+|sdcard/\\S+|storage/\\S+|[\\w.-]+\\.(?:apk|pdf|zip|rar|json|csv|xml|html|png|jpg|jpeg|mp3|mp4|wav|svg|txt|kt|java|py|js|ts|bin|exe))$", RegexOption.IGNORE_CASE)

/**
 * Manages the active app language (all 240+ Google Translate locales), RTL layout flag,
 * persistent per-language translation cache, and a two-tier live batch translation queue:
 *   1. Priority queue — currently visible screen labels (debounced ~140ms, translated first)
 *   2. Background queue — core UI labels, What's New, and all 7 tutorial steps
 */
class AppLanguageManager private constructor(
    private val context: Context? = null,
    private val prefs: SharedPreferences? = null,
    private val autoPumpEnabled: Boolean = true
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueLock = Any()
    private val priorityQueue = LinkedHashSet<String>()
    private val backgroundQueue = LinkedHashSet<String>()
    private val inFlightStrings = HashSet<String>()
    private val failedCooldown = ConcurrentHashMap<String, Long>()
    private var extraSeedStrings: List<String> = emptyList()
    private var pumpJob: Job? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppLanguageUiState> = _state.asStateFlow()

    private val translationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "items" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.integer(description = "Original numeric index of the phrase"),
                            "text" to Schema.string(description = "Translated phrase preserving punctuation, emoji, and placeholders")
                        )
                    )
                )
            )
        )
    }

    private val fastTranslatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fallbackTranslatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private fun loadInitialState(): AppLanguageUiState {
        val code = prefs?.getString(KEY_SELECTED_LANG_CODE, GoogleTranslateLanguages.ENGLISH_CODE)
            ?: GoogleTranslateLanguages.ENGLISH_CODE
        val lang = GoogleTranslateLanguages.findByCode(code)
        val cachedCodes = readCachedCodes()
        val cachedMap = if (lang.code == GoogleTranslateLanguages.ENGLISH_CODE) {
            emptyMap()
        } else {
            readCachedMap(lang.code)
        }
        return AppLanguageUiState(
            language = lang,
            translations = cachedMap,
            cachedLanguageCodes = cachedCodes
        )
    }

    fun selectLanguage(code: String) {
        val target = GoogleTranslateLanguages.findByCode(code)
        prefs?.edit()?.putString(KEY_SELECTED_LANG_CODE, target.code)?.apply()
        failedCooldown.clear()

        synchronized(queueLock) {
            pumpJob?.cancel()
            pumpJob = null
            priorityQueue.clear()
            backgroundQueue.clear()
            inFlightStrings.clear()
        }

        if (target.code == GoogleTranslateLanguages.ENGLISH_CODE) {
            _state.value = _state.value.copy(
                language = target,
                translations = emptyMap(),
                phase = TranslationPhase.IDLE,
                pendingCount = 0,
                isTranslating = false,
                errorMessage = null,
                revision = _state.value.revision + 1
            )
            return
        }

        val cached = readCachedMap(target.code)
        val seeds = buildSeedCatalog()
        val missingBackground = seeds.filter { it !in cached && shouldTranslateUiString(it) }
        synchronized(queueLock) {
            backgroundQueue.addAll(missingBackground)
        }

        _state.value = _state.value.copy(
            language = target,
            translations = cached,
            phase = if (missingBackground.isNotEmpty()) TranslationPhase.TRANSLATING_BACKGROUND else TranslationPhase.IDLE,
            pendingCount = missingBackground.size,
            isTranslating = missingBackground.isNotEmpty(),
            errorMessage = null,
            revision = _state.value.revision + 1
        )

        if (missingBackground.isNotEmpty() && autoPumpEnabled) {
            scheduleQueuePump(debounceMs = INITIAL_SEED_DEBOUNCE_MS)
        }
    }

    /**
     * Registers extra static phrases (such as What's New highlights and all 7 tutorial steps)
     * so they translate proactively in the background queue after visible screen labels finish.
     */
    fun seedBackgroundStrings(strings: Collection<String>) {
        val cleaned = strings.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) return
        extraSeedStrings = (extraSeedStrings + cleaned).distinct()

        val current = _state.value
        if (current.language.code == GoogleTranslateLanguages.ENGLISH_CODE) return
        val cached = current.translations
        var added = 0
        synchronized(queueLock) {
            cleaned.forEach { text ->
                if (text !in cached &&
                    text !in priorityQueue &&
                    text !in backgroundQueue &&
                    text !in inFlightStrings &&
                    shouldTranslateUiString(text) &&
                    !isUnderCooldown(text)
                ) {
                    backgroundQueue.add(text)
                    added++
                }
            }
        }
        if (added > 0 && autoPumpEnabled) {
            scheduleQueuePump(debounceMs = SCREEN_DEBOUNCE_MS)
        }
    }

    /**
     * Enqueues a currently visible UI phrase into the high-priority screen queue so it
     * translates ahead of background catalog chunks.
     */
    fun requestTranslation(english: String) {
        val current = _state.value
        if (current.language.code == GoogleTranslateLanguages.ENGLISH_CODE) return
        if (english in current.translations) return
        if (english in current.translations.values) return
        if (!shouldTranslateUiString(english)) return
        if (isUnderCooldown(english)) return

        var enqueued = false
        val totalPending: Int
        synchronized(queueLock) {
            if (english in inFlightStrings || english in priorityQueue) return
            backgroundQueue.remove(english)
            priorityQueue.add(english)
            enqueued = true
            totalPending = priorityQueue.size + backgroundQueue.size
        }

        if (enqueued) {
            if (current.phase == TranslationPhase.IDLE) {
                _state.value = current.copy(
                    phase = TranslationPhase.TRANSLATING_SCREEN,
                    pendingCount = totalPending,
                    isTranslating = true
                )
            }
            if (autoPumpEnabled) {
                scheduleQueuePump(debounceMs = SCREEN_DEBOUNCE_MS)
            }
        }
    }

    fun retryCurrentTranslation() {
        val current = _state.value
        if (current.language.code == GoogleTranslateLanguages.ENGLISH_CODE) return
        failedCooldown.clear()
        val cached = readCachedMap(current.language.code)
        val missing = buildSeedCatalog().filter { it !in cached && shouldTranslateUiString(it) }
        val pendingTotal: Int
        synchronized(queueLock) {
            missing.forEach { text ->
                if (text !in priorityQueue && text !in inFlightStrings) {
                    backgroundQueue.add(text)
                }
            }
            pendingTotal = priorityQueue.size + backgroundQueue.size
        }
        if (pendingTotal == 0) {
            _state.value = current.copy(
                translations = cached,
                phase = TranslationPhase.IDLE,
                pendingCount = 0,
                isTranslating = false,
                errorMessage = null
            )
            return
        }
        _state.value = current.copy(
            translations = cached,
            phase = TranslationPhase.TRANSLATING_SCREEN,
            pendingCount = pendingTotal,
            isTranslating = true,
            errorMessage = null
        )
        if (autoPumpEnabled) {
            scheduleQueuePump(debounceMs = 50L)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    /** Returns an instruction appended to AI prompts so replies match the chosen language. */
    fun buildAiReplyLanguageInstruction(): String {
        val lang = _state.value.language
        if (lang.code == GoogleTranslateLanguages.ENGLISH_CODE) return ""
        return "Respond strictly in ${lang.englishName} (${lang.nativeName}, locale ${lang.code}) unless the user explicitly asks you to switch languages for a specific quote or code snippet."
    }

    internal fun queueSnapshotForTesting(): Pair<List<String>, List<String>> = synchronized(queueLock) {
        priorityQueue.toList() to backgroundQueue.toList()
    }

    internal fun takeNextBatchForTesting(maxBatchSize: Int = BATCH_SIZE): Pair<TranslationPhase, List<String>> =
        takeNextBatch(maxBatchSize)

    private fun buildSeedCatalog(): List<String> = (CORE_UI_STRINGS + extraSeedStrings).distinct()

    private fun isUnderCooldown(text: String): Boolean {
        val until = failedCooldown[text] ?: return false
        if (System.currentTimeMillis() >= until) {
            failedCooldown.remove(text)
            return false
        }
        return true
    }

    private fun scheduleQueuePump(debounceMs: Long) {
        synchronized(queueLock) {
            if (pumpJob?.isActive == true) return
            pumpJob = scope.launch {
                try {
                    if (debounceMs > 0L) delay(debounceMs)
                    drainQueues()
                } finally {
                    synchronized(queueLock) {
                        pumpJob = null
                    }
                    val hasMore = synchronized(queueLock) {
                        priorityQueue.isNotEmpty() || backgroundQueue.isNotEmpty()
                    }
                    if (hasMore && _state.value.language.code != GoogleTranslateLanguages.ENGLISH_CODE) {
                        scheduleQueuePump(debounceMs = SCREEN_DEBOUNCE_MS)
                    }
                }
            }
        }
    }

    private fun takeNextBatch(maxBatchSize: Int = BATCH_SIZE): Pair<TranslationPhase, List<String>> =
        synchronized(queueLock) {
            val fromPriority = priorityQueue.isNotEmpty()
            val source = if (fromPriority) priorityQueue else backgroundQueue
            val batch = ArrayList<String>(minOf(maxBatchSize, source.size))
            val iterator = source.iterator()
            while (iterator.hasNext() && batch.size < maxBatchSize) {
                val item = iterator.next()
                iterator.remove()
                inFlightStrings.add(item)
                batch.add(item)
            }
            val phase = when {
                batch.isEmpty() -> TranslationPhase.IDLE
                fromPriority -> TranslationPhase.TRANSLATING_SCREEN
                else -> TranslationPhase.TRANSLATING_BACKGROUND
            }
            phase to batch
        }

    private suspend fun drainQueues() {
        while (true) {
            currentCoroutineContext().ensureActive()
            val target = _state.value.language
            if (target.code == GoogleTranslateLanguages.ENGLISH_CODE) return

            val (phase, batch) = takeNextBatch(BATCH_SIZE)
            if (batch.isEmpty()) {
                if (_state.value.language.code == target.code) {
                    _state.value = _state.value.copy(
                        phase = TranslationPhase.IDLE,
                        pendingCount = 0,
                        isTranslating = false
                    )
                }
                return
            }

            val remainingBefore = synchronized(queueLock) {
                priorityQueue.size + backgroundQueue.size + batch.size
            }
            if (_state.value.language.code == target.code) {
                _state.value = _state.value.copy(
                    phase = phase,
                    pendingCount = remainingBefore,
                    isTranslating = true
                )
            }

            val succeeded = translateBatch(target, batch)
            val remainingAfter = synchronized(queueLock) {
                inFlightStrings.removeAll(batch.toSet())
                priorityQueue.size + backgroundQueue.size
            }

            if (!succeeded) {
                val retryAfter = System.currentTimeMillis() + FAILED_COOLDOWN_MS
                batch.forEach { failedCooldown[it] = retryAfter }
                if (_state.value.language.code == target.code) {
                    _state.value = _state.value.copy(
                        phase = TranslationPhase.IDLE,
                        pendingCount = remainingAfter,
                        isTranslating = false
                    )
                }
                // Stop draining background queue after a network/quota failure until user retries or switches screen
                return
            }

            if (remainingAfter == 0 && _state.value.language.code == target.code) {
                _state.value = _state.value.copy(
                    phase = TranslationPhase.IDLE,
                    pendingCount = 0,
                    isTranslating = false
                )
                return
            }
            // Brief breather between background batches to let newly visible screen strings jump ahead
            delay(INTER_BATCH_DELAY_MS)
        }
    }

    private suspend fun translateBatch(target: SupportedLanguage, batch: List<String>): Boolean {
        return try {
            context?.let { ctx ->
                runCatching { configureAppCheck(ctx, null) }
            }
            val indexedPrompt = buildString {
                appendLine("Translate every UI label below from English into ${target.englishName} (${target.nativeName}, code: ${target.code}).")
                appendLine("Keep product brand names (EclipseHome, Eclipse AI, Carbon, Helium, Hydrogen, Radium, Uranium, H.P.S, Light, Wave, Portal, Google, Samsung, Tizen) natural and readable.")
                appendLine("Keep numeric tokens like 1.1.2, ×3, ×5, 24h, 8h, %, °C, emojis, bullets, and placeholders unchanged. Return concise natural UI phrasing.")
                batch.forEachIndexed { idx, text ->
                    appendLine("$idx: $text")
                }
            }

            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(indexedPrompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                throw IllegalStateException("Translator returned an empty response.")
            }

            val parsed = parseIndexedTranslations(jsonText, batch)
            if (parsed.isEmpty()) {
                throw IllegalStateException("Could not parse translated UI strings.")
            }

            // Persist per batch so progress survives app restarts and offline navigation
            val latestCache = readCachedMap(target.code).toMutableMap()
            latestCache.putAll(parsed)
            writeCachedMap(target.code, latestCache)
            val updatedCodes = readCachedCodes() + target.code
            prefs?.edit()?.putStringSet(KEY_CACHED_CODES, updatedCodes)?.apply()

            if (_state.value.language.code == target.code) {
                val stillPending = synchronized(queueLock) {
                    priorityQueue.size + backgroundQueue.size
                }
                _state.value = _state.value.copy(
                    translations = latestCache,
                    pendingCount = stillPending,
                    errorMessage = null,
                    cachedLanguageCodes = updatedCodes,
                    revision = _state.value.revision + 1
                )
            }
            true
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out for ${target.code}", e)
            if (_state.value.language.code == target.code) {
                _state.value = _state.value.copy(
                    errorMessage = "Translation timed out. Tap Retry when connected."
                )
            }
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed for ${target.code}", e)
            if (_state.value.language.code == target.code) {
                _state.value = _state.value.copy(
                    errorMessage = "Couldn't translate UI right now. Using English until online."
                )
            }
            false
        }
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(fastTranslatorModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary translator timed out; retrying with fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary translator hit transient error; retrying with fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackTranslatorModel) }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                "unavailable" in msg || "overloaded" in msg || "quota" in msg || "rate limit" in msg
        }
        return false
    }

    internal fun parseIndexedTranslations(rawJson: String, sourceKeys: List<String>): Map<String, String> {
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("items") ?: JSONArray()
        val result = mutableMapOf<String, String>()
        for (i in 0 until arr.length()) {
            val entry = arr.optJSONObject(i) ?: continue
            val idx = entry.optInt("id", -1)
            val translated = entry.optString("text", "").trim()
            if (idx in sourceKeys.indices && translated.isNotEmpty()) {
                result[sourceKeys[idx]] = translated
            }
        }
        return result
    }

    private fun readCachedCodes(): Set<String> =
        prefs?.getStringSet(KEY_CACHED_CODES, emptySet())?.toSet().orEmpty()

    private fun readCachedMap(code: String): Map<String, String> {
        val raw = prefs?.getString(cacheKey(code), null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k, "")
                if (v.isNotBlank()) out[k] = v
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun writeCachedMap(code: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs?.edit()?.putString(cacheKey(code), obj.toString())?.apply()
    }

    private fun cacheKey(code: String) = "ui_cache_$code"

    companion object {
        private const val TAG = "AppLanguageManager"
        private const val PREFS_NAME = "eclipse_language_prefs_v1"
        private const val KEY_SELECTED_LANG_CODE = "selected_lang_code"
        private const val KEY_CACHED_CODES = "cached_lang_codes"
        private const val BATCH_SIZE = 45
        private const val SCREEN_DEBOUNCE_MS = 140L
        private const val INITIAL_SEED_DEBOUNCE_MS = 350L
        private const val INTER_BATCH_DELAY_MS = 120L
        private const val FAILED_COOLDOWN_MS = 30_000L
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        @Volatile
        private var instance: AppLanguageManager? = null

        fun getInstance(context: Context): AppLanguageManager {
            return instance ?: synchronized(this) {
                instance ?: AppLanguageManager(
                    context = context.applicationContext,
                    prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ).also { instance = it }
            }
        }

        fun createForTesting(
            prefs: SharedPreferences,
            autoPumpEnabled: Boolean = false
        ): AppLanguageManager {
            return AppLanguageManager(
                context = null,
                prefs = prefs,
                autoPumpEnabled = autoPumpEnabled
            )
        }

        fun currentReplyLanguageInstruction(): String {
            return instance?.buildAiReplyLanguageInstruction().orEmpty()
        }

        /** Core UI labels pre-seeded into the background queue for every chosen language. */
        val CORE_UI_STRINGS: List<String> = listOf(
            // Bottom Navigation & Headers
            "Home",
            "Devices",
            "Routines",
            "AI",
            "Menu",
            "Settings",
            "Sensors",
            "Automations",
            "EclipseHome Settings",
            "Local Guest Profile",
            "Google Account",
            "3D Map",
            "Find",
            "Close",
            "Cancel",
            "Retry",
            "Save",
            "Allow",
            "Done",
            "Back",
            "Next",
            "Skip",
            "Get Started",
            "Upgrade Plan",
            "Upgrade your plan",
            // Language Selector
            "Language",
            "Choose App Language",
            "Search 240+ languages…",
            "Translating interface…",
            "Translating screen…",
            "Translating rest of app…",
            "Cached offline",
            "RTL layout enabled",
            "AI replies also switch to this language",
            "Change",
            "No languages found",
            // Settings Sections
            "GOOGLE CLOUD SYNC",
            "Sign in with Google for Cloud Sync",
            "What's New",
            "Full App Tutorial",
            "Check for Updates",
            "About EclipseHome",
            "Version",
            "Appearance",
            "Security",
            "Privacy",
            "Notifications",
            "Sign Out",
            // Common Room & Device Labels
            "Living Room",
            "Bedroom",
            "Kitchen",
            "Bathroom",
            "Office",
            "Hallway",
            "Garage",
            "Garden",
            "Lights",
            "Thermostat",
            "Smart Lock",
            "Camera",
            "Speaker",
            "Air Quality",
            "Motion Sensor",
            "Door Sensor",
            "Online",
            "Offline",
            // AI Chat & Controls
            "Ask anything",
            "New chat",
            "Recent AI Chats",
            "Default",
            "Plan",
            "Plan Mode",
            "Stop",
            "Speak",
            "Listening… speak now",
            "Starting microphone…",
            "Entering Max Mode",
            "Entering Ultra Mode",
            "Don't show this warning again",
            "Enable Max (3× tokens)",
            "Enable Ultra (5× tokens)",
            "Quota Limit Reached",
            "Switch to Hydrogen",
            "Breakdown",
            "100% used",
            // What's New dialog
            "What's New in EclipseHome",
            "Got It",
            "Take Tour"
        )
    }
}
