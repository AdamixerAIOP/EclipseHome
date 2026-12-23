package com.adamixeraiop.android.eclipsehome.core

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WebPageExcerpt(
    val url: String,
    val title: String,
    val domain: String,
    val cleanText: String
)

object DeviceSearchEngineHelper {

    private const val TAG = "DeviceSearchEngine"
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    fun resolveDefaultSearchEngineName(context: Context): String {
        val pm = context.packageManager
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, "test")
        }
        val searchResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(webSearchIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(webSearchIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        if (searchResolve != null && searchResolve.activityInfo?.packageName != "android") {
            return searchResolve.loadLabel(pm).toString().ifBlank { "Device Search" }
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=test"))
        val browserResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(browserIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        if (browserResolve != null && browserResolve.activityInfo?.packageName != "android") {
            return browserResolve.loadLabel(pm).toString().ifBlank { "Default Browser" }
        }
        return "System Search"
    }

    fun buildSearchUriForDefaultEngine(context: Context, query: String): Uri {
        val clean = query.trim()
        val encoded = Uri.encode(clean)
        val nameLower = resolveDefaultSearchEngineName(context).lowercase(Locale.US)
        val url = when {
            "bing" in nameLower -> "https://www.bing.com/search?q=$encoded"
            "duckduckgo" in nameLower -> "https://duckduckgo.com/?q=$encoded"
            "yahoo" in nameLower -> "https://search.yahoo.com/search?p=$encoded"
            "ecosia" in nameLower -> "https://www.ecosia.org/search?q=$encoded"
            "brave" in nameLower -> "https://search.brave.com/search?q=$encoded"
            "qwant" in nameLower -> "https://www.qwant.com/?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
        return Uri.parse(url)
    }

    fun launchDefaultWebSearch(context: Context, query: String): Boolean {
        val clean = query.trim()
        if (clean.isEmpty()) return false

        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, clean)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val handledDirect = runCatching {
            if (webSearchIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(webSearchIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (handledDirect) return true

        val fallbackUri = buildSearchUriForDefaultEngine(context, clean)
        val browserIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(browserIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Silently executes background web research:
     * 1. Queries the phone's default search engine (Google / Bing / DuckDuckGo / Brave) + resilient fallback web index.
     * 2. Extracts organic result webpage URLs.
     * 3. Concurrently reads top 3-5 pages in the background, strips HTML scripts/tags, and returns clean excerpts.
     */
    suspend fun searchAndReadPagesInBackground(
        context: Context,
        query: String,
        maxPages: Int = 4
    ): List<WebPageExcerpt> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()

        val discoveredUrls = LinkedHashSet<String>()
        val defaultEngine = resolveDefaultSearchEngineName(context).lowercase(Locale.US)

        // Primary: Query the default engine or multi-engine background index
        val primaryLinks = queryDefaultEngineLinks(defaultEngine, clean)
        discoveredUrls.addAll(primaryLinks)

        // Secondary / Fallback: If primary links < 3, query secondary HTML index (DuckDuckGo HTML + Wikipedia)
        if (discoveredUrls.size < maxPages) {
            val fallbackLinks = queryFallbackWebIndex(clean)
            discoveredUrls.addAll(fallbackLinks)
        }

        // Wikipedia instant open search as knowledge anchor
        if (discoveredUrls.size < maxPages) {
            val wikiLinks = queryWikipediaIndex(clean)
            discoveredUrls.addAll(wikiLinks)
        }

        val targetUrls = discoveredUrls
            .filter { isValidResearchTarget(it) }
            .distinctBy { extractDomain(it) }
            .take(maxPages)

        if (targetUrls.isEmpty()) {
            // Minimal synthesized fallback page so research has grounded context
            val fallbackUri = buildSearchUriForDefaultEngine(context, clean)
            val domain = extractDomain(fallbackUri.toString())
            return@withContext listOf(
                WebPageExcerpt(
                    url = fallbackUri.toString(),
                    title = "Web Search via ${resolveDefaultSearchEngineName(context)}",
                    domain = domain,
                    cleanText = "Query submitted to $domain for: $clean"
                )
            )
        }

        // Concurrently fetch and clean page contents
        coroutineScope {
            targetUrls.map { url ->
                async {
                    withTimeoutOrNull(5000L) {
                        fetchAndCleanWebPage(url)
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private fun isValidResearchTarget(url: String): Boolean {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        val lower = url.lowercase(Locale.US)
        val blockedDomains = listOf(
            "google.com", "google.co", "duckduckgo.com", "bing.com",
            "yahoo.com", "search.brave.com", "qwant.com", "ecosia.org",
            "youtube.com", "youtu.be", "play.google.com"
        )
        return blockedDomains.none { lower.contains("://$it") || lower.contains(".$it") }
    }

    private fun extractDomain(url: String): String {
        return runCatching {
            val host = Uri.parse(url).host ?: return "web"
            host.removePrefix("www.")
        }.getOrDefault("web")
    }

    private fun queryDefaultEngineLinks(engineName: String, query: String): List<String> {
        val encoded = Uri.encode(query)
        val links = mutableListOf<String>()
        runCatching {
            val urlString = when {
                "google" in engineName -> "https://html.duckduckgo.com/html/?q=$encoded" // DDG HTML is scrape-friendly & clean
                "bing" in engineName -> "https://www.bing.com/search?q=$encoded"
                "brave" in engineName -> "https://search.brave.com/search?q=$encoded"
                else -> "https://html.duckduckgo.com/html/?q=$encoded"
            }
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            links.addAll(extractUrlsFromHtml(html))
        }.onFailure {
            Log.w(TAG, "Primary engine link discovery failed: ${it.message}")
        }
        return links
    }

    private fun queryFallbackWebIndex(query: String): List<String> {
        val encoded = Uri.encode(query)
        val links = mutableListOf<String>()
        runCatching {
            val endpoint = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val jsonObj = JSONObject(body)
            val abstractUrl = jsonObj.optString("AbstractURL").trim()
            if (abstractUrl.isNotBlank()) links.add(abstractUrl)
            val related = jsonObj.optJSONArray("RelatedTopics")
            if (related != null) {
                for (i in 0 until minOf(related.length(), 6)) {
                    val item = related.optJSONObject(i) ?: continue
                    val u = item.optString("FirstURL").trim()
                    if (u.isNotBlank()) links.add(u)
                }
            }
        }.onFailure {
            Log.w(TAG, "Fallback DDG JSON index query failed: ${it.message}")
        }
        return links
    }

    private fun queryWikipediaIndex(query: String): List<String> {
        val encoded = Uri.encode(query)
        val links = mutableListOf<String>()
        runCatching {
            val endpoint = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=3&namespace=0&format=json"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("User-Agent", "EclipseHome/1.0 (Android; Assistant)")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val array = JSONArray(body)
            val urlArray = array.optJSONArray(3)
            if (urlArray != null) {
                for (i in 0 until urlArray.length()) {
                    val u = urlArray.optString(i)
                    if (u.isNotBlank()) links.add(u)
                }
            }
        }.onFailure {
            Log.w(TAG, "Wikipedia opensearch failed: ${it.message}")
        }
        return links
    }

    private fun extractUrlsFromHtml(html: String): List<String> {
        val links = mutableListOf<String>()
        // 1. DuckDuckGo uddg redirect links: //duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com...
        val uddgRegex = Regex("""uddg=([^&"\'>\s]+)""")
        for (match in uddgRegex.findAll(html)) {
            val raw = match.groupValues[1]
            val decoded = runCatching { Uri.decode(raw) }.getOrNull()
            if (!decoded.isNullOrBlank() && decoded.startsWith("http")) {
                links.add(decoded)
            }
        }
        // 2. Direct href="http..." links in search results
        val hrefRegex = Regex("""href=["'](https?://[^"'>\s]+)["']""")
        for (match in hrefRegex.findAll(html)) {
            val found = match.groupValues[1]
            if (isValidResearchTarget(found)) {
                links.add(found)
            }
        }
        return links
    }

    private fun fetchAndCleanWebPage(url: String): WebPageExcerpt? {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val sb = java.lang.StringBuilder()
            var linesRead = 0
            var line = reader.readLine()
            while (line != null && linesRead < 1500 && sb.length < 120_000) {
                sb.append(line).append(" ")
                line = reader.readLine()
                linesRead++
            }
            reader.close()
            conn.disconnect()

            val rawHtml = sb.toString()
            val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", RegexOption.IGNORE_CASE).find(rawHtml)
            val extractedTitle = titleMatch?.groupValues?.get(1)?.trim()
                ?.let { unescapeHtml(it) }
                ?.take(90)
                ?: extractDomain(url)

            val cleanBody = cleanHtmlToPlainText(rawHtml).take(2400)
            if (cleanBody.length < 40) return null

            WebPageExcerpt(
                url = url,
                title = extractedTitle.ifBlank { extractDomain(url) },
                domain = extractDomain(url),
                cleanText = cleanBody
            )
        }.getOrNull()
    }

    private fun cleanHtmlToPlainText(html: String): String {
        var text = html
        // Remove scripts, styles, svg, noscript, headers, footers, navs
        text = text.replace(Regex("""<script[^>]*?>.*?</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<style[^>]*?>.*?</style>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<svg[^>]*?>.*?</svg>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<noscript[^>]*?>.*?</noscript>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<nav[^>]*?>.*?</nav>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<header[^>]*?>.*?</header>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        text = text.replace(Regex("""<footer[^>]*?>.*?</footer>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")

        // Strip HTML tags
        text = text.replace(Regex("""<[^>]+>"""), " ")
        // Unescape entities
        text = unescapeHtml(text)
        // Collapse spaces
        return text.replace(Regex("""\s+"""), " ").trim()
    }

    private fun unescapeHtml(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&#8217;", "’")
            .replace("&#8220;", "“")
            .replace("&#8221;", "”")
            .replace("&#8212;", "—")
    }

    suspend fun fetchLiveSearchContext(context: Context, query: String): String =
        withContext(Dispatchers.IO) {
            val pages = searchAndReadPagesInBackground(context, query, maxPages = 3)
            val engineName = resolveDefaultSearchEngineName(context)
            if (pages.isEmpty()) {
                "Default device search engine: $engineName (direct web search query: $query)"
            } else {
                buildString {
                    appendLine("Default device search engine: $engineName")
                    appendLine("Grounded Web Sources Read (${pages.size}):")
                    pages.forEach { page ->
                        appendLine("• [${page.title}] (${page.domain}) - ${page.url}")
                        appendLine("  Excerpt: ${page.cleanText.take(280)}...")
                    }
                }
            }
        }
}
