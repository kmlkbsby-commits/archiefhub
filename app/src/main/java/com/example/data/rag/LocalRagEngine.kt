package com.example.data.rag

import com.example.data.local.RagChunkDao
import com.example.data.local.RagChunkEntity
import com.example.data.model.ArchiveRecord
import com.example.data.model.NewsItem
import com.example.domain.rag.ArchivalStandardsCorpus
import com.example.domain.rag.ArchivalTextChunker
import com.example.domain.rag.OfflineVectorEmbedder
import com.example.domain.rag.RagSection
import com.example.domain.rag.RagSourceDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class RetrievedRagChunk(
    val chunkId: String,
    val documentId: String,
    val documentTitle: String,
    val sectionHeading: String,
    val institution: String,
    val sourceUrl: String,
    val content: String,
    val similarityScore: Float
)

/**
 * Local vector-based Retrieval-Augmented Generation (RAG) engine backed by Room SQLite BLOB storage
 * and deterministic pure-Kotlin offline vector embeddings.
 */
@Singleton
class LocalRagEngine @Inject constructor(
    private val ragChunkDao: RagChunkDao?
) {
    constructor() : this(null)

    private val indexMutex = Mutex()
    private val inMemoryChunks = LinkedHashMap<String, RagChunkEntity>()
    private val inMemoryChunkCount = MutableStateFlow(0)

    @Volatile
    private var standardsIndexed = false

    val indexedChunkCountFlow: Flow<Int> =
        ragChunkDao?.observeChunkCount() ?: inMemoryChunkCount

    suspend fun ensureStandardsIndexed() = withContext(Dispatchers.IO) {
        if (standardsIndexed) return@withContext
        indexMutex.withLock {
            if (standardsIndexed) return@withLock
            val existingCount = ragChunkDao?.getChunksCount() ?: inMemoryChunks.size
            if (existingCount >= ArchivalStandardsCorpus.ALL_DOCUMENTS.size) {
                standardsIndexed = true
                return@withLock
            }
            val entities = ArchivalStandardsCorpus.ALL_DOCUMENTS.flatMap { doc ->
                buildEntitiesForDocument(doc)
            }
            persistChunks(entities)
            standardsIndexed = true
        }
    }

    suspend fun indexDocument(doc: RagSourceDocument) = withContext(Dispatchers.IO) {
        val entities = buildEntitiesForDocument(doc)
        if (entities.isEmpty()) return@withContext
        indexMutex.withLock {
            persistChunks(entities)
        }
    }

    suspend fun indexNewsItems(items: List<NewsItem>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val entities = items.flatMap { item ->
            val doc = RagSourceDocument(
                documentId = "news_${item.id}",
                documentTitle = item.title,
                institution = item.sourceName,
                sourceUrl = item.sourceUrl,
                languageCode = item.languageCode,
                sections = listOf(
                    RagSection(
                        heading = "${item.category} (${item.publishedDate})",
                        body = "${item.summary} ${item.fullSummary}".trim()
                    )
                )
            )
            buildEntitiesForDocument(doc)
        }
        if (entities.isNotEmpty()) {
            indexMutex.withLock { persistChunks(entities) }
        }
    }

    suspend fun indexArchiveRecords(records: List<ArchiveRecord>) = withContext(Dispatchers.IO) {
        if (records.isEmpty()) return@withContext
        val entities = records.flatMap { rec ->
            val doc = RagSourceDocument(
                documentId = "rec_${rec.id}",
                documentTitle = rec.title,
                institution = rec.institution,
                sourceUrl = rec.persistentUrl,
                languageCode = "nl",
                sections = listOf(
                    RagSection(
                        heading = "${rec.collectionName} (${rec.datePeriod})",
                        body = "${rec.description} PID: ${rec.pidIdentifier}. Rechten: ${rec.rightsStatement}".trim()
                    )
                )
            )
            buildEntitiesForDocument(doc)
        }
        if (entities.isNotEmpty()) {
            indexMutex.withLock { persistChunks(entities) }
        }
    }

    suspend fun retrieveTopK(
        query: String,
        topK: Int = 4,
        minSimilarity: Float = 0.16f
    ): List<RetrievedRagChunk> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()

        ensureStandardsIndexed()

        val queryVector = OfflineVectorEmbedder.embed(cleanQuery)
        if (OfflineVectorEmbedder.l2Norm(queryVector) <= 1e-6f) {
            return@withContext emptyList()
        }

        val allChunks = if (ragChunkDao != null) {
            ragChunkDao.getAllChunks()
        } else {
            indexMutex.withLock { inMemoryChunks.values.toList() }
        }

        val scored = allChunks.mapNotNull { entity ->
            val chunkVector = OfflineVectorEmbedder.fromByteArray(entity.embeddingBlob)
            val sim = OfflineVectorEmbedder.cosineSimilarity(queryVector, chunkVector)
            if (sim >= minSimilarity) {
                RetrievedRagChunk(
                    chunkId = entity.chunkId,
                    documentId = entity.documentId,
                    documentTitle = entity.documentTitle,
                    sectionHeading = entity.sectionHeading,
                    institution = entity.institution,
                    sourceUrl = entity.sourceUrl,
                    content = entity.content,
                    similarityScore = sim
                )
            } else {
                null
            }
        }.sortedByDescending { it.similarityScore }

        // Cap chunks per document to 2 so top-K stays diverse across standards & live records
        val perDocCounts = mutableMapOf<String, Int>()
        val selected = mutableListOf<RetrievedRagChunk>()
        for (item in scored) {
            val count = perDocCounts[item.documentId] ?: 0
            if (count >= 2) continue
            perDocCounts[item.documentId] = count + 1
            selected.add(item)
            if (selected.size >= topK) break
        }
        selected
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            ragChunkDao?.clearAll()
            inMemoryChunks.clear()
            inMemoryChunkCount.value = 0
            standardsIndexed = false
        }
    }

    private fun buildEntitiesForDocument(doc: RagSourceDocument): List<RagChunkEntity> {
        val now = System.currentTimeMillis()
        return ArchivalTextChunker.chunkDocument(doc).map { chunk ->
            val searchable = "${chunk.documentTitle}. ${chunk.institution}. ${chunk.content}"
            val vector = OfflineVectorEmbedder.embed(searchable)
            RagChunkEntity(
                chunkId = chunk.chunkId,
                documentId = chunk.documentId,
                documentTitle = chunk.documentTitle,
                sectionHeading = chunk.sectionHeading,
                institution = chunk.institution,
                sourceUrl = chunk.sourceUrl,
                languageCode = chunk.languageCode,
                content = chunk.content,
                embeddingBlob = OfflineVectorEmbedder.toByteArray(vector),
                vectorNorm = OfflineVectorEmbedder.l2Norm(vector),
                updatedAtEpochMillis = now
            )
        }
    }

    private suspend fun persistChunks(entities: List<RagChunkEntity>) {
        if (ragChunkDao != null) {
            ragChunkDao.upsertAll(entities)
        } else {
            entities.forEach { inMemoryChunks[it.chunkId] = it }
            inMemoryChunkCount.value = inMemoryChunks.size
        }
    }
}
