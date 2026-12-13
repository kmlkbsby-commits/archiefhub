package com.example.domain.pid

import com.example.data.local.PidHealthCacheDao
import com.example.data.local.PidHealthCacheEntity
import com.example.data.remote.api.ArchiefRetrofitFactory
import com.example.data.remote.api.PidProbeApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

object PidSchemeParser {

    private val BLOCKED_SCHEMES = listOf(
        "javascript:", "file:", "content:", "data:", "intent:", "tel:", "mailto:"
    )

    fun parse(rawIdentifier: String, allowLoopbackHttp: Boolean = false): Pair<PidScheme, String?> {
        val cleaned = rawIdentifier
            .replace("\r", "")
            .replace("\n", "")
            .replace("\t", "")
            .trim()
        if (cleaned.isEmpty() || cleaned.contains(' ')) {
            return PidScheme.UNKNOWN to null
        }

        val lower = cleaned.lowercase()
        if (BLOCKED_SCHEMES.any { lower.startsWith(it) }) {
            return PidScheme.UNKNOWN to null
        }

        if (lower.startsWith("ark:/") || lower.startsWith("ark:")) {
            val suffix = if (lower.startsWith("ark:/")) cleaned else "ark:/" + cleaned.substring(4).trimStart('/')
            return PidScheme.ARK to "https://n2t.net/$suffix"
        }

        if (lower.startsWith("hdl:") || lower.startsWith("info:hdl/")) {
            val handlePart = when {
                lower.startsWith("hdl:") -> cleaned.substring(4).trimStart('/')
                else -> cleaned.substring(9).trimStart('/')
            }
            return if (handlePart.isNotBlank()) {
                PidScheme.HANDLE to "https://hdl.handle.net/$handlePart"
            } else {
                PidScheme.HANDLE to null
            }
        }

        if (lower.startsWith("doi:") || Regex("^10\\.\\d{4,9}/\\S+$").matches(cleaned)) {
            val doiPart = if (lower.startsWith("doi:")) cleaned.substring(4).trimStart('/') else cleaned
            return if (doiPart.isNotBlank()) {
                PidScheme.DOI to "https://doi.org/$doiPart"
            } else {
                PidScheme.DOI to null
            }
        }

        val isLoopback = lower.startsWith("http://127.0.0.1") || lower.startsWith("http://localhost")
        val normalizedUrl = when {
            lower.startsWith("https://") -> cleaned
            lower.startsWith("http://") -> if (allowLoopbackHttp && isLoopback) {
                cleaned
            } else {
                "https://" + cleaned.substring(7)
            }
            lower.startsWith("//") -> "https:$cleaned"
            else -> "https://$cleaned"
        }

        val parsed = normalizedUrl.toHttpUrlOrNull()
        if (parsed == null || (!allowLoopbackHttp && !parsed.host.contains('.'))) {
            return PidScheme.UNKNOWN to null
        }

        val scheme = when {
            lower.contains("/ark:/") -> PidScheme.ARK
            parsed.host.equals("hdl.handle.net", ignoreCase = true) -> PidScheme.HANDLE
            parsed.host.equals("doi.org", ignoreCase = true) || parsed.host.equals("dx.doi.org", ignoreCase = true) -> PidScheme.DOI
            else -> PidScheme.HTTP_URI
        }
        return scheme to normalizedUrl
    }
}

/**
 * Verifies Persistent Identifier (ARK, Handle, DOI, HTTP URI) resolution & redirect chains
 * using Retrofit ([PidProbeApiService]) and optional Room persistence ([PidHealthCacheDao]).
 */
@Singleton
class VerifyPidHealthUseCase(
    private val pidProbeApi: PidProbeApiService,
    private val pidHealthCacheDao: PidHealthCacheDao? = null,
    private val allowLoopbackHttp: Boolean = false
) {
    @Inject
    constructor(
        pidProbeApi: PidProbeApiService,
        pidHealthCacheDao: PidHealthCacheDao
    ) : this(
        pidProbeApi = pidProbeApi,
        pidHealthCacheDao = pidHealthCacheDao,
        allowLoopbackHttp = false
    )

    constructor(allowLoopbackHttp: Boolean = false) : this(
        pidProbeApi = ArchiefRetrofitFactory.createPidProbeApi(),
        pidHealthCacheDao = null,
        allowLoopbackHttp = allowLoopbackHttp
    )

    companion object {
        private const val MAX_REDIRECT_HOPS = 5
        private const val MAX_CACHE_ENTRIES = 128
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
    }

    private val cache: MutableMap<String, PidHealthReport> = Collections.synchronizedMap(
        object : LinkedHashMap<String, PidHealthReport>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PidHealthReport>?): Boolean {
                return size > MAX_CACHE_ENTRIES
            }
        }
    )

    fun getCached(rawIdentifier: String): PidHealthReport? {
        val report = synchronized(cache) { cache[rawIdentifier.trim()] } ?: return null
        val age = System.currentTimeMillis() - report.verifiedAtEpochMillis
        return if (age < CACHE_TTL_MS) report else null
    }

    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }

    suspend fun verify(
        rawIdentifier: String,
        forceRefresh: Boolean = false
    ): PidHealthReport = withContext(Dispatchers.IO) {
        val cacheKey = rawIdentifier.trim()
        if (!forceRefresh) {
            getCached(cacheKey)?.let { return@withContext it }
            pidHealthCacheDao?.getByKey(cacheKey)?.let { entity ->
                val age = System.currentTimeMillis() - entity.verifiedAtEpochMillis
                if (age < CACHE_TTL_MS) {
                    val restored = entity.toReport()
                    synchronized(cache) { cache[cacheKey] = restored }
                    return@withContext restored
                }
            }
        }

        val (scheme, normalizedUrl) = PidSchemeParser.parse(cacheKey, allowLoopbackHttp)
        val now = System.currentTimeMillis()
        if (normalizedUrl == null) {
            val report = PidHealthReport(
                rawIdentifier = rawIdentifier,
                normalizedUrl = null,
                scheme = scheme,
                status = PidVerificationStatus.UNKNOWN,
                failureReason = "Ongeldig of niet-oplosbaar PID-formaat",
                verifiedAtEpochMillis = now
            )
            saveToCache(cacheKey, report)
            return@withContext report
        }

        val report = probeWithRedirectChain(
            rawIdentifier = rawIdentifier,
            initialUrl = normalizedUrl,
            scheme = scheme
        )
        saveToCache(cacheKey, report)
        report
    }

    private suspend fun saveToCache(cacheKey: String, report: PidHealthReport) {
        synchronized(cache) { cache[cacheKey] = report }
        pidHealthCacheDao?.upsert(report.toEntity(cacheKey))
    }

    private suspend fun probeWithRedirectChain(
        rawIdentifier: String,
        initialUrl: String,
        scheme: PidScheme
    ): PidHealthReport {
        val hops = mutableListOf<PidRedirectHop>()
        var currentUrl = initialUrl
        val visited = HashSet<String>()

        try {
            for (step in 0..MAX_REDIRECT_HOPS) {
                if (!visited.add(currentUrl)) {
                    return PidHealthReport(
                        rawIdentifier = rawIdentifier,
                        normalizedUrl = initialUrl,
                        scheme = scheme,
                        status = PidVerificationStatus.UNREACHABLE,
                        redirectChain = hops,
                        finalResolvedUrl = currentUrl,
                        failureReason = "Redirect loop detected",
                        verifiedAtEpochMillis = System.currentTimeMillis()
                    )
                }

                val responseResult = executeSingleProbe(currentUrl)
                val code = responseResult.first
                val locationHeader = responseResult.second

                if (code in listOf(301, 302, 303, 307, 308)) {
                    if (locationHeader.isNullOrBlank()) {
                        return PidHealthReport(
                            rawIdentifier = rawIdentifier,
                            normalizedUrl = initialUrl,
                            scheme = scheme,
                            status = PidVerificationStatus.UNREACHABLE,
                            httpStatusCode = code,
                            redirectChain = hops,
                            finalResolvedUrl = currentUrl,
                            failureReason = "HTTP $code redirect missing Location header",
                            verifiedAtEpochMillis = System.currentTimeMillis()
                        )
                    }

                    val resolvedTarget = resolveRedirectTarget(currentUrl, locationHeader)
                    if (resolvedTarget == null) {
                        return PidHealthReport(
                            rawIdentifier = rawIdentifier,
                            normalizedUrl = initialUrl,
                            scheme = scheme,
                            status = PidVerificationStatus.UNREACHABLE,
                            httpStatusCode = code,
                            redirectChain = hops,
                            finalResolvedUrl = currentUrl,
                            failureReason = "Unsafe or malformed redirect target",
                            verifiedAtEpochMillis = System.currentTimeMillis()
                        )
                    }

                    hops.add(PidRedirectHop(fromUrl = currentUrl, toUrl = resolvedTarget, statusCode = code))
                    currentUrl = resolvedTarget
                    continue
                }

                val now = System.currentTimeMillis()
                return when {
                    code in 200..299 -> {
                        val finalStatus = if (hops.isNotEmpty() || currentUrl != initialUrl) {
                            PidVerificationStatus.REDIRECTED
                        } else {
                            PidVerificationStatus.ACTIVE
                        }
                        PidHealthReport(
                            rawIdentifier = rawIdentifier,
                            normalizedUrl = initialUrl,
                            scheme = scheme,
                            status = finalStatus,
                            httpStatusCode = code,
                            redirectChain = hops,
                            finalResolvedUrl = currentUrl,
                            verifiedAtEpochMillis = now
                        )
                    }
                    else -> {
                        PidHealthReport(
                            rawIdentifier = rawIdentifier,
                            normalizedUrl = initialUrl,
                            scheme = scheme,
                            status = PidVerificationStatus.UNREACHABLE,
                            httpStatusCode = code,
                            redirectChain = hops,
                            finalResolvedUrl = currentUrl,
                            failureReason = "HTTP $code",
                            verifiedAtEpochMillis = now
                        )
                    }
                }
            }

            return PidHealthReport(
                rawIdentifier = rawIdentifier,
                normalizedUrl = initialUrl,
                scheme = scheme,
                status = PidVerificationStatus.UNREACHABLE,
                redirectChain = hops,
                finalResolvedUrl = currentUrl,
                failureReason = "Exceeded maximum redirect hops ($MAX_REDIRECT_HOPS)",
                verifiedAtEpochMillis = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            return PidHealthReport(
                rawIdentifier = rawIdentifier,
                normalizedUrl = initialUrl,
                scheme = scheme,
                status = PidVerificationStatus.UNREACHABLE,
                redirectChain = hops,
                finalResolvedUrl = currentUrl,
                failureReason = e.localizedMessage ?: "Network timeout or unreachable host",
                verifiedAtEpochMillis = System.currentTimeMillis()
            )
        }
    }

    private suspend fun executeSingleProbe(url: String): Pair<Int, String?> {
        return try {
            val headResp = pidProbeApi.probeHead(url)
            val code = headResp.code()
            val location = headResp.headers()["Location"]
            headResp.errorBody()?.close()
            if (code == 405 || code == 501 || code == 400) {
                throw IllegalStateException("HEAD not supported ($code)")
            }
            code to location
        } catch (_: Exception) {
            val getResp = pidProbeApi.probeGet(url)
            val code = getResp.code()
            val location = getResp.headers()["Location"]
            getResp.body()?.close()
            getResp.errorBody()?.close()
            code to location
        }
    }

    private fun resolveRedirectTarget(currentUrl: String, locationHeader: String): String? {
        val base: HttpUrl = currentUrl.toHttpUrlOrNull() ?: return null
        val resolved = base.resolve(locationHeader.trim()) ?: return null
        val targetStr = resolved.toString()
        val lower = targetStr.lowercase()
        val isLoopback = lower.startsWith("http://127.0.0.1") || lower.startsWith("http://localhost")
        return when {
            lower.startsWith("https://") -> targetStr
            lower.startsWith("http://") && allowLoopbackHttp && isLoopback -> targetStr
            lower.startsWith("http://") -> "https://" + targetStr.substring(7)
            else -> null
        }
    }

    private fun PidHealthReport.toEntity(cacheKey: String): PidHealthCacheEntity {
        val hopsSerialized = redirectChain.joinToString(";;") { "${it.statusCode}|${it.fromUrl}|${it.toUrl}" }
        return PidHealthCacheEntity(
            cacheKey = cacheKey,
            rawIdentifier = rawIdentifier,
            normalizedUrl = normalizedUrl,
            schemeName = scheme.name,
            statusName = status.name,
            httpStatusCode = httpStatusCode,
            finalResolvedUrl = finalResolvedUrl,
            failureReason = failureReason,
            redirectChainSerialized = hopsSerialized,
            verifiedAtEpochMillis = verifiedAtEpochMillis
        )
    }

    private fun PidHealthCacheEntity.toReport(): PidHealthReport {
        val hops = if (redirectChainSerialized.isBlank()) {
            emptyList()
        } else {
            redirectChainSerialized.split(";;").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 3) {
                    PidRedirectHop(
                        statusCode = parts[0].toIntOrNull() ?: 302,
                        fromUrl = parts[1],
                        toUrl = parts[2]
                    )
                } else null
            }
        }
        return PidHealthReport(
            rawIdentifier = rawIdentifier,
            normalizedUrl = normalizedUrl,
            scheme = runCatching { PidScheme.valueOf(schemeName) }.getOrDefault(PidScheme.UNKNOWN),
            status = runCatching { PidVerificationStatus.valueOf(statusName) }.getOrDefault(PidVerificationStatus.UNKNOWN),
            httpStatusCode = httpStatusCode,
            redirectChain = hops,
            finalResolvedUrl = finalResolvedUrl,
            failureReason = failureReason,
            verifiedAtEpochMillis = verifiedAtEpochMillis
        )
    }
}
