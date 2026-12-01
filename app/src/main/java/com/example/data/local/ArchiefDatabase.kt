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
    val isDemo: Boolean = false,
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
    val timestamp: Long = System.currentTimeMillis()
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NewsItemEntity>)

    @Query("DELETE FROM cached_news")
    suspend fun clearAll()
}

@Dao
interface ModerationDao {
    @Query("SELECT userId FROM blocked_users")
    fun getBlockedUserIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockUser(user: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE userId = :userId")
    suspend fun unblockUser(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ContentReportEntity)

    @Query("SELECT * FROM content_reports ORDER BY reportedTimestamp DESC")
    fun getAllReports(): Flow<List<ContentReportEntity>>

    @Query("UPDATE content_reports SET status = :status WHERE id = :id OR targetContentId = :id")
    suspend fun updateReportStatus(id: String, status: String)
}

@Dao
interface ForumDao {
    @Query("SELECT * FROM forum_topics ORDER BY isPinned DESC, createdAtEpoch DESC")
    fun getAllTopics(): Flow<List<ForumTopicEntity>>

    @Query("SELECT COUNT(*) FROM forum_topics")
    suspend fun getTopicsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopic(topic: ForumTopicEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTopics(topics: List<ForumTopicEntity>)

    @Query("DELETE FROM forum_topics WHERE id = :id")
    suspend fun deleteTopicById(id: String)

    @Query("SELECT * FROM forum_replies WHERE topicId = :topicId ORDER BY createdAtEpoch ASC")
    fun getRepliesForTopic(topicId: String): Flow<List<ForumReplyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReply(reply: ForumReplyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplies(replies: List<ForumReplyEntity>)

    @Query("UPDATE forum_topics SET repliesCount = repliesCount + 1 WHERE id = :topicId")
    suspend fun incrementReplyCount(topicId: String)
}

@Dao
interface AssistantDao {
    @Query("SELECT * FROM assistant_messages ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<AssistantMessageEntity>>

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(item: RecentlyViewedEntity)

    @Query("DELETE FROM recently_viewed")
    suspend fun clearAll()
}

@Database(
    entities = [
        SavedItemEntity::class,
        NewsItemEntity::class,
        BlockedUserEntity::class,
        ContentReportEntity::class,
        ForumTopicEntity::class,
        ForumReplyEntity::class,
        AssistantMessageEntity::class,
        RecentlyViewedEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ArchiefDatabase : RoomDatabase() {
    abstract fun savedItemDao(): SavedItemDao
    abstract fun newsDao(): NewsDao
    abstract fun moderationDao(): ModerationDao
    abstract fun forumDao(): ForumDao
    abstract fun assistantDao(): AssistantDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao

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
