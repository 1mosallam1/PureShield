package com.pureshield.protection.filter

import android.content.Context
import com.pureshield.core.common.text.ArabicTextNormalizer
import com.pureshield.core.database.DatabaseProvider
import com.pureshield.core.database.entity.BlockedKeywordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Holds compiled, thread-safe domain and keyword blocklists loaded from
 * bundled assets and the user's offline Room database.
 */
object BlocklistManager {

    private val blockedDomains = ConcurrentHashMap.newKeySet<String>()
    private val exactBoundaryKeywords = CopyOnWriteArrayList<Regex>()
    private val phraseKeywords = CopyOnWriteArrayList<String>()
    private val domainBrandKeywords = CopyOnWriteArrayList<String>()

    @Volatile
    private var loaded = false

    /**
     * SafeSearch IP overrides (forces family-safe search on major engines).
     * Google SafeSearch VIP: 216.239.38.120
     * Bing Strict SafeSearch: 204.79.197.220
     * DuckDuckGo Safe: 52.142.124.215
     * YouTube Restricted Mode Moderate: 216.239.38.119
     */
    val safeSearchOverrides: Map<String, String> = mapOf(
        "google.com" to "216.239.38.120",
        "www.google.com" to "216.239.38.120",
        "google.com.eg" to "216.239.38.120",
        "www.google.com.eg" to "216.239.38.120",
        "google.com.sa" to "216.239.38.120",
        "www.google.com.sa" to "216.239.38.120",
        "bing.com" to "204.79.197.220",
        "www.bing.com" to "204.79.197.220",
        "duckduckgo.com" to "52.142.124.215",
        "www.duckduckgo.com" to "52.142.124.215",
        "youtube.com" to "216.239.38.119",
        "www.youtube.com" to "216.239.38.119",
        "m.youtube.com" to "216.239.38.119"
    )

    suspend fun ensureLoaded(context: Context) {
        if (loaded) return
        reload(context)
    }

    suspend fun reload(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val domainSet = HashSet<String>()
        val exactList = ArrayList<Regex>()
        val phraseList = ArrayList<String>()
        val brandList = ArrayList<String>()

        // 1. Load bundled domains
        runCatching {
            appContext.assets.open("blocklist_domains.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .forEach { domainSet.add(it.removePrefix("www.")) }
            }
        }

        // 2. Load bundled keywords respecting the 5 user sections
        runCatching {
            var currentSection = 0
            appContext.assets.open("blocked_keywords.txt").bufferedReader().useLines { lines ->
                for (rawLine in lines) {
                    val line = rawLine.trim()
                    if (line.isEmpty()) continue
                    if (line.startsWith("#")) {
                        when {
                            line.contains("1.") -> currentSection = 1
                            line.contains("2.") -> currentSection = 2
                            line.contains("3.") -> currentSection = 3
                            line.contains("4.") -> currentSection = 4
                            line.contains("5.") -> currentSection = 5
                        }
                        continue
                    }

                    val normalized = ArabicTextNormalizer.normalize(line)
                    if (normalized.isEmpty()) continue

                    when (currentSection) {
                        1 -> brandList.add(normalized)
                        3, 5 -> phraseList.add(normalized)
                        2, 4 -> exactList.add(buildWordBoundaryRegex(normalized))
                        else -> {
                            if (normalized.contains(" ")) {
                                phraseList.add(normalized)
                            } else {
                                exactList.add(buildWordBoundaryRegex(normalized))
                            }
                        }
                    }
                }
            }
        }

        // 3. Merge custom Room DB domains & keywords
        val db = DatabaseProvider.get(appContext)
        runCatching {
            db.blockedDomainDao().getAllDomainNames()
                .map { it.trim().lowercase().removePrefix("www.") }
                .filter { it.isNotEmpty() }
                .forEach { domainSet.add(it) }
        }

        runCatching {
            db.blockedKeywordDao().getAll().forEach { entity ->
                val norm = ArabicTextNormalizer.normalize(entity.rawKeyword)
                if (norm.isNotEmpty()) {
                    when (entity.matchType) {
                        BlockedKeywordEntity.MATCH_DOMAIN_BRAND -> brandList.add(norm)
                        BlockedKeywordEntity.MATCH_PHRASE -> phraseList.add(norm)
                        else -> exactList.add(buildWordBoundaryRegex(norm))
                    }
                }
            }
        }

        blockedDomains.clear()
        blockedDomains.addAll(domainSet)

        exactBoundaryKeywords.clear()
        exactBoundaryKeywords.addAll(exactList)

        phraseKeywords.clear()
        phraseKeywords.addAll(phraseList)

        domainBrandKeywords.clear()
        domainBrandKeywords.addAll(brandList)

        loaded = true
    }

    fun isDomainBlocked(domain: String): Boolean {
        val clean = domain.trim().lowercase().trimEnd('.')
        if (clean.isEmpty()) return false

        // Exact or parent domain suffix match
        var candidate = clean
        while (candidate.isNotEmpty()) {
            if (blockedDomains.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot == -1) break
            candidate = candidate.substring(dot + 1)
        }

        // Also match explicit adult platform brands inside hostname
        for (brand in domainBrandKeywords) {
            if (brand.length >= 4 && clean.contains(brand)) {
                return true
            }
        }

        return false
    }

    fun getSafeSearchOverrideIp(domain: String): String? {
        val clean = domain.trim().lowercase().trimEnd('.')
        return safeSearchOverrides[clean]
    }

    /**
     * Checks raw URL or search input text against compiled keywords & phrases.
     * Returns the matched trigger string or null if safe.
     */
    fun findBlockedMatch(text: String): String? {
        if (text.isBlank()) return null
        val normalized = ArabicTextNormalizer.normalize(text)
        if (normalized.isEmpty()) return null

        // 1. Check domain brands (only if text looks like URL or contains full brand)
        for (brand in domainBrandKeywords) {
            if (normalized.contains(brand)) {
                return brand
            }
        }

        // 2. Check compound phrases (English & Arabic)
        for (phrase in phraseKeywords) {
            if (normalized.contains(phrase)) {
                return phrase
            }
        }

        // 3. Check exact word-boundary keywords (English & Arabic)
        for (regex in exactBoundaryKeywords) {
            if (regex.containsMatchIn(normalized)) {
                return regex.pattern
            }
        }

        return null
    }

    private fun buildWordBoundaryRegex(keyword: String): Regex {
        val escaped = Regex.escape(keyword)
        // Works for both Latin and Arabic letters/digits
        return Regex("(?<![\\p{L}\\p{N}])$escaped(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    }
}
