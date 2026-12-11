package com.navai.browser.plugins

import android.webkit.WebView
import com.navai.browser.data.UserscriptDao
import com.navai.browser.engine.PageLifecycleObserver
import com.navai.browser.mcp.SensitiveDomainGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ParsedUserscriptMetadata(
    val name: String,
    val description: String,
    val matches: List<String>,
    val excludes: List<String>,
    val runAt: String
)

/**
 * Pure JVM Tampermonkey-compatible metadata parser & wildcard URL matcher.
 * Fully unit-testable without Android Robolectric.
 */
object UserscriptMatcher {

    private val metaLineRegex = Regex("""^\s*//\s*@([a-zA-Z0-9_-]+)\s+(.+?)\s*$""")

    fun parseMetadata(sourceCode: String): ParsedUserscriptMetadata {
        var name = "Untitled Userscript"
        var description = ""
        val matches = mutableListOf<String>()
        val excludes = mutableListOf<String>()
        var runAt = "document-end"

        var inBlock = false
        for (line in sourceCode.lines()) {
            val trimmed = line.trim()
            if (trimmed.contains("==UserScript==")) {
                inBlock = true
                continue
            }
            if (trimmed.contains("==/UserScript==")) {
                break
            }
            if (!inBlock) continue
            val m = metaLineRegex.find(line) ?: continue
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].trim()
            when (key) {
                "name" -> name = value
                "description" -> description = value
                "match", "include" -> if (value.isNotEmpty()) matches.add(value)
                "exclude" -> if (value.isNotEmpty()) excludes.add(value)
                "run-at" -> if (value in setOf("document-start", "document-end", "document-idle")) {
                    runAt = value
                }
            }
        }
        if (matches.isEmpty()) {
            matches.add("*://*/*")
        }
        return ParsedUserscriptMetadata(
            name = name,
            description = description,
            matches = matches,
            excludes = excludes,
            runAt = runAt
        )
    }

    /**
     * Evaluates whether a userscript is allowed to run on [url].
     * HARD SECURITY RULE:
     * NEVER returns true on banking, payment, UPI, or UIDAI auth domains,
     * regardless of what @match pattern the user wrote!
     */
    fun shouldInject(
        url: String,
        matchPatterns: List<String>,
        excludePatterns: List<String>,
        sensitiveMcpStepActive: Boolean = false
    ): Boolean {
        if (sensitiveMcpStepActive) return false
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        if (SensitiveDomainGuard.isSensitiveDomain(url)) return false

        val matched = matchPatterns.any { matchesPattern(url, it) }
        if (!matched) return false
        val excluded = excludePatterns.any { matchesPattern(url, it) }
        return !excluded
    }

    fun matchesPattern(url: String, rawPattern: String): Boolean {
        val pattern = rawPattern.trim()
        if (pattern.isEmpty()) return false
        if (pattern == "*" || pattern == "*://*/*") return true

        // Special-case Tampermonkey subdomain wildcard "*://*.example.com/*" so it matches apex + subdomains
        val normalized = pattern.replace("://*.", "://(?:[^/]+\\.)?")
        val regexBuilder = StringBuilder("^")
        var i = 0
        while (i < normalized.length) {
            if (normalized.startsWith("(?:[^/]+\\.)?", i)) {
                regexBuilder.append("(?:[^/]+\\.)?")
                i += "(?:[^/]+\\.)?".length
                continue
            }
            when (val ch = normalized[i]) {
                '*' -> regexBuilder.append(".*")
                '.', '?', '+', '^', '$', '(', ')', '[', ']', '{', '}', '|', '\\' -> {
                    regexBuilder.append('\\').append(ch)
                }
                else -> regexBuilder.append(ch)
            }
            i++
        }
        regexBuilder.append('$')
        return runCatching {
            Regex(regexBuilder.toString(), RegexOption.IGNORE_CASE).matches(url)
        }.getOrDefault(false)
    }
}

/**
 * Lightweight built-in Userscript (.user.js) injector.
 * No Chrome Web Store .crx bloat — pure safe JS injection with strict financial domain protection.
 */
class UserscriptEngine(
    private val userscriptDao: UserscriptDao,
    scope: CoroutineScope,
    private val isSensitiveMcpStepActive: () -> Boolean,
    private val isTabIncognito: (String) -> Boolean = { false }
) : PageLifecycleObserver {

    private val _scripts = MutableStateFlow<List<UserscriptEntity>>(emptyList())
    val scripts: StateFlow<List<UserscriptEntity>> = _scripts.asStateFlow()

    @Volatile
    private var enabledScriptsCache: List<UserscriptEntity> = emptyList()

    init {
        scope.launch(Dispatchers.IO) {
            userscriptDao.observeAll().collect { all ->
                _scripts.value = all
                enabledScriptsCache = all.filter { it.enabled }
            }
        }
    }

    override fun onPageStarted(tabId: String, view: WebView, url: String) {
        injectMatchingScripts(tabId, view, url, targetRunAt = setOf("document-start"))
    }

    override fun onPageFinished(tabId: String, view: WebView, url: String) {
        injectMatchingScripts(tabId, view, url, targetRunAt = setOf("document-end", "document-idle"))
    }

    private fun injectMatchingScripts(tabId: String, view: WebView, url: String, targetRunAt: Set<String>) {
        val sensitiveStep = isSensitiveMcpStepActive()
        if (sensitiveStep || isTabIncognito(tabId) || SensitiveDomainGuard.isSensitiveDomain(url)) return

        val candidates = enabledScriptsCache.filter { it.runAt in targetRunAt }
        if (candidates.isEmpty()) return

        for (script in candidates) {
            val matches = script.matchPatterns.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val excludes = script.excludePatterns.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (UserscriptMatcher.shouldInject(url, matches, excludes, sensitiveMcpStepActive = false)) {
                val safeWrapper = buildString {
                    append("(function(){try{\n")
                    append(script.sourceCode)
                    append("\n}catch(e){console.warn('[NavAI Userscript] ', e && e.message);}})();")
                }
                view.post {
                    view.evaluateJavascript(safeWrapper, null)
                }
            }
        }
    }

    suspend fun saveFromRawSource(rawSource: String, existingId: Long = 0L, enabled: Boolean = true): UserscriptEntity {
        val meta = UserscriptMatcher.parseMetadata(rawSource)
        val entity = UserscriptEntity(
            id = existingId,
            name = meta.name,
            description = meta.description.ifBlank { "Custom .user.js script" },
            matchPatterns = meta.matches.joinToString("\n"),
            excludePatterns = meta.excludes.joinToString("\n"),
            runAt = meta.runAt,
            sourceCode = rawSource,
            enabled = enabled,
            isBuiltIn = false
        )
        val id = userscriptDao.upsert(entity)
        return entity.copy(id = if (existingId == 0L) id else existingId)
    }

    suspend fun toggleScript(script: UserscriptEntity, enabled: Boolean) {
        userscriptDao.update(script.copy(enabled = enabled))
    }

    suspend fun deleteScript(script: UserscriptEntity) {
        userscriptDao.delete(script)
    }
}
