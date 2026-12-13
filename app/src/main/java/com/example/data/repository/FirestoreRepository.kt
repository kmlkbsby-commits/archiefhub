package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.EventLogEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ArchivalUser
import com.example.data.model.FirestoreEventLog
import com.example.data.model.FirestoreReply
import com.example.data.model.FirestoreReport
import com.example.data.model.FirestoreSavedItem
import com.example.data.model.FirestoreTopic
import com.example.data.model.FirestoreUser
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.ReportedTopic
import com.example.data.model.normalizeFirestoreSavedItemType
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.compliance.TermsAcceptanceRecord
import com.example.domain.compliance.TermsOfServicePolicy
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class FirestoreRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    companion object {
        private const val TAG = "FirestoreRepo"
        private const val BOOTSTRAP_ADMIN_EMAIL = "kmlkbsby@gmail.com"
        private val VALID_CHANNELS = setOf("nl", "int", "tech", "fr", "es", "de", "uk")
        private val VALID_REPORT_TYPES = setOf("FORUM_TOPIC", "FORUM_REPLY", "BUG_REPORT", "BROKEN_LINK")
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    private fun requireUser(): FirebaseUser {
        return auth.currentUser
            ?: throw IllegalStateException("Google Sign-In is required before accessing Firestore.")
    }

    suspend fun isVerifiedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isEmailVerified && user.email?.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) == true) {
            return true
        }
        val path = "admins/${user.uid}"
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    data class CloudUserExportData(
        val userProfile: FirestoreUser?,
        val savedItems: List<FirestoreSavedItem>,
        val eventLogs: List<FirestoreEventLog>,
        val topics: List<FirestoreTopic>,
        val replies: List<FirestoreReply>,
        val reports: List<FirestoreReport>
    )

    sealed interface CloudDeletionOutcome {
        data object Deleted : CloudDeletionOutcome
        data class RequiresReauth(val cause: Exception) : CloudDeletionOutcome
        data class Failed(val cause: Throwable) : CloudDeletionOutcome
    }

    suspend fun ensureUserProfile(
        institution: String = "ArchiefHub Community"
    ): Result<TermsAcceptanceRecord> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        val path = docRef.path

        return try {
            val existing = docRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Archivist").take(120)
            val safeEmail = (user.email?.takeIf { it.length >= 3 }
                ?: "$uid@archiefhub.app").take(200)
            val safeInstitution = institution.ifBlank { "ArchiefHub Community" }.take(120)
            val photoUrl = user.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }

            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    put("email", safeEmail)
                    put("institution", safeInstitution)
                    if (photoUrl != null) {
                        put("photoUrl", photoUrl)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
                val rulesAccepted = existing.getBoolean("rulesAccepted") ?: false
                val version = existing.getString("acceptedTermsVersion")
                val acceptedAt = existing.getLong("acceptedTermsAtEpochMillis")
                Result.success(
                    TermsAcceptanceRecord(
                        accepted = rulesAccepted,
                        acceptedVersion = version,
                        acceptedAtEpochMillis = acceptedAt
                    )
                )
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("email", safeEmail)
                    put("institution", safeInstitution)
                    put("role", "MEMBER")
                    if (photoUrl != null) {
                        put("photoUrl", photoUrl)
                    }
                    put("rulesAccepted", false)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                Result.success(TermsAcceptanceRecord(accepted = false))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityRulesAccepted(
        accepted: Boolean,
        version: String = TermsOfServicePolicy.CURRENT_VERSION,
        acceptedAtEpochMillis: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in required"))
        val docRef = db.collection("users").document(user.uid)
        val path = docRef.path
        return try {
            if (!docRef.get().await().exists()) {
                ensureUserProfile()
            }
            val updates = if (accepted) {
                mapOf(
                    "rulesAccepted" to true,
                    "acceptedTermsVersion" to version.take(32),
                    "acceptedTermsAtEpochMillis" to acceptedAtEpochMillis.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "rulesAccepted" to false,
                    "acceptedTermsVersion" to FieldValue.delete(),
                    "acceptedTermsAtEpochMillis" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchUserOwnDataForExport(): Result<CloudUserExportData> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in required"))
        val uid = user.uid
        return try {
            val userDoc = db.collection("users").document(uid)
            val profile = userDoc.get().await().toObject(FirestoreUser::class.java)
            val savedItems = userDoc.collection("saved_items").get().await()
                .toObjects(FirestoreSavedItem::class.java, ServerTimestampBehavior.ESTIMATE)
            val eventLogs = userDoc.collection("event_logs").get().await()
                .toObjects(FirestoreEventLog::class.java, ServerTimestampBehavior.ESTIMATE)
            val topics = db.collection("topics")
                .whereEqualTo("authorId", uid)
                .get()
                .await()
                .toObjects(FirestoreTopic::class.java, ServerTimestampBehavior.ESTIMATE)
            val replies = try {
                db.collectionGroup("replies")
                    .whereEqualTo("authorId", uid)
                    .get()
                    .await()
                    .toObjects(FirestoreReply::class.java, ServerTimestampBehavior.ESTIMATE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "CollectionGroup replies export fallback", e)
                emptyList()
            }
            val reports = db.collection("reports")
                .whereEqualTo("reporterId", uid)
                .get()
                .await()
                .toObjects(FirestoreReport::class.java, ServerTimestampBehavior.ESTIMATE)

            Result.success(
                CloudUserExportData(
                    userProfile = profile,
                    savedItems = savedItems,
                    eventLogs = eventLogs,
                    topics = topics,
                    replies = replies,
                    reports = reports
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun deleteDocRefsInBatches(refs: List<DocumentReference>) {
        if (refs.isEmpty()) return
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref -> batch.delete(ref) }
            batch.commit().await()
        }
    }

    suspend fun deleteUserProfile(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in required"))
        val uid = user.uid
        val userDoc = db.collection("users").document(uid)
        return try {
            val savedSnap = userDoc.collection("saved_items").get().await()
            deleteDocRefsInBatches(savedSnap.documents.map { it.reference })

            val logsSnap = userDoc.collection("event_logs").get().await()
            deleteDocRefsInBatches(logsSnap.documents.map { it.reference })

            val authoredRepliesSnap = try {
                db.collectionGroup("replies")
                    .whereEqualTo("authorId", uid)
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed querying authored replies for deletion", e)
                null
            }
            authoredRepliesSnap?.let { snap ->
                deleteDocRefsInBatches(snap.documents.map { it.reference })
            }

            val authoredTopicsSnap = db.collection("topics")
                .whereEqualTo("authorId", uid)
                .get()
                .await()
            for (topicDoc in authoredTopicsSnap.documents) {
                val childReplies = topicDoc.reference.collection("replies")
                    .whereEqualTo("authorId", uid)
                    .get()
                    .await()
                deleteDocRefsInBatches(childReplies.documents.map { it.reference })
            }
            deleteDocRefsInBatches(authoredTopicsSnap.documents.map { it.reference })

            if (userDoc.get().await().exists()) {
                userDoc.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDoc.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountCompletely(): CloudDeletionOutcome {
        val user = auth.currentUser ?: return CloudDeletionOutcome.Deleted
        val profileDelete = deleteUserProfile()
        if (profileDelete.isFailure) {
            return CloudDeletionOutcome.Failed(
                profileDelete.exceptionOrNull() ?: IllegalStateException("Cloud data deletion failed")
            )
        }
        return try {
            user.delete().await()
            CloudDeletionOutcome.Deleted
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            CloudDeletionOutcome.RequiresReauth(e)
        } catch (e: Exception) {
            CloudDeletionOutcome.Failed(e)
        }
    }

    fun observeSavedItems(): Flow<List<SavedItemEntity>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/saved_items"
        emitAll(
            db.collection("users").document(uid).collection("saved_items")
                .snapshots(MetadataChanges.EXCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(FirestoreSavedItem::class.java, ServerTimestampBehavior.ESTIMATE)
                        .map { it.toSavedItemEntity() }
                        .sortedByDescending { it.savedTimestamp }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertSavedItem(entity: SavedItemEntity): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (entity.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Saved item ID cannot be blank"))
        }
        val docRef = db.collection("users").document(uid).collection("saved_items").document(entity.id)
        val path = docRef.path

        return try {
            val normalizedType = normalizeFirestoreSavedItemType(entity.itemType)
            val title = entity.title.ifBlank { "Archive Item" }.take(300)
            val summary = entity.summary.take(2000)
            val content = entity.content.take(10000)
            val sourceName = entity.sourceName.take(200)
            val sourceUrl = entity.sourceUrl.take(1000)
            val dateDisplay = entity.dateDisplay.take(100)
            val category = entity.category.take(100)
            val country = entity.country.take(20).ifBlank { "NL" }
            val rights = entity.rights.take(200)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "itemType" to normalizedType,
                        "title" to title,
                        "summary" to summary,
                        "content" to content,
                        "sourceName" to sourceName,
                        "sourceUrl" to sourceUrl,
                        "dateDisplay" to dateDisplay,
                        "category" to category,
                        "country" to country,
                        "rights" to rights,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "itemType" to normalizedType,
                        "title" to title,
                        "summary" to summary,
                        "content" to content,
                        "sourceName" to sourceName,
                        "sourceUrl" to sourceUrl,
                        "dateDisplay" to dateDisplay,
                        "category" to category,
                        "country" to country,
                        "rights" to rights,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedItem(itemId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (itemId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("saved_items").document(itemId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearAllSavedItems(): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        val colRef = db.collection("users").document(uid).collection("saved_items")
        return try {
            val snap = colRef.get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/saved_items")
            Result.failure(e)
        }
    }

    fun observeEventLogs(): Flow<List<EventLogEntity>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/event_logs"
        emitAll(
            db.collection("users").document(uid).collection("event_logs")
                .snapshots(MetadataChanges.EXCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(FirestoreEventLog::class.java, ServerTimestampBehavior.ESTIMATE)
                        .map { it.toEventLogEntity() }
                        .sortedByDescending { it.updatedAtEpochMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertEventLog(entity: EventLogEntity): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        val safeEventId = entity.eventId.trim().take(128)
        if (safeEventId.isBlank() || safeEventId.contains('/') || safeEventId.contains('\\')) {
            return Result.failure(IllegalArgumentException("Invalid event ID"))
        }
        val docRef = db.collection("users").document(uid).collection("event_logs").document(safeEventId)
        val path = docRef.path
        return try {
            val safeTitle = entity.eventTitle.trim().ifBlank { "Archive Event" }.take(300)
            val safeOrg = entity.organizer.trim().take(200)
            val safeDateEpoch = entity.eventDateEpochMillis.coerceAtLeast(0L)
            val safeNotes = entity.notes.trim().take(5000)
            val safeTakeaways = entity.keyTakeaways.trim().take(2000)
            val safeActionItems = entity.actionItems.trim().take(2000)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "eventTitle" to safeTitle,
                        "organizer" to safeOrg,
                        "eventDateEpochMillis" to safeDateEpoch,
                        "notes" to safeNotes,
                        "keyTakeaways" to safeTakeaways,
                        "actionItems" to safeActionItems,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "eventId" to safeEventId,
                        "eventTitle" to safeTitle,
                        "organizer" to safeOrg,
                        "eventDateEpochMillis" to safeDateEpoch,
                        "notes" to safeNotes,
                        "keyTakeaways" to safeTakeaways,
                        "actionItems" to safeActionItems,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEventLog(eventId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (eventId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("event_logs").document(eventId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeActiveTopics(): Flow<List<ForumTopic>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "topics"
        emitAll(
            db.collection("topics")
                .whereEqualTo("status", "ACTIVE")
                .snapshots(MetadataChanges.EXCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(FirestoreTopic::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<FirestoreTopic> { it.pinned }
                                .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        )
                        .map { it.toForumTopic() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTopic(
        channelId: String,
        title: String,
        content: String,
        authorName: String,
        authorInstitution: String
    ): Result<String> {
        val user = try {
            requireUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = user.uid
        val docRef = db.collection("topics").document()
        val path = docRef.path
        val safeChannel = channelId.lowercase(Locale.ROOT).takeIf { it in VALID_CHANNELS } ?: "nl"
        val safeTitle = title.trim().take(200)
        val safeContent = content.trim().take(5000)
        if (safeTitle.isBlank() || safeContent.isBlank()) {
            return Result.failure(IllegalArgumentException("Title and content are required."))
        }
        val safeAuthor = authorName.trim().ifBlank {
            user.displayName ?: user.email?.substringBefore("@") ?: "Archivist"
        }.take(120)
        val safeInst = authorInstitution.trim().take(120)

        return try {
            docRef.set(
                mapOf(
                    "channelId" to safeChannel,
                    "title" to safeTitle,
                    "content" to safeContent,
                    "authorName" to safeAuthor,
                    "authorInstitution" to safeInst,
                    "authorId" to uid,
                    "repliesCount" to 0L,
                    "likesCount" to 0L,
                    "pinned" to false,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTopicLike(topicId: String, delta: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required"))
        if (uid.isBlank() || topicId.isBlank() || (delta != 1L && delta != -1L)) {
            return Result.failure(IllegalArgumentException("Invalid like operation"))
        }
        val docRef = db.collection("topics").document(topicId)
        return try {
            docRef.update(
                mapOf(
                    "likesCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeActiveReplies(topicId: String): Flow<List<ForumReply>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || topicId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "topics/$topicId/replies"
        emitAll(
            db.collection("topics").document(topicId).collection("replies")
                .whereEqualTo("status", "ACTIVE")
                .snapshots(MetadataChanges.EXCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(FirestoreReply::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .map { it.toForumReply() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addReply(
        topicId: String,
        content: String,
        authorName: String,
        authorInstitution: String
    ): Result<Unit> {
        val user = try {
            requireUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = user.uid
        val safeContent = content.trim().take(3000)
        if (topicId.isBlank() || safeContent.isBlank()) {
            return Result.failure(IllegalArgumentException("Topic ID and reply content are required."))
        }
        val topicRef = db.collection("topics").document(topicId)
        val replyRef = topicRef.collection("replies").document()
        val safeAuthor = authorName.trim().ifBlank {
            user.displayName ?: user.email?.substringBefore("@") ?: "Archivist"
        }.take(120)
        val safeInst = authorInstitution.trim().take(120)

        return try {
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "topicId" to topicId,
                    "content" to safeContent,
                    "authorName" to safeAuthor,
                    "authorInstitution" to safeInst,
                    "authorId" to uid,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                topicRef,
                mapOf(
                    "repliesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, replyRef.path)
            Result.failure(e)
        }
    }

    fun observeReports(isAdmin: Boolean): Flow<List<ReportedTopic>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (isAdmin) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots(MetadataChanges.EXCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(FirestoreReport::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        .map { it.toReportedTopic() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "reports")
                    }
                    throw error
                }
        )
    }

    suspend fun submitReport(
        targetId: String,
        contentType: String,
        reason: String,
        details: String = "",
        topicTitle: String = "",
        authorName: String = ""
    ): Result<String> {
        val user = try {
            requireUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = user.uid
        val docRef = db.collection("reports").document()
        val safeType = contentType.uppercase(Locale.ROOT).takeIf { it in VALID_REPORT_TYPES } ?: "BUG_REPORT"
        val safeTarget = targetId.trim().ifBlank { "app_feedback" }.take(200)
        val safeReason = reason.trim().ifBlank { "Report" }.take(1000)

        return try {
            docRef.set(
                mapOf(
                    "targetId" to safeTarget,
                    "contentType" to safeType,
                    "reason" to safeReason,
                    "details" to details.trim().take(2000),
                    "topicTitle" to topicTitle.trim().take(300),
                    "authorName" to authorName.trim().take(120),
                    "reporterId" to uid,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(
        reportDocId: String,
        targetId: String,
        contentType: String,
        removeContent: Boolean
    ): Result<Unit> {
        if (auth.currentUser == null || reportDocId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid report resolution request"))
        }
        val reportRef = db.collection("reports").document(reportDocId)
        val nextStatus = if (removeContent) "REMOVED" else "APPROVED"
        return try {
            val batch = db.batch()
            batch.update(
                reportRef,
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (removeContent && contentType == "FORUM_TOPIC" && targetId.isNotBlank()) {
                val topicRef = db.collection("topics").document(targetId)
                val topicSnap = topicRef.get().await()
                if (topicSnap.exists()) {
                    batch.update(
                        topicRef,
                        mapOf(
                            "status" to "REMOVED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve report $reportDocId", e)
            handleFirestoreError(e, OperationType.UPDATE, reportRef.path)
            Result.failure(e)
        }
    }

    fun observeArchivalUsers(isAdmin: Boolean): Flow<List<ArchivalUser>> {
        val uid = auth.currentUser?.uid
        if (!isAdmin || uid.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        return db.collection("users")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.toObjects(FirestoreUser::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .map { it.toArchivalUser() }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "users")
                }
                throw error
            }
    }
}
