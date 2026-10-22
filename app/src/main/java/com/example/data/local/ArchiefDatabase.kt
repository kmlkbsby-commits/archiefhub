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
    val itemType: String, // NEWS, DOSSIER, EVENT, RECORD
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

@Dao
interface SavedItemDao {
    @Query("SELECT * FROM saved_items ORDER BY savedTimestamp DESC")
    fun getAllSavedItems(): Flow<List<SavedItemEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_items WHERE id = :id)")
    fun isItemSaved(id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveItem(item: SavedItemEntity)

    @Query("DELETE FROM saved_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("DELETE FROM saved_items")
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
}

@Database(
    entities = [SavedItemEntity::class, BlockedUserEntity::class, ContentReportEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ArchiefDatabase : RoomDatabase() {
    abstract fun savedItemDao(): SavedItemDao
    abstract fun moderationDao(): ModerationDao

    companion object {
        @Volatile
        private var INSTANCE: ArchiefDatabase? = null

        fun getDatabase(context: Context): ArchiefDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ArchiefDatabase::class.java,
                    "archiefhub_database"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
