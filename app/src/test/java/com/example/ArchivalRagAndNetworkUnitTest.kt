package com.example

import com.example.data.model.ArchiveRecord
import com.example.data.model.NewsItem
import com.example.data.rag.LocalRagEngine
import com.example.data.remote.api.OaiPmhApiService
import com.example.data.remote.api.PidProbeApiService
import com.example.data.remote.oai.OaiPmhClient
import com.example.data.repository.AiAssistantRepository
import com.example.domain.oai.OaiPmhException
import com.example.domain.pid.PidVerificationStatus
import com.example.domain.pid.VerifyPidHealthUseCase
import com.example.domain.rag.ArchivalStandardsCorpus
import com.example.domain.rag.ArchivalTextChunker
import com.example.domain.rag.OfflineVectorEmbedder
import com.example.domain.rag.RagSection
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

class ArchivalRagAndNetworkUnitTest {

    @Test
    fun offlineVectorEmbedderProducesNormalizedVectorsAndAccurateSemanticSimilarity() {
        val v1 = OfflineVectorEmbedder.embed("OAIS ISO 14721 SIP AIP DIP fixity e-depot")
        val v2 = OfflineVectorEmbedder.embed("OAIS referentiemodel digitale duurzaamheid AIP pakket")
        val v3 = OfflineVectorEmbedder.embed("Nederlandse Archiefwet 1995 overbrengingstermijn 10 jaar")

        assertEquals(OfflineVectorEmbedder.VECTOR_DIM, v1.size)

        val norm1 = OfflineVectorEmbedder.l2Norm(v1)
        assertTrue("Vector must be L2 normalized (norm=$norm1)", norm1 in 0.99f..1.01f)

        val simOais = OfflineVectorEmbedder.cosineSimilarity(v1, v2)
        val simDifferent = OfflineVectorEmbedder.cosineSimilarity(v1, v3)
        assertTrue(
            "OAIS query should be closer to OAIS document ($simOais) than Archiefwet ($simDifferent)",
            simOais > simDifferent
        )

        val blob = OfflineVectorEmbedder.toByteArray(v1)
        assertEquals(OfflineVectorEmbedder.VECTOR_DIM * 4, blob.size)
        val restored = OfflineVectorEmbedder.fromByteArray(blob)
        assertEquals(v1.size, restored.size)
        for (i in v1.indices) {
            assertEquals(v1[i], restored[i], 1e-6f)
        }
    }

    @Test
    fun archivalTextChunkerSplitsWithOverlapAndPreservesHeadings() {
        val doc = ArchivalStandardsCorpus.ALL_DOCUMENTS.first()
        val longBody = (1..8).joinToString(" ") { idx ->
            "Sentence $idx describes OAIS ISO 14721 preservation planning, SIP submission packages, AIP archival storage, and SHA-256 fixity audits across institutional repositories."
        }
        val customDoc = doc.copy(
            sections = listOf(RagSection(heading = "OAIS Pakketten", body = longBody))
        )
        val chunks = ArchivalTextChunker.chunkDocument(
            doc = customDoc,
            maxChunkChars = 240,
            overlapChars = 60
        )
        assertTrue("Expected multiple overlapping chunks, got ${chunks.size}", chunks.size >= 3)
        assertTrue(chunks.all { it.documentId == customDoc.documentId && it.sectionHeading == "OAIS Pakketten" })
        assertTrue(chunks.all { it.chunkId.startsWith("${customDoc.documentId}_c") })
    }

    @Test
    fun localRagEngineRetrievesDomainSpecificChunksAndLiveRecordsAndEnforcesRefuseOrCite() = runBlocking {
        val engine = LocalRagEngine(ragChunkDao = null)
        engine.ensureStandardsIndexed()
        val indexedCount = engine.indexedChunkCountFlow.first()
        assertTrue("Standards corpus should produce multiple chunks", indexedCount >= ArchivalStandardsCorpus.ALL_DOCUMENTS.size)

        val liveNews = NewsItem(
            id = "live_news_htr",
            title = "Nationaal Archief lanceert Loghi HTR dataset voor notariële akten",
            summary = "Open HTR dataset beschikbaar met volledige provenance.",
            fullSummary = "Het Nationaal Archief deelt HTR-transcripties en scanverwijzingen voor historisch onderzoek.",
            sourceName = "Nationaal Archief",
            sourceUrl = "https://www.nationaalarchief.nl/htr-loghi",
            publishedDate = "2026-12-01",
            countryCode = "NL",
            languageCode = "nl",
            category = "AI & OCR/HTR",
            rights = "CC0",
            verificationDate = "2026-12-01"
        )
        val liveRecord = ArchiveRecord(
            id = "oai_voc_123",
            title = "Generale Missiven VOC Gouverneur-Generaal",
            institution = "Nationaal Archief",
            persistentUrl = "https://n2t.net/ark:/60537/voc123",
            datePeriod = "1610-1795",
            collectionName = "1.04.02 VOC",
            description = "Brieven en papieren overgekomen uit Indië naar de Heren XVII.",
            rightsStatement = "CC0 1.0",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "OAI-PMH",
            pidIdentifier = "ark:/60537/voc123"
        )
        engine.indexNewsItems(listOf(liveNews))
        engine.indexArchiveRecords(listOf(liveRecord))

        val oaisHits = engine.retrieveTopK("Wat betekent SIP, AIP en DIP in OAIS ISO 14721?", topK = 3)
        assertTrue(oaisHits.isNotEmpty())
        assertTrue(
            "Top RAG hit should reference OAIS/DPC",
            oaisHits.any { it.documentId.contains("oais") || it.sourceUrl.contains("dpconline.org") }
        )

        val mdtoHits = engine.retrieveTopK("Welke metadatastandaard gebruikt MDTO voor overheidsinformatie?", topK = 3)
        assertTrue(mdtoHits.isNotEmpty())
        assertTrue(
            "Top RAG hit should reference MDTO",
            mdtoHits.any { it.documentId.contains("mdto") || it.content.contains("MDTO") }
        )

        val repo = AiAssistantRepository(database = null, localRagEngine = engine)
        val grounding = repo.buildGroundingWithRag(
            question = "Hoe werkt MDTO?",
            news = listOf(liveNews),
            dossiers = emptyList(),
            records = listOf(liveRecord),
            ragChunks = mdtoHits
        )
        assertTrue(grounding.any { it.date.startsWith("RAG ") })

        val evaluatedCited = repo.evaluateRefuseOrCite(
            question = "Wat regelt MDTO?",
            rawAnswer = "MDTO legt metagegevens voor duurzame toegankelijkheid gestandaardiseerd vast [SOURCE: https://www.nationaalarchief.nl/].",
            standardRefusalMessage = "Geen bewijs gevonden.",
            groundingSources = grounding
        )
        assertFalse(evaluatedCited.isRefused)
        assertTrue(evaluatedCited.citations.isNotEmpty())

        val evaluatedRefused = repo.evaluateRefuseOrCite(
            question = "Wat was het weer op Mars gisteren?",
            rawAnswer = "Geen idee.",
            standardRefusalMessage = "Geen geverifieerde archiefbronnen beschikbaar.",
            groundingSources = emptyList()
        )
        assertTrue(evaluatedRefused.isRefused)
        assertTrue(evaluatedRefused.citations.isEmpty())
        assertTrue(evaluatedRefused.redirectInstitutions.isNotEmpty())
    }

    @Test
    fun retrofitOaiPmhServiceMockHandlesPaginationResumptionAndErrors() = runBlocking {
        val calls = mutableListOf<Map<String, String>>()
        val mockApi = object : OaiPmhApiService {
            override suspend fun fetchOaiXml(
                baseUrl: String,
                params: Map<String, String>,
                userAgent: String,
                accept: String
            ): Response<ResponseBody> {
                calls.add(params)
                val xml = when {
                    params["verb"] == "ListRecords" && params["resumptionToken"] == "cursor_2" -> """
                        <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                          <ListRecords>
                            <record>
                              <header><identifier>oai:test:p2</identifier><datestamp>2026-12-01</datestamp></header>
                              <metadata>
                                <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                                  <dc:title>Pagina 2 Archiefstuk</dc:title>
                                  <dc:identifier>hdl:21.12102/p2</dc:identifier>
                                </oai_dc:dc>
                              </metadata>
                            </record>
                          </ListRecords>
                        </OAI-PMH>
                    """.trimIndent()
                    params["verb"] == "ListRecords" && params["set"] == "nonexistent" -> """
                        <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                          <error code="noRecordsMatch">No matching records</error>
                        </OAI-PMH>
                    """.trimIndent()
                    else -> """
                        <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                          <ListRecords>
                            <record>
                              <header><identifier>oai:test:p1</identifier><datestamp>2026-12-01</datestamp></header>
                              <metadata>
                                <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                                  <dc:title>Pagina 1 Archiefstuk</dc:title>
                                  <dc:identifier>ark:/60537/p1</dc:identifier>
                                </oai_dc:dc>
                              </metadata>
                            </record>
                            <resumptionToken completeListSize="2" cursor="0">cursor_2</resumptionToken>
                          </ListRecords>
                        </OAI-PMH>
                    """.trimIndent()
                }
                return Response.success(xml.toResponseBody("application/xml".toMediaType()))
            }
        }

        val client = OaiPmhClient(apiService = mockApi, allowLoopbackHttp = false)
        val p1 = client.listRecords("https://service.archief.nl/oai", metadataPrefix = "oai_dc").getOrThrow()
        assertEquals(1, p1.records.size)
        assertEquals("cursor_2", p1.resumptionToken?.token)
        assertEquals("https://n2t.net/ark:/60537/p1", p1.records.first().persistentUrl)

        val p2 = client.listRecords(
            "https://service.archief.nl/oai",
            resumptionToken = p1.resumptionToken?.token
        ).getOrThrow()
        assertEquals(1, p2.records.size)
        assertEquals(null, p2.resumptionToken)
        assertEquals("https://hdl.handle.net/21.12102/p2", p2.records.first().persistentUrl)
        assertFalse("resumptionToken request must not resend metadataPrefix", calls[1].containsKey("metadataPrefix"))

        val err = client.listRecords("https://service.archief.nl/oai", setSpec = "nonexistent")
        assertTrue(err.isFailure)
        assertEquals("noRecordsMatch", (err.exceptionOrNull() as OaiPmhException).errorCode)
    }

    @Test
    fun retrofitPidProbeHandlesHeadFallbackToGetAndRedirectLoopProtection() = runBlocking {
        val headCalls = AtomicInteger(0)
        val getCalls = AtomicInteger(0)

        val mockPidApi = object : PidProbeApiService {
            override suspend fun probeHead(url: String, userAgent: String): Response<Void> {
                headCalls.incrementAndGet()
                return when {
                    url.endsWith("/no-head") -> Response.error(405, "".toResponseBody("text/plain".toMediaType()))
                    else -> Response.error(404, "".toResponseBody("text/plain".toMediaType()))
                }
            }

            override suspend fun probeGet(
                url: String,
                userAgent: String,
                range: String
            ): Response<ResponseBody> {
                getCalls.incrementAndGet()
                return when {
                    url.endsWith("/no-head") -> Response.success("OK".toResponseBody("text/plain".toMediaType()))
                    else -> Response.error(503, "".toResponseBody("text/plain".toMediaType()))
                }
            }
        }

        val useCase = VerifyPidHealthUseCase(pidProbeApi = mockPidApi, pidHealthCacheDao = null)
        val fallbackReport = useCase.verify("https://example.org/no-head")
        assertEquals(PidVerificationStatus.ACTIVE, fallbackReport.status)
        assertEquals(1, headCalls.get())
        assertEquals(1, getCalls.get())

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        server.createContext("/loop1") { ex ->
            ex.responseHeaders.add("Location", "http://127.0.0.1:$port/loop2")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.createContext("/loop2") { ex ->
            ex.responseHeaders.add("Location", "http://127.0.0.1:$port/loop1")
            ex.sendResponseHeaders(302, -1)
            ex.close()
        }
        server.start()
        try {
            val loopUseCase = VerifyPidHealthUseCase(allowLoopbackHttp = true)
            val loopReport = loopUseCase.verify("http://127.0.0.1:$port/loop1")
            assertEquals(PidVerificationStatus.UNREACHABLE, loopReport.status)
            assertTrue(loopReport.failureReason.orEmpty().contains("Redirect loop", ignoreCase = true))
        } finally {
            server.stop(0)
        }
    }
}
