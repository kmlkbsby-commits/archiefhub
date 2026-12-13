package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ArchiefDatabase
import com.example.data.rag.LocalRagEngine
import com.example.data.remote.api.OaiPmhApiService
import com.example.data.remote.api.PidProbeApiService
import com.example.data.remote.api.RssFeedApiService
import com.example.data.remote.oai.OaiPmhClient
import com.example.data.repository.ArchiefRepository
import com.example.domain.oai.OaiEndpointConfig
import com.example.domain.pid.PidVerificationStatus
import com.example.domain.pid.VerifyPidHealthUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArchiefRoomSwrPersistenceTest {

    private lateinit var db: ArchiefDatabase

    @Before
    fun setupDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ArchiefDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun roomSsotNewsSwrCachesLiveFeedsPreservesOnOfflineErrorAndRespectsTtl() = runBlocking {
        var shouldFail = false
        val networkCalls = AtomicInteger(0)

        val mockRssApi = object : RssFeedApiService {
            override suspend fun fetchFeedXml(
                feedUrl: String,
                userAgent: String,
                accept: String
            ): Response<ResponseBody> {
                networkCalls.incrementAndGet()
                if (shouldFail) throw IOException("Simulated offline state")
                val xml = if (feedUrl.contains("kvan.nl")) {
                    """
                        <?xml version="1.0" encoding="UTF-8"?>
                        <rss version="2.0">
                          <channel>
                            <item>
                              <title>KVAN Live Nieuwsbericht over MDTO en E-Depot</title>
                              <link>https://www.kvan.nl/nieuws/live-mdto-test</link>
                              <description>Actuele richtlijnen voor archiefinstellingen.</description>
                              <pubDate>Tue, 01 Dec 2026 10:00:00 +0100</pubDate>
                            </item>
                          </channel>
                        </rss>
                    """.trimIndent()
                } else {
                    throw IOException("Skip secondary feed in test")
                }
                return Response.success(xml.toResponseBody("application/xml".toMediaType()))
            }
        }

        val ragEngine = LocalRagEngine(db.ragChunkDao())
        val repo = ArchiefRepository(
            database = db,
            firestoreRepository = null,
            oaiPmhClient = OaiPmhClient(),
            pidVerifier = VerifyPidHealthUseCase(allowLoopbackHttp = false),
            rssFeedApi = mockRssApi,
            localRagEngine = ragEngine
        )

        val initialNews = repo.newsItems.first()
        assertTrue(initialNews.isNotEmpty())
        val initialCount = db.newsDao().getCachedCount()
        assertEquals(initialNews.size, initialCount)

        val syncSuccess = repo.syncLatestArchiveData(force = false)
        assertTrue(syncSuccess)
        val afterSyncNews = repo.newsItems.first()
        assertTrue(afterSyncNews.any { it.title.contains("Live Nieuwsbericht over MDTO") })
        assertTrue(afterSyncNews.size > initialCount)

        val freshMeta = db.syncMetadataDao().getByKey(ArchiefRepository.NEWS_SYNC_KEY)
        assertNotNull(freshMeta)
        assertEquals("FRESH", freshMeta?.status)
        assertTrue(db.ragChunkDao().getChunksCount() > 0)

        val callsBeforeSwrCheck = networkCalls.get()
        val skippedSync = repo.syncLatestArchiveData(force = false)
        assertTrue(skippedSync)
        assertEquals(callsBeforeSwrCheck, networkCalls.get())

        shouldFail = true
        val offlineResult = repo.syncLatestArchiveData(force = true)
        assertFalse(offlineResult)

        val preservedNews = repo.newsItems.first()
        assertEquals(afterSyncNews.size, preservedNews.size)
        assertTrue(preservedNews.any { it.title.contains("Live Nieuwsbericht over MDTO") })

        val errorMeta = db.syncMetadataDao().getByKey(ArchiefRepository.NEWS_SYNC_KEY)
        assertEquals("ERROR", errorMeta?.status)
        assertNotNull(errorMeta?.lastError)
    }

    @Test
    fun roomOaiPmhCachePersistsPagesAndPreservesCachedRecordsOnNetworkFailure() = runBlocking {
        var failOai = false
        val mockOaiApi = object : OaiPmhApiService {
            override suspend fun fetchOaiXml(
                baseUrl: String,
                params: Map<String, String>,
                userAgent: String,
                accept: String
            ): Response<ResponseBody> {
                if (failOai) throw IOException("OAI endpoint offline")
                val xml = if (params["resumptionToken"] == "next_2") {
                    """
                        <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                          <ListRecords>
                            <record>
                              <header><identifier>oai:na:r2</identifier><datestamp>2026-12-01</datestamp></header>
                              <metadata>
                                <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                                  <dc:title>OAI Pagina 2 Archief</dc:title>
                                  <dc:identifier>hdl:21.12102/r2</dc:identifier>
                                </oai_dc:dc>
                              </metadata>
                            </record>
                          </ListRecords>
                        </OAI-PMH>
                    """.trimIndent()
                } else {
                    """
                        <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                          <ListRecords>
                            <record>
                              <header><identifier>oai:na:r1</identifier><datestamp>2026-12-01</datestamp></header>
                              <metadata>
                                <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                                  <dc:title>OAI Pagina 1 Archief</dc:title>
                                  <dc:identifier>ark:/60537/r1</dc:identifier>
                                </oai_dc:dc>
                              </metadata>
                            </record>
                            <resumptionToken completeListSize="2" cursor="0">next_2</resumptionToken>
                          </ListRecords>
                        </OAI-PMH>
                    """.trimIndent()
                }
                return Response.success(xml.toResponseBody("application/xml".toMediaType()))
            }
        }

        val repo = ArchiefRepository(
            database = db,
            firestoreRepository = null,
            oaiPmhClient = OaiPmhClient(mockOaiApi, allowLoopbackHttp = false),
            pidVerifier = VerifyPidHealthUseCase(),
            rssFeedApi = object : RssFeedApiService {
                override suspend fun fetchFeedXml(
                    feedUrl: String,
                    userAgent: String,
                    accept: String
                ): Response<ResponseBody> = throw IOException("unused")
            },
            localRagEngine = LocalRagEngine(db.ragChunkDao())
        )

        val endpoint = OaiEndpointConfig.OFFICIAL_ENDPOINTS.first()
        val p1 = repo.harvestOaiRecords(endpoint, metadataPrefix = "oai_dc").getOrThrow()
        assertEquals(1, p1.records.size)
        assertTrue(repo.isOaiCacheFresh(endpoint.id, "oai_dc"))

        val p2 = repo.harvestOaiRecords(
            endpoint = endpoint,
            metadataPrefix = "oai_dc",
            resumptionToken = p1.resumptionToken?.token
        ).getOrThrow()
        assertEquals(1, p2.records.size)

        val cachedBoth = repo.observeCachedOaiRecords(endpoint.id, "oai_dc").first()
        assertEquals(2, cachedBoth.size)

        failOai = true
        val failedRefresh = repo.harvestOaiRecords(endpoint, metadataPrefix = "oai_dc")
        assertTrue(failedRefresh.isFailure)
        val preserved = repo.getCachedOaiRecordsOnce(endpoint.id, "oai_dc")
        assertEquals(2, preserved.size)

        val oaiMeta = db.syncMetadataDao().getByKey(repo.oaiSyncKey(endpoint.id, "oai_dc", null))
        assertEquals("ERROR", oaiMeta?.status)
    }

    @Test
    fun pidHealthCachePersistsInRoomAcrossUseCaseInstancesAndRagStoresVectorsInSqlite() = runBlocking {
        val networkCalls = AtomicInteger(0)
        val mockPidApi = object : PidProbeApiService {
            override suspend fun probeHead(url: String, userAgent: String): Response<Void> {
                networkCalls.incrementAndGet()
                return Response.success(null)
            }

            override suspend fun probeGet(
                url: String,
                userAgent: String,
                range: String
            ): Response<ResponseBody> {
                networkCalls.incrementAndGet()
                return Response.success("OK".toResponseBody("text/plain".toMediaType()))
            }
        }

        val firstInstance = VerifyPidHealthUseCase(mockPidApi, db.pidHealthCacheDao())
        val firstReport = firstInstance.verify("ark:/60537/roomCacheTest")
        assertEquals(PidVerificationStatus.ACTIVE, firstReport.status)
        assertEquals(1, networkCalls.get())

        val secondInstance = VerifyPidHealthUseCase(mockPidApi, db.pidHealthCacheDao())
        val cachedReport = secondInstance.verify("ark:/60537/roomCacheTest", forceRefresh = false)
        assertEquals(PidVerificationStatus.ACTIVE, cachedReport.status)
        assertEquals(1, networkCalls.get())

        val rag = LocalRagEngine(db.ragChunkDao())
        rag.ensureStandardsIndexed()
        assertTrue(db.ragChunkDao().getChunksCount() >= 8)

        val freshRagInstance = LocalRagEngine(db.ragChunkDao())
        val results = freshRagInstance.retrieveTopK("Wat zijn de bepalingen van AVG artikel 89?", topK = 3)
        assertTrue(results.isNotEmpty())
        assertTrue(results.any { it.content.contains("AVG", ignoreCase = true) || it.documentTitle.contains("AVG") })
    }
}
