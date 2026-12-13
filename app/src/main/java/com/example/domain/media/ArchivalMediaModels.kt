package com.example.domain.media

enum class ArchivalMediaType {
    AUDIO,
    IMAGE,
    MANUSCRIPT_SCAN,
    DOCUMENT_IMAGE
}

enum class MediaPlaybackStatus {
    IDLE,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    ERROR
}

data class MediaPlaybackState(
    val assetId: String? = null,
    val status: MediaPlaybackStatus = MediaPlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

enum class TranscriptionModality {
    ASR,
    HTR
}

sealed interface TranscriptionJobStatus {
    data object Pending : TranscriptionJobStatus
    data class Processing(
        val progressPercent: Int? = null,
        val stageLabel: String? = null
    ) : TranscriptionJobStatus
    data class Completed(
        val engineName: String,
        val completedAtEpochMillis: Long,
        val averageConfidence: Float? = null
    ) : TranscriptionJobStatus
    data class Failed(
        val errorCode: String,
        val message: String,
        val isRetryable: Boolean = true
    ) : TranscriptionJobStatus
}

data class TranscriptSegment(
    val id: String,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val pageOrRegionRef: String? = null,
    val text: String,
    val speakerLabel: String? = null,
    val confidence: Float? = null
)

data class TranscriptionJob(
    val jobId: String,
    val mediaAssetId: String,
    val modality: TranscriptionModality,
    val languageCode: String,
    val status: TranscriptionJobStatus,
    val segments: List<TranscriptSegment> = emptyList(),
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

data class ArchivalMediaAsset(
    val id: String,
    val recordId: String,
    val title: String,
    val institution: String,
    val mediaType: ArchivalMediaType,
    val sourceUri: String,
    val mimeType: String,
    val iiifManifestUrl: String? = null,
    val durationMs: Long? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val rightsStatement: String
)

sealed interface MediaArchiveUiState {
    data object Idle : MediaArchiveUiState
    data object Loading : MediaArchiveUiState
    data class Empty(val recordId: String? = null) : MediaArchiveUiState
    data class Success(
        val assets: List<ArchivalMediaAsset>,
        val selectedAsset: ArchivalMediaAsset?,
        val transcriptionJobs: Map<String, TranscriptionJob>
    ) : MediaArchiveUiState
    data class Error(val message: String) : MediaArchiveUiState
}
