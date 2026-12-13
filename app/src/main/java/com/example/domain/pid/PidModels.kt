package com.example.domain.pid

enum class PidScheme {
    ARK,
    HANDLE,
    DOI,
    HTTP_URI,
    UNKNOWN
}

enum class PidVerificationStatus {
    CHECKING,
    ACTIVE,
    REDIRECTED,
    UNREACHABLE,
    UNKNOWN
}

data class PidRedirectHop(
    val fromUrl: String,
    val toUrl: String,
    val statusCode: Int
)

data class PidHealthReport(
    val rawIdentifier: String,
    val normalizedUrl: String?,
    val scheme: PidScheme,
    val status: PidVerificationStatus,
    val httpStatusCode: Int? = null,
    val redirectChain: List<PidRedirectHop> = emptyList(),
    val finalResolvedUrl: String? = null,
    val failureReason: String? = null,
    val verifiedAtEpochMillis: Long = System.currentTimeMillis()
)
