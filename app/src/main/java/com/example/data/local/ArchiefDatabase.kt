package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_items")
data class SavedItemEntity(
    @PrimaryKey val id: String,
    val itemType: String, // NEWS, DOSSIER, EVENT, RECORD, VACANCY
    val title: String,
    val summary: String,
    val content: String,
    val sourceName: String,
    val sourceUrl: String,
    val dateDisplay: String,
    val category: String,
    val country: String,
    val rights: String,
    val savedTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_news")
data class NewsItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val fullSummary: String,
    val sourceName: String,
    val sourceUrl: String,
    val publishedDate: String,
    val countryCode: String,
    val languageCode: String,
    val category: String,
    val rights: String,
    val verificationDate: String,
    val readTimeMinutes: Int = 3,
    val publishedEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_oai_records")
data class CachedOaiRecordEntity(
    @PrimaryKey val id: String,
    val endpointId: String,
    val metadataPrefix: String,
    val setSpec: String = "",
    val title: String,
    val institution: String,
    val persistentUrl: String,
    val datePeriod: String,
    val collectionName: String,
    val description: String,
    val rightsStatement: String,
    val rightsUrl: String,
    val catalogType: String,
    val pidIdentifier: String,
    val oaiIdentifier: String? = null,
    val sourceEndpointName: String? = null,
    val orderIndex: Int = 0,
    val cachedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val syncKey: String,
    val lastSyncedAtEpochMillis: Long = 0L,
    val ttlMillis: Long = 15 * 60 * 1000L,
    val status: String = "IDLE", // IDLE, SYNCING, FRESH, STALE, ERROR
    val lastError: String? = null,
    val itemCount: Int = 0
)

@Entity(tableName = "pid_health_cache")
data class PidHealthCacheEntity(
    @PrimaryKey val cacheKey: String,
    val rawIdentifier: String,
    val normalizedUrl: String?,
    val schemeName: String,
    val statusName: String,
    val httpStatusCode: Int? = null,
    val finalResolvedUrl: String? = null,
    val failureReason: String? = null,
    val redirectChainSerialized: String = "",
    val verifiedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "rag_document_chunks")
data class RagChunkEntity(
    @PrimaryKey val chunkId: String,
    val documentId: String,
    val documentTitle: String,
    val sectionHeading: String,
    val institution: String,
    val sourceUrl: String,
    val languageCode: String,
    val content: String,
    val embeddingBlob: ByteArray,
    val vectorNorm: Float,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RagChunkEntity) return false
        return chunkId == other.chunkId &&
            documentId == other.documentId &&
            documentTitle == other.documentTitle &&
            sectionHeading == other.sectionHeading &&
            institution == other.institution &&
            sourceUrl == other.sourceUrl &&
            languageCode == other.languageCode &&
            content == other.content &&
            embeddingBlob.contentEquals(other.embeddingBlob) &&
            vectorNorm == other.vectorNorm &&
            updatedAtEpochMillis == other.updatedAtEpochMillis
    }

    override fun hashCode(): Int {
        var result = chunkId.hashCode()
        result = 31 * result + documentId.hashCode()
        result = 31 * result + documentTitle.hashCode()
        result = 31 * result + sectionHeading.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + embeddingBlob.contentHashCode()
        return result
    }
}

@Entity(tableName = "blocked_users")
data class BlockedUserEntity(
    @PrimaryKey val userId: String,
    val userName: String,
    val blockedTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "content_reports")
data class ContentReportEntity(
    @PrimaryKey val id: String,
    val targetContentId: String,
    val targetContentType: String,
    val reason: String,
    val details: String,
    val reportedTimestamp: Long = System.currentTimeMillis(),
    val status: String = "PENDING_MODERATION"
)

@Entity(tableName = "forum_topics")
data class ForumTopicEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val title: String,
    val content: String,
    val authorName: String,
    val authorInstitution: String,
    val authorId: String,
    val timestamp: String,
    val repliesCount: Int = 0,
    val likesCount: Int = 0,
    val isPinned: Boolean = false,
    val linkedFaqRefsRaw: String = "",
    val createdAtEpoch: Long = System.currentTimeMillis()
)

@Entity(tableName = "forum_replies")
data class ForumReplyEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val content: String,
    val authorName: String,
    val authorInstitution: String,
    val authorId: String,
    val timestamp: String,
    val createdAtEpoch: Long = System.currentTimeMillis()
)

@Entity(tableName = "assistant_messages")
data class AssistantMessageEntity(
    @PrimaryKey val id: String,
    val isUser: Boolean,
    val text: String,
    val citationsRaw: String = "",
    val rating: String = "NONE",
    val isUncertain: Boolean = false,
    val redirectInstitutionsRaw: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_oai_endpoints")
data class CustomOaiEndpointEntity(
    @PrimaryKey val id: String,
    val name: String,
    val baseUrl: String,
    val defaultMetadataPrefix: String = "oai_dc",
    val repositoryName: String = name,
    val earliestDatestamp: String? = null,
    val adminEmail: String? = null,
    val addedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "event_logs")
data class EventLogEntity(
    @PrimaryKey val eventId: String,
    val eventTitle: String,
    val organizer: String = "",
    val eventDateEpochMillis: Long = 0L,
    val notes: String = "",
    val keyTakeaways: String = "",
    val actionItems: String = "",
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "recently_viewed")
data class RecentlyViewedEntity(
    @PrimaryKey val id: String,
    val itemType: String,
    val title: String,
    val sourceName: String,
    val viewedTimestamp: Long = System.currentTimeMillis()
)

@Dao
interface SavedItemDao {
    @Query("SELECT * FROM saved_items ORDER BY savedTimestamp DESC")
    fun getAllSavedItems(): Flow<List<SavedItemEntity>>

    @Query("SELECT * FROM saved_items ORDER BY savedTimestamp DESC")
    suspend fun getAllSavedItemsOnce(): List<SavedItemEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_items WHERE id = :id)")
    fun isItemSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveItem(item: SavedItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(items: List<SavedItemEntity>)

    @Query("DELETE FROM saved_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("DELETE FROM saved_items")
    suspend fun clearAll()
}

@Dao
interface NewsDao {
    @Query("SELECT * FROM cached_news ORDER BY publishedEpochMillis DESC")
    fun getAllCachedNews(): Flow<List<NewsItemEntity>>

    @Query("SELECT COUNT(*) FROM cached_news")
    suspend fun getCachedCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NewsItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeedIfAbsent(items: List<NewsItemEntity>)

    @Query("DELETE FROM cached_news")
    suspend fun clearAll()
}

@Dao
interface CachedOaiRecordDao {
    @Query(
        "SELECT * FROM cached_oai_records " +
            "WHERE endpointId = :endpointId AND metadataPrefix = :metadataPrefix AND setSpec = :setSpec " +
            "ORDER BY orderIndex ASC"
    )
    fun observeRecords(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String
    ): Flow<List<CachedOaiRecordEntity>>

    @Query(
        "SELECT * FROM cached_oai_records " +
            "WHERE endpointId = :endpointId AND metadataPrefix = :metadataPrefix AND setSpec = :setSpec " +
            "ORDER BY orderIndex ASC"
    )
    suspend fun getRecordsOnce(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String
    ): List<CachedOaiRecordEntity>

    @Query("SELECT * FROM cached_oai_records ORDER BY cachedAtEpochMillis DESC")
    fun observeAllCachedOaiRecords(): Flow<List<CachedOaiRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<CachedOaiRecordEntity>)

    @Query(
        "DELETE FROM cached_oai_records " +
            "WHERE endpointId = :endpointId AND metadataPrefix = :metadataPrefix AND setSpec = :setSpec"
    )
    suspend fun deleteForQuery(endpointId: String, metadataPrefix: String, setSpec: String)

    @Transaction
    suspend fun replaceForQuery(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String,
        records: List<CachedOaiRecordEntity>
    ) {
        deleteForQuery(endpointId, metadataPrefix, setSpec)
        if (records.isNotEmpty()) {
            upsertAll(records)
        }
    }

    @Query("DELETE FROM cached_oai_records")
    suspend fun clearAll()
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata WHERE syncKey = :syncKey LIMIT 1")
    fun observeByKey(syncKey: String): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata")
    fun observeAll(): Flow<List<SyncMetadataEntity>>

    @Query("SELECT * FROM sync_metadata WHERE syncKey = :syncKey LIMIT 1")
    suspend fun getByKey(syncKey: String): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SyncMetadataEntity)

    @Query("DELETE FROM sync_metadata")
    suspend fun clearAll()
}

@Dao
interface PidHealthCacheDao {
    @Query("SELECT * FROM pid_health_cache ORDER BY verifiedAtEpochMillis DESC")
    fun observeAll(): Flow<List<PidHealthCacheEntity>>

    @Query("SELECT * FROM pid_health_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): PidHealthCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PidHealthCacheEntity)

    @Query("DELETE FROM pid_health_cache")
    suspend fun clearAll()
}

@Dao
interface RagChunkDao {
    @Query("SELECT * FROM rag_document_chunks ORDER BY documentId, chunkId")
    suspend fun getAllChunks(): List<RagChunkEntity>

    @Query("SELECT COUNT(*) FROM rag_document_chunks")
    suspend fun getChunksCount(): Int

    @Query("SELECT COUNT(*) FROM rag_document_chunks")
    fun observeChunkCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chunks: List<RagChunkEntity>)

    @Query("DELETE FROM rag_document_chunks WHERE documentId = :documentId")
    suspend fun deleteByDocumentId(documentId: String)

    @Query("DELETE FROM rag_document_chunks")
    suspend fun clearAll()
}

@Dao
interface ModerationDao {
    @Query("SELECT userId FROM blocked_users")
    fun getBlockedUserIds(): Flow<List<String>>

    @Query("SELECT * FROM blocked_users ORDER BY blockedTimestamp DESC")
    fun getAllBlockedUsers(): Flow<List<BlockedUserEntity>>

    @Query("SELECT * FROM blocked_users ORDER BY blockedTimestamp DESC")
    suspend fun getAllBlockedUsersOnce(): List<BlockedUserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockUser(user: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE userId = :userId")
    suspend fun unblockUser(userId: String)

    @Query("DELETE FROM blocked_users")
    suspend fun clearBlockedUsers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ContentReportEntity)

    @Query("SELECT * FROM content_reports ORDER BY reportedTimestamp DESC")
    fun getAllReports(): Flow<List<ContentReportEntity>>

    @Query("SELECT * FROM content_reports ORDER BY reportedTimestamp DESC")
    suspend fun getAllReportsOnce(): List<ContentReportEntity>

    @Query("UPDATE content_reports SET status = :status WHERE id = :id OR targetContentId = :id")
    suspend fun updateReportStatus(id: String, status: String)

    @Query("DELETE FROM content_reports")
    suspend fun clearReports()
}

@Dao
interface ForumDao {
    @Query("SELECT * FROM forum_topics ORDER BY isPinned DESC, createdAtEpoch DESC")
    fun getAllTopics(): Flow<List<ForumTopicEntity>>

    @Query("SELECT * FROM forum_topics WHERE authorId = :authorId ORDER BY createdAtEpoch DESC")
    suspend fun getTopicsByAuthorOnce(authorId: String): List<ForumTopicEntity>

    @Query("SELECT COUNT(*) FROM forum_topics")
    suspend fun getTopicsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: ForumTopicEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopics(topics: List<ForumTopicEntity>)

    @Query("DELETE FROM forum_topics WHERE id = :id")
    suspend fun deleteTopicById(id: String)

    @Query("DELETE FROM forum_topics WHERE authorId = :authorId")
    suspend fun deleteTopicsByAuthor(authorId: String)

    @Query("DELETE FROM forum_topics")
    suspend fun clearAllTopics()

    @Query("SELECT * FROM forum_replies WHERE topicId = :topicId ORDER BY createdAtEpoch ASC")
    fun getRepliesForTopic(topicId: String): Flow<List<ForumReplyEntity>>

    @Query("SELECT * FROM forum_replies WHERE authorId = :authorId ORDER BY createdAtEpoch DESC")
    suspend fun getRepliesByAuthorOnce(authorId: String): List<ForumReplyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReply(reply: ForumReplyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplies(replies: List<ForumReplyEntity>)

    @Query("UPDATE forum_topics SET repliesCount = repliesCount + 1 WHERE id = :topicId")
    suspend fun incrementReplyCount(topicId: String)

    @Query("DELETE FROM forum_replies WHERE authorId = :authorId")
    suspend fun deleteRepliesByAuthor(authorId: String)

    @Query("DELETE FROM forum_replies")
    suspend fun clearAllReplies()
}

@Dao
interface AssistantDao {
    @Query("SELECT * FROM assistant_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<AssistantMessageEntity>>

    @Query("SELECT * FROM assistant_messages ORDER BY timestamp ASC")
    suspend fun getAllMessagesOnce(): List<AssistantMessageEntity>

    @Query("SELECT COUNT(*) FROM assistant_messages")
    suspend fun getMessageCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AssistantMessageEntity)

    @Query("UPDATE assistant_messages SET rating = :rating WHERE id = :id")
    suspend fun updateRating(id: String, rating: String)

    @Query("DELETE FROM assistant_messages")
    suspend fun clearHistory()
}

@Dao
interface RecentlyViewedDao {
    @Query("SELECT * FROM recently_viewed ORDER BY viewedTimestamp DESC LIMIT 12")
    fun getRecentItems(): Flow<List<RecentlyViewedEntity>>

    @Query("SELECT * FROM recently_viewed ORDER BY viewedTimestamp DESC")
    suspend fun getAllRecentItemsOnce(): List<RecentlyViewedEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(item: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed")
    suspend fun clearAll()
}

@Dao
interface OaiEndpointDao {
    @Query("SELECT * FROM custom_oai_endpoints ORDER BY addedAtEpochMillis DESC")
    fun getAllEndpoints(): Flow<List<CustomOaiEndpointEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEndpoint(endpoint: CustomOaiEndpointEntity)

    @Query("DELETE FROM custom_oai_endpoints WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM custom_oai_endpoints")
    suspend fun clearAll()
}

@Dao
interface EventLogDao {
    @Query("SELECT * FROM event_logs ORDER BY updatedAtEpochMillis DESC")
    fun getAllLogs(): Flow<List<EventLogEntity>>

    @Query("SELECT * FROM event_logs ORDER BY updatedAtEpochMillis DESC")
    suspend fun getAllLogsOnce(): List<EventLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(entry: EventLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<EventLogEntity>)

    @Query("DELETE FROM event_logs WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)

    @Query("DELETE FROM event_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        SavedItemEntity::class,
        NewsItemEntity::class,
        CachedOaiRecordEntity::class,
        SyncMetadataEntity::class,
        PidHealthCacheEntity::class,
        RagChunkEntity::class,
        BlockedUserEntity::class,
        ContentReportEntity::class,
        ForumTopicEntity::class,
        ForumReplyEntity::class,
        AssistantMessageEntity::class,
        RecentlyViewedEntity::class,
        CustomOaiEndpointEntity::class,
        EventLogEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class ArchiefDatabase : RoomDatabase() {
    abstract fun savedItemDao(): SavedItemDao
    abstract fun newsDao(): NewsDao
    abstract fun cachedOaiRecordDao(): CachedOaiRecordDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun pidHealthCacheDao(): PidHealthCacheDao
    abstract fun ragChunkDao(): RagChunkDao
    abstract fun moderationDao(): ModerationDao
    abstract fun forumDao(): ForumDao
    abstract fun assistantDao(): AssistantDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao
    abstract fun oaiEndpointDao(): OaiEndpointDao
    abstract fun eventLogDao(): EventLogDao

    companion object {
        @Volatile
        private var INSTANCE: ArchiefDatabase? = null

        fun getDatabase(context: Context): ArchiefDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ArchiefDatabase::class.java,
                    "archiefhub_database"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
