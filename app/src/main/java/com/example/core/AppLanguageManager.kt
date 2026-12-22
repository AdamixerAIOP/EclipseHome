package com.example.core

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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class AppLanguageUiState(
    val language: SupportedLanguage = GoogleTranslateLanguages.ALL.first(),
    val translations: Map<String, String> = emptyMap(),
    val isTranslating: Boolean = false,
    val errorMessage: String? = null,
    val cachedLanguageCodes: Set<String> = emptySet()
) {
    val isRtl: Boolean get() = language.isRtl

    fun tr(english: String): String {
        if (language.code == GoogleTranslateLanguages.ENGLISH_CODE) return english
        return translations[english]?.takeIf { it.isNotBlank() } ?: english
    }
}

val LocalAppLanguageState = compositionLocalOf { AppLanguageUiState() }

/** Convenience composable string resolver backed by [AppLanguageManager] live cache. */
@Composable
fun tr(english: String): String = LocalAppLanguageState.current.tr(english)

/**
 * Manages the active app language (all 240+ Google Translate locales), RTL layout flag,
 * persistent per-language translation cache, and live batch UI translation via Firebase AI Logic.
 */
class AppLanguageManager private constructor(
    private val context: Context? = null,
    private val prefs: SharedPreferences? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppLanguageUiState> = _state.asStateFlow()

    private val translationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "items" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.integer(description = "Original numeric index of the phrase"),
                            "text" to Schema.string(description = "Translated phrase preserving punctuation and placeholders")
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
        activeJob?.cancel()

        if (target.code == GoogleTranslateLanguages.ENGLISH_CODE) {
            _state.value = _state.value.copy(
                language = target,
                translations = emptyMap(),
                isTranslating = false,
                errorMessage = null
            )
            return
        }

        val cached = readCachedMap(target.code)
        val missing = CORE_UI_STRINGS.filter { it !in cached }
        _state.value = _state.value.copy(
            language = target,
            translations = cached,
            isTranslating = missing.isNotEmpty(),
            errorMessage = null
        )

        if (missing.isEmpty()) return
        translateMissingStrings(target, cached, missing)
    }

    fun retryCurrentTranslation() {
        val current = _state.value.language
        if (current.code == GoogleTranslateLanguages.ENGLISH_CODE) return
        val cached = readCachedMap(current.code)
        val missing = CORE_UI_STRINGS.filter { it !in cached }
        if (missing.isEmpty()) {
            _state.value = _state.value.copy(translations = cached, isTranslating = false, errorMessage = null)
            return
        }
        _state.value = _state.value.copy(isTranslating = true, errorMessage = null)
        translateMissingStrings(current, cached, missing)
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

    private fun translateMissingStrings(
        target: SupportedLanguage,
        existingCache: Map<String, String>,
        missing: List<String>
    ) {
        activeJob = scope.launch {
            try {
                if (context != null) {
                    runCatching { configureAppCheck(context, null) }
                }
                val indexedPrompt = buildString {
                    appendLine("Translate every UI label below from English into ${target.englishName} (${target.nativeName}, code: ${target.code}).")
                    appendLine("Keep product brand names (EclipseHome, Eclipse AI, Carbon, Helium, Hydrogen, Radium, Uranium, H.P.S, Light, Wave, Portal, Google) natural and readable.")
                    appendLine("Keep numeric tokens like 1.1.1, ×3, ×5, 24h, 8h, and placeholders unchanged. Return concise natural UI phrasing matching the original tone.")
                    missing.forEachIndexed { idx, text ->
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

                val parsed = parseIndexedTranslations(jsonText, missing)
                if (parsed.isEmpty()) {
                    throw IllegalStateException("Could not parse translated UI strings.")
                }

                val merged = existingCache.toMutableMap().apply { putAll(parsed) }
                writeCachedMap(target.code, merged)
                val updatedCodes = readCachedCodes() + target.code
                prefs?.edit()?.putStringSet(KEY_CACHED_CODES, updatedCodes)?.apply()

                if (_state.value.language.code == target.code) {
                    _state.value = _state.value.copy(
                        translations = merged,
                        isTranslating = false,
                        errorMessage = null,
                        cachedLanguageCodes = updatedCodes
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out for ${target.code}", e)
                if (_state.value.language.code == target.code) {
                    _state.value = _state.value.copy(
                        isTranslating = false,
                        errorMessage = "Translation timed out. Tap Retry when connected."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed for ${target.code}", e)
                if (_state.value.language.code == target.code) {
                    _state.value = _state.value.copy(
                        isTranslating = false,
                        errorMessage = "Couldn't translate UI right now. Using English until online."
                    )
                }
            }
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

        fun createForTesting(prefs: SharedPreferences): AppLanguageManager {
            return AppLanguageManager(context = null, prefs = prefs)
        }

        fun currentReplyLanguageInstruction(): String {
            return instance?.buildAiReplyLanguageInstruction().orEmpty()
        }

        /** Core UI labels translated in one fast structured batch per chosen language. */
        val CORE_UI_STRINGS: List<String> = listOf(
            // Bottom Navigation & Headers
            "Home",
            "Devices",
            "Routines",
            "AI",
            "Menu",
            "Settings",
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
            "Upgrade Plan",
            "Upgrade your plan",
            // Language Selector
            "Language",
            "Choose App Language",
            "Search 240+ languages…",
            "Translating interface…",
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
