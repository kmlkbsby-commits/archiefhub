package com.example.util.link

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Domain-specific archival fallback and display configuration.
 */
data class ArchivalDomainConfig(
    val domain: String,
    val displayName: String,
    val fallbackUrl: String,
    val isWhitelisted: Boolean = true
)

/**
 * Result of the pre-check health validation of a web link.
 */
sealed class LinkHealthResult {
    data class Healthy(val secureUrl: String, val statusCode: Int) : LinkHealthResult()
    data class NotFound(val requestedUrl: String, val fallbackUrl: String, val domainName: String, val statusCode: Int = 404) : LinkHealthResult()
    data class ServerError(val requestedUrl: String, val fallbackUrl: String, val domainName: String, val statusCode: Int) : LinkHealthResult()
    data class Unreachable(val requestedUrl: String, val fallbackUrl: String, val domainName: String, val reason: String) : LinkHealthResult()
}

/**
 * State passed to the UI to render the custom 404 / broken link fallback dialog.
 */
data class LinkErrorState(
    val originalUrl: String,
    val fallbackUrl: String,
    val domainName: String,
    val statusCode: Int? = null,
    val errorDescription: String
)

/**
 * Central Link Security, HTTPS Enforcement, Chrome Custom Tabs & 404 Prevention Manager.
 */
object LinkSecurityManager {

    private const val TAG = "LinkSecurityManager"

    // Primary brand color for Chrome Custom Tabs toolbar (#0F2027 Heritage Navy)
    private const val CUSTOM_TAB_TOOLBAR_COLOR = 0xFF0F2027.toInt()

    // Lightweight OkHttpClient for fast pre-flight link validation (2s connect/read, 4.5s total call timeout)
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(2000, TimeUnit.MILLISECONDS)
            .readTimeout(2000, TimeUnit.MILLISECONDS)
            .callTimeout(4500, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    // Bounded LRU in-memory cache for validated link health results (URL -> (Timestamp, Result))
    private const val MAX_CACHE_ENTRIES = 100
    private val healthCache: MutableMap<String, Pair<Long, LinkHealthResult>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, Pair<Long, LinkHealthResult>>(64, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<String, Pair<Long, LinkHealthResult>>?
                ): Boolean = size > MAX_CACHE_ENTRIES
            }
        )
    private const val CACHE_EXPIRATION_MS = 5 * 60 * 1000L // 5 minutes

    // Known Archival Institutions & Trusted Domain Configurations
    private val archivalDomains = listOf(
        ArchivalDomainConfig(
            domain = "nationaalarchief.nl",
            displayName = "Nationaal Archief (Den Haag)",
            fallbackUrl = "https://www.nationaalarchief.nl/"
        ),
        ArchivalDomainConfig(
            domain = "openarchieven.nl",
            displayName = "Open Archieven (Coret Genealogie)",
            fallbackUrl = "https://www.openarchieven.nl/"
        ),
        ArchivalDomainConfig(
            domain = "europeana.eu",
            displayName = "Europeana Cultural Heritage",
            fallbackUrl = "https://www.europeana.eu/"
        ),
        ArchivalDomainConfig(
            domain = "kvan.nl",
            displayName = "KVAN (Koninklijke Vereniging van Archivarissen)",
            fallbackUrl = "https://www.kvan.nl/"
        ),
        ArchivalDomainConfig(
            domain = "rijksoverheid.nl",
            displayName = "Rijksoverheid",
            fallbackUrl = "https://www.rijksoverheid.nl/"
        ),
        ArchivalDomainConfig(
            domain = "unesco.org",
            displayName = "UNESCO World Heritage",
            fallbackUrl = "https://www.unesco.org/"
        ),
        ArchivalDomainConfig(
            domain = "kia.pleio.nl",
            displayName = "Kennisnetwerk Informatie en Archief (KIA)",
            fallbackUrl = "https://kia.pleio.nl/"
        ),
        ArchivalDomainConfig(
            domain = "netwerkdigitaalerfgoed.nl",
            displayName = "Netwerk Digitaal Erfgoed (NDE)",
            fallbackUrl = "https://www.netwerkdigitaalerfgoed.nl/"
        ),
        ArchivalDomainConfig(
            domain = "amsterdam.nl",
            displayName = "Stadsarchief Amsterdam",
            fallbackUrl = "https://www.amsterdam.nl/stadsarchief/"
        ),
        ArchivalDomainConfig(
            domain = "hetutrechtsarchief.nl",
            displayName = "Het Utrechts Archief",
            fallbackUrl = "https://hetutrechtsarchief.nl/"
        ),
        ArchivalDomainConfig(
            domain = "stadsarchiefrotterdam.nl",
            displayName = "Stadsarchief Rotterdam",
            fallbackUrl = "https://stadsarchief.rotterdam.nl/"
        ),
        ArchivalDomainConfig(
            domain = "zeeuwsarchief.nl",
            displayName = "Zeeuws Archief",
            fallbackUrl = "https://www.zeeuwsarchief.nl/"
        ),
        ArchivalDomainConfig(
            domain = "brabantserfgoed.nl",
            displayName = "Brabants Erfgoed",
            fallbackUrl = "https://www.brabantserfgoed.nl/"
        ),
        ArchivalDomainConfig(
            domain = "groningerarchieven.nl",
            displayName = "Groninger Archieven",
            fallbackUrl = "https://www.groningerarchieven.nl/"
        ),
        ArchivalDomainConfig(
            domain = "drentsarchief.nl",
            displayName = "Drents Archief",
            fallbackUrl = "https://www.drentsarchief.nl/"
        ),
        ArchivalDomainConfig(
            domain = "geldersarchief.nl",
            displayName = "Gelders Archief",
            fallbackUrl = "https://www.geldersarchief.nl/"
        )
    )

    private fun safeLogW(tag: String, message: String) {
        try {
            Log.w(tag, message)
        } catch (_: Throwable) {
            // Android Log unavailable in plain JVM tests
        }
    }

    private fun safeLogE(tag: String, message: String, throwable: Throwable? = null) {
        try {
            Log.e(tag, message, throwable)
        } catch (_: Throwable) {
            // Android Log unavailable in plain JVM tests
        }
    }

    // Dynamic Central URL mapping registry (Remote Config / Backend simulation)
    private val dynamicUrlOverrides = ConcurrentHashMap<String, String>()

    /**
     * Registers or updates a remote URL mapping override dynamically.
     */
    fun registerRemoteUrlMapping(keyOrUrl: String, resolvedUrl: String) {
        dynamicUrlOverrides[keyOrUrl] = enforceHttps(resolvedUrl)
    }

    /**
     * Enforces HTTPS protocol:
     * - Converts any http:// scheme to https://
     * - Rejects unsafe schemes (javascript:, file:, content:, data:)
     * - Adds https:// if no scheme is specified
     */
    fun enforceHttps(rawUrl: String): String {
        val sanitized = rawUrl
            .replace("\r", "")
            .replace("\n", "")
            .replace("\t", "")
            .trim()
        if (sanitized.isEmpty() || sanitized.contains(' ')) {
            return "https://www.nationaalarchief.nl/"
        }

        val lower = sanitized.lowercase()

        // Block dangerous schemes
        if (lower.startsWith("javascript:") || lower.startsWith("file:") ||
            lower.startsWith("content:") || lower.startsWith("data:") ||
            lower.startsWith("intent:") || lower.startsWith("tel:") ||
            lower.startsWith("mailto:")
        ) {
            safeLogW(TAG, "Blocked unsafe URL scheme: $rawUrl")
            return "https://www.nationaalarchief.nl/"
        }

        val upgraded = when {
            lower.startsWith("https://") -> sanitized
            lower.startsWith("http://") -> "https://" + sanitized.substring(7)
            lower.startsWith("//") -> "https:$sanitized"
            else -> "https://$sanitized"
        }

        val parsed = upgraded.toHttpUrlOrNull()
        return if (parsed != null && parsed.host.contains('.')) {
            upgraded
        } else {
            safeLogW(TAG, "Malformed archive URL rejected: $rawUrl")
            "https://www.nationaalarchief.nl/"
        }
    }

    /**
     * Resolves domain and returns the appropriate institutional fallback URL.
     */
    fun getFallbackUrlFor(url: String): Pair<String, String> {
        val secureUrl = enforceHttps(url)
        try {
            val uri = URI(secureUrl)
            val host = uri.host?.lowercase().orEmpty()

            val matchingConfig = archivalDomains.find { host.endsWith(it.domain) }
            if (matchingConfig != null) {
                return Pair(matchingConfig.fallbackUrl, matchingConfig.displayName)
            }

            // Generic host fallback: https://host/
            if (host.isNotEmpty()) {
                val cleanHost = host.removePrefix("www.")
                return Pair("https://$host/", cleanHost.replaceFirstChar { it.uppercase() })
            }
        } catch (e: Exception) {
            safeLogE(TAG, "Error resolving fallback for URL: $url", e)
        }

        return Pair("https://www.nationaalarchief.nl/", "Nationaal Archief")
    }

    fun getCachedHealthSize(): Int = synchronized(healthCache) { healthCache.size }

    fun clearHealthCache() {
        synchronized(healthCache) { healthCache.clear() }
    }

    /**
     * Performs a fast pre-flight check to validate HTTP status and detect broken/404 links.
     */
    suspend fun validateLinkHealth(rawUrl: String): LinkHealthResult = withContext(Dispatchers.IO) {
        val secureUrl = dynamicUrlOverrides[rawUrl] ?: enforceHttps(rawUrl)

        val now = System.currentTimeMillis()
        val cached = synchronized(healthCache) { healthCache[secureUrl] }
        if (cached != null && (now - cached.first) < CACHE_EXPIRATION_MS) {
            return@withContext cached.second
        }

        val (fallbackUrl, domainName) = getFallbackUrlFor(secureUrl)

        try {
            val code = executeHealthProbe(secureUrl)

            val result = when {
                code in 200..399 -> LinkHealthResult.Healthy(secureUrl, code)
                code == 404 || code == 410 -> LinkHealthResult.NotFound(secureUrl, fallbackUrl, domainName, code)
                code in 500..599 -> LinkHealthResult.ServerError(secureUrl, fallbackUrl, domainName, code)
                else -> LinkHealthResult.Healthy(secureUrl, code)
            }

            synchronized(healthCache) {
                healthCache[secureUrl] = Pair(now, result)
            }
            result
        } catch (e: Exception) {
            safeLogW(TAG, "Link health pre-check failed for: $secureUrl (${e.message})")
            val result = LinkHealthResult.Unreachable(
                requestedUrl = secureUrl,
                fallbackUrl = fallbackUrl,
                domainName = domainName,
                reason = e.localizedMessage ?: "Verbindingsfout of server reageert niet"
            )
            synchronized(healthCache) {
                healthCache[secureUrl] = Pair(now, result)
            }
            result
        }
    }

    private fun executeHealthProbe(secureUrl: String): Int {
        val headRequest = Request.Builder()
            .url(secureUrl)
            .head()
            .header("User-Agent", "ArchiefHub/1.0 (Android; Culture & Heritage Link Validator)")
            .build()

        return try {
            httpClient.newCall(headRequest).execute().use { response ->
                val headCode = response.code
                if (headCode == 405 || headCode == 501) {
                    throw IllegalStateException("HEAD unsupported ($headCode)")
                }
                headCode
            }
        } catch (_: Exception) {
            val getRequest = Request.Builder()
                .url(secureUrl)
                .get()
                .header("User-Agent", "ArchiefHub/1.0 (Android; Culture & Heritage Link Validator)")
                .header("Range", "bytes=0-1024")
                .build()
            httpClient.newCall(getRequest).execute().use { it.code }
        }
    }

    /**
     * Opens a secure Chrome Custom Tab, styled with ArchiefHub branding.
     * Falls back gracefully to standard browser Intent if Custom Tabs is unavailable.
     * Returns true if a browser handler accepted the intent, false otherwise.
     */
    fun openSecureCustomTab(context: Context, rawUrl: String): Boolean {
        val secureUrl = dynamicUrlOverrides[rawUrl] ?: enforceHttps(rawUrl)
        val uri = Uri.parse(secureUrl)

        return try {
            val colorSchemeParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(CUSTOM_TAB_TOOLBAR_COLOR)
                .setNavigationBarColor(CUSTOM_TAB_TOOLBAR_COLOR)
                .build()

            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colorSchemeParams)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(false)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .setStartAnimations(context, android.R.anim.fade_in, android.R.anim.fade_out)
                .setExitAnimations(context, android.R.anim.fade_in, android.R.anim.fade_out)
                .build()

            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabsIntent.launchUrl(context, uri)
            true
        } catch (e: Exception) {
            safeLogE(TAG, "Chrome Custom Tabs failed, falling back to ACTION_VIEW", e)
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                true
            } catch (ex: Exception) {
                safeLogE(TAG, "Unable to launch browser for: $secureUrl", ex)
                false
            }
        }
    }
}
