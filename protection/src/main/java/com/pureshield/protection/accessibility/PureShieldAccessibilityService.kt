package com.pureshield.protection.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.pureshield.core.common.model.ProtectionLayer
import com.pureshield.core.database.DatabaseProvider
import com.pureshield.core.database.entity.BlockedAppEntity
import com.pureshield.core.database.entity.ProtectionEventEntity
import com.pureshield.core.security.SecurityPreferences
import com.pureshield.protection.filter.BlocklistManager
import com.pureshield.protection.overlay.BlockerOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/**
 * Monitors major browsers, target social/messaging apps, blocked app schedules,
 * Incognito/Private mode indicators, and Android Settings anti-tamper screens.
 */
class PureShieldAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: SecurityPreferences

    @Volatile
    private var cachedAppRules: List<BlockedAppEntity> = emptyList()

    @Volatile
    private var lastTriggerTimeMillis: Long = 0L

    @Volatile
    private var lastRulesRefreshMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        prefs = SecurityPreferences(this)
        serviceScope.launch {
            BlocklistManager.ensureLoaded(applicationContext)
            refreshAppRules()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val now = System.currentTimeMillis()
        if (now - lastRulesRefreshMillis > RULES_REFRESH_INTERVAL_MS) {
            lastRulesRefreshMillis = now
            serviceScope.launch { refreshAppRules() }
        }

        // 1. Anti-Tamper Settings Guard (only active when Strict Mode is enabled)
        if (pkg == SETTINGS_PACKAGE && prefs.strictModeEnabled) {
            val root = rootInActiveWindow
            val screenText = collectLimitedText(root, maxNodes = 40)
            if (isProtectedSettingsScreen(screenText)) {
                triggerBlock(
                    layer = ProtectionLayer.DEVICE_ADMIN,
                    action = "ANTI_TAMPER_SETTINGS",
                    detail = screenText.take(80),
                    goHome = true,
                    redirectToApp = true
                )
                return
            }
        }

        // 2. App Blocker (permanent or scheduled night hours)
        val appRule = cachedAppRules.firstOrNull { it.packageName == pkg }
        if (appRule != null && isAppRuleActiveNow(appRule)) {
            triggerBlock(
                layer = ProtectionLayer.ACCESSIBILITY_GUARD,
                action = "BLOCKED_APP",
                detail = pkg,
                goHome = true
            )
            return
        }

        // 3. Browser & Social App Content / URL / Incognito Guard
        if (!MONITORED_PACKAGES.contains(pkg)) return

        val root = rootInActiveWindow ?: return

        // 3a. Optional Incognito / Private Mode block in browsers
        if (BROWSER_PACKAGES.contains(pkg) && prefs.blockIncognitoMode) {
            val headerText = collectLimitedText(root, maxNodes = 25).lowercase(Locale.ROOT)
            if (INCOGNITO_MARKERS.any { headerText.contains(it) }) {
                triggerBlock(
                    layer = ProtectionLayer.ACCESSIBILITY_GUARD,
                    action = "BLOCKED_INCOGNITO",
                    detail = pkg,
                    goHome = true
                )
                return
            }
        }

        // 3b. Extract text from URL bars, EditText inputs, and event text
        val candidates = ArrayList<String>(8)
        event.text?.forEach { cs ->
            if (!cs.isNullOrBlank()) candidates.add(cs.toString())
        }

        collectAddressAndInputTexts(root, pkg, candidates, maxDepth = 6)

        // For social apps (X/Twitter, Telegram, Reddit), also scan visible feed posts & usernames
        if (SOCIAL_PACKAGES.contains(pkg)) {
            val feedText = collectLimitedText(root, maxNodes = 90)
            if (feedText.isNotBlank()) {
                candidates.add(feedText)
            }
        }

        for (candidate in candidates) {
            val match = BlocklistManager.findBlockedMatch(candidate)
            if (match != null) {
                triggerBlock(
                    layer = ProtectionLayer.ACCESSIBILITY_GUARD,
                    action = "BLOCKED_KEYWORD_OR_URL",
                    detail = "$pkg:$match",
                    goHome = SOCIAL_PACKAGES.contains(pkg)
                )
                return
            }
        }
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt.
    }

    override fun onDestroy() {
        isConnected = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun triggerBlock(
        layer: ProtectionLayer,
        action: String,
        detail: String,
        goHome: Boolean,
        redirectToApp: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerTimeMillis < TRIGGER_COOLDOWN_MS) return
        lastTriggerTimeMillis = now

        if (goHome) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }

        if (redirectToApp) {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                runCatching { startActivity(launch) }
            }
        }

        BlockerOverlayManager.show(this)

        serviceScope.launch {
            runCatching {
                DatabaseProvider.get(applicationContext).protectionEventDao().insert(
                    ProtectionEventEntity(
                        layer = layer.name,
                        action = action,
                        detail = detail
                    )
                )
            }
        }
    }

    private suspend fun refreshAppRules() {
        runCatching {
            cachedAppRules = DatabaseProvider.get(applicationContext)
                .blockedAppDao()
                .getActiveRules()
        }
    }

    private fun isAppRuleActiveNow(rule: BlockedAppEntity): Boolean {
        if (rule.blockPermanently) return true
        if (!rule.scheduleEnabled) return false

        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = rule.scheduleStartMinutes
        val end = rule.scheduleEndMinutes

        return if (start <= end) {
            nowMinutes in start until end
        } else {
            // Overnight window (e.g., 23:00 -> 06:00)
            nowMinutes >= start || nowMinutes < end
        }
    }

    private fun isProtectedSettingsScreen(screenText: String): Boolean {
        if (screenText.isBlank()) return false
        val lower = screenText.lowercase(Locale.ROOT)
        val mentionsApp = lower.contains("pureshield") || lower.contains("درع الحماية")
        val mentionsProtectedSection = PROTECTED_SETTINGS_KEYWORDS.any { lower.contains(it) }
        return mentionsApp && mentionsProtectedSection
    }

    private fun collectLimitedText(node: AccessibilityNodeInfo?, maxNodes: Int): String {
        node ?: return ""
        val sb = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(node)
        var visited = 0

        while (queue.isNotEmpty() && visited < maxNodes) {
            val current = queue.removeFirst()
            visited++
            val t = current.text
            if (!t.isNullOrBlank()) {
                sb.append(t).append(' ')
            }
            val desc = current.contentDescription
            if (!desc.isNullOrBlank()) {
                sb.append(desc).append(' ')
            }
            for (i in 0 until current.childCount) {
                val child = current.getChild(i)
                if (child != null) queue.add(child)
            }
        }
        return sb.toString()
    }

    private fun collectAddressAndInputTexts(
        node: AccessibilityNodeInfo,
        pkg: String,
        out: MutableList<String>,
        maxDepth: Int,
        depth: Int = 0
    ) {
        if (depth > maxDepth || out.size > 20) return

        val viewId = node.viewIdResourceName ?: ""
        val isUrlBar = ADDRESS_BAR_HINTS.any { viewId.contains(it, ignoreCase = true) }
        val isEditable = node.isEditable || node.className?.toString()?.contains("EditText") == true

        if (isUrlBar || isEditable) {
            val text = node.text?.toString()
            if (!text.isNullOrBlank()) {
                out.add(text)
            }
        }

        // For social apps, inspect visible search query hints
        if (!BROWSER_PACKAGES.contains(pkg) && viewId.contains("search", ignoreCase = true)) {
            val text = node.text?.toString()
            if (!text.isNullOrBlank()) {
                out.add(text)
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectAddressAndInputTexts(child, pkg, out, maxDepth, depth + 1)
        }
    }

    companion object {
        private const val SETTINGS_PACKAGE = "com.android.settings"
        private const val TRIGGER_COOLDOWN_MS = 1800L
        private const val RULES_REFRESH_INTERVAL_MS = 15_000L

        @Volatile
        var isConnected: Boolean = false
            private set

        private val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.microsoft.emmx",
            "com.brave.browser",
            "com.opera.browser",
            "com.opera.mini.native",
            "com.sec.android.app.sbrowser"
        )

        private val SOCIAL_PACKAGES = setOf(
            "org.telegram.messenger",
            "com.twitter.android",
            "com.reddit.frontpage"
        )

        private val MONITORED_PACKAGES = BROWSER_PACKAGES + SOCIAL_PACKAGES

        private val ADDRESS_BAR_HINTS = listOf(
            "url_bar",
            "location_bar",
            "search_box_text",
            "mozac_browser_toolbar_url_view",
            "address_bar"
        )

        private val INCOGNITO_MARKERS = listOf(
            "you've gone incognito",
            "incognito tab",
            "private tab",
            "inprivate",
            "التصفح المتخفي",
            "علامة تبويب خاصة",
            "التصفح الخاص"
        )

        private val PROTECTED_SETTINGS_KEYWORDS = listOf(
            "uninstall",
            "force stop",
            "clear storage",
            "clear data",
            "device admin",
            "accessibility",
            "vpn",
            "إلغاء التثبيت",
            "إيقاف إجباري",
            "مسح البيانات",
            "مسؤول الجهاز",
            "إمكانية الوصول"
        )
    }
}
