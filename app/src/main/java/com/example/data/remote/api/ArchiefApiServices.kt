package com.example.data.remote.api

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.HEAD
import retrofit2.http.Header
import retrofit2.http.QueryMap
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

/**
 * Retrofit service for live OAI-PMH 2.0 XML harvesting across configurable archival repositories.
 * Returns raw [ResponseBody] so XXE-safe DOM XML parsing handles namespaced Dublin Core, EAD, and EDM payloads.
 */
interface OaiPmhApiService {
    @GET
    suspend fun fetchOaiXml(
        @Url baseUrl: String,
        @QueryMap(encoded = false) params: Map<String, String>,
        @Header("User-Agent") userAgent: String = ArchiefRetrofitFactory.OAI_USER_AGENT,
        @Header("Accept") accept: String = "application/xml, text/xml"
    ): Response<ResponseBody>
}

/**
 * Retrofit service for institutional RSS / Atom news feeds (Rijksoverheid, RCE, KVAN).
 */
interface RssFeedApiService {
    @GET
    suspend fun fetchFeedXml(
        @Url feedUrl: String,
        @Header("User-Agent") userAgent: String = ArchiefRetrofitFactory.RSS_USER_AGENT,
        @Header("Accept") accept: String = "application/rss+xml, application/atom+xml, application/xml, text/xml"
    ): Response<ResponseBody>
}

/**
 * Retrofit service for Persistent Identifier (ARK, Handle, DOI, HTTP URI) health & redirect probing.
 * Must be paired with a non-redirecting [OkHttpClient] to inspect each redirect hop explicitly.
 */
interface PidProbeApiService {
    @HEAD
    suspend fun probeHead(
        @Url url: String,
        @Header("User-Agent") userAgent: String = ArchiefRetrofitFactory.PID_USER_AGENT
    ): Response<Void>

    @GET
    suspend fun probeGet(
        @Url url: String,
        @Header("User-Agent") userAgent: String = ArchiefRetrofitFactory.PID_USER_AGENT,
        @Header("Range") range: String = "bytes=0-1024"
    ): Response<ResponseBody>
}

object ArchiefRetrofitFactory {
    const val OAI_USER_AGENT = "ArchiefHub/1.0 (Android; OAI-PMH 2.0 Harvester)"
    const val RSS_USER_AGENT = "ArchiefHub/1.0 (Android; Culture & Archives)"
    const val PID_USER_AGENT = "ArchiefHub/1.0 (Android; PID Health Verifier)"

    private const val PLACEHOLDER_BASE_URL = "https://www.nationaalarchief.nl/"

    fun createStandardOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(22, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun createPidProbeOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(5500, TimeUnit.MILLISECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun createRetrofit(client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(PLACEHOLDER_BASE_URL)
            .client(client)
            .build()
    }

    fun createOaiPmhApi(client: OkHttpClient = createStandardOkHttpClient()): OaiPmhApiService {
        return createRetrofit(client).create(OaiPmhApiService::class.java)
    }

    fun createRssFeedApi(client: OkHttpClient = createStandardOkHttpClient()): RssFeedApiService {
        return createRetrofit(client).create(RssFeedApiService::class.java)
    }

    fun createPidProbeApi(client: OkHttpClient = createPidProbeOkHttpClient()): PidProbeApiService {
        return createRetrofit(client).create(PidProbeApiService::class.java)
    }
}
