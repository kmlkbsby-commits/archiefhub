package com.example.data.media

import com.example.domain.media.ArchivalMediaAsset
import com.example.domain.media.ArchivalMediaType
import com.example.domain.media.AsrTranscriptionService
import com.example.domain.media.HtrTranscriptionService
import com.example.domain.media.MediaArchiveRepository
import com.example.domain.media.TranscriptionJob
import com.example.domain.media.TranscriptionJobStatus
import com.example.domain.media.TranscriptionModality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMediaArchiveRepository @Inject constructor(
    private val asrService: AsrTranscriptionService,
    private val htrService: HtrTranscriptionService
) : MediaArchiveRepository {

    private val _assets = MutableStateFlow<List<ArchivalMediaAsset>>(emptyList())
    private val _jobs = MutableStateFlow<Map<String, TranscriptionJob>>(emptyMap())

    override fun observeAllAssets(): Flow<List<ArchivalMediaAsset>> = _assets.asStateFlow()

    override fun observeAssetsForRecord(recordId: String): Flow<List<ArchivalMediaAsset>> =
        _assets.map { list -> list.filter { it.recordId == recordId } }

    override fun observeTranscriptionJobs(): Flow<Map<String, TranscriptionJob>> = _jobs.asStateFlow()

    override suspend fun registerAsset(asset: ArchivalMediaAsset): Result<Unit> {
        val uri = asset.sourceUri.trim()
        if (!uri.startsWith("https://", ignoreCase = true) &&
            !uri.startsWith("content://", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Only HTTPS or Android content:// media URIs are permitted"))
        }
        val current = _assets.value.filterNot { it.id == asset.id }
        _assets.value = current + asset
        return Result.success(Unit)
    }

    override suspend fun requestTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob> {
        val modality = when (asset.mediaType) {
            ArchivalMediaType.AUDIO -> TranscriptionModality.ASR
            ArchivalMediaType.IMAGE,
            ArchivalMediaType.MANUSCRIPT_SCAN,
            ArchivalMediaType.DOCUMENT_IMAGE -> TranscriptionModality.HTR
        }
        val pendingId = "pending_${UUID.randomUUID()}"
        val pendingJob = TranscriptionJob(
            jobId = pendingId,
            mediaAssetId = asset.id,
            modality = modality,
            languageCode = languageCode,
            status = TranscriptionJobStatus.Pending
        )
        _jobs.value = _jobs.value + (asset.id to pendingJob)

        val result = when (modality) {
            TranscriptionModality.ASR -> asrService.submitAudioTranscription(asset, languageCode)
            TranscriptionModality.HTR -> htrService.submitManuscriptTranscription(asset, languageCode)
        }

        return result.fold(
            onSuccess = { finalOrRunningJob ->
                _jobs.value = _jobs.value + (asset.id to finalOrRunningJob)
                Result.success(finalOrRunningJob)
            },
            onFailure = { error ->
                val failedJob = pendingJob.copy(
                    status = TranscriptionJobStatus.Failed(
                        errorCode = "SUBMISSION_ERROR",
                        message = error.message ?: "Transcription submission failed",
                        isRetryable = true
                    )
                )
                _jobs.value = _jobs.value + (asset.id to failedJob)
                Result.failure(error)
            }
        )
    }

    override suspend fun cancelTranscription(jobId: String): Result<Unit> {
        val existingEntry = _jobs.value.entries.firstOrNull { it.value.jobId == jobId }
            ?: return Result.success(Unit)
        when (existingEntry.value.modality) {
            TranscriptionModality.ASR -> asrService.cancelJob(jobId)
            TranscriptionModality.HTR -> htrService.cancelJob(jobId)
        }
        _jobs.value = _jobs.value - existingEntry.key
        return Result.success(Unit)
    }
}
