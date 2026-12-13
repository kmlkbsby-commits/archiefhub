package com.example.data.media

import com.example.domain.media.ArchivalMediaAsset
import com.example.domain.media.AsrTranscriptionService
import com.example.domain.media.HtrTranscriptionService
import com.example.domain.media.TranscriptionJob
import com.example.domain.media.TranscriptionJobStatus
import com.example.domain.media.TranscriptionModality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default ASR adapter used when no live speech-to-text endpoint (e.g., institutional Whisper / Cloud Speech)
 * is provisioned. Explicitly surfaces PROVIDER_NOT_CONFIGURED instead of returning fabricated transcripts.
 */
@Singleton
class UnconfiguredAsrTranscriptionService @Inject constructor() : AsrTranscriptionService {
    override val engineId: String = "asr_provider_unconfigured"

    private val jobs = MutableStateFlow<Map<String, TranscriptionJob>>(emptyMap())

    override suspend fun submitAudioTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob> {
        val jobId = "asr_${UUID.randomUUID()}"
        val job = TranscriptionJob(
            jobId = jobId,
            mediaAssetId = asset.id,
            modality = TranscriptionModality.ASR,
            languageCode = languageCode,
            status = TranscriptionJobStatus.Failed(
                errorCode = "PROVIDER_NOT_CONFIGURED",
                message = "No live ASR transcription endpoint is configured for this environment.",
                isRetryable = true
            )
        )
        jobs.value = jobs.value + (jobId to job)
        return Result.success(job)
    }

    override fun observeJob(jobId: String): Flow<TranscriptionJob?> =
        jobs.map { it[jobId] }

    override suspend fun cancelJob(jobId: String): Result<Unit> {
        jobs.value = jobs.value - jobId
        return Result.success(Unit)
    }
}

/**
 * Default HTR adapter used when no live handwritten text recognition endpoint (e.g., Transkribus / Loghi HTR)
 * is provisioned. Explicitly surfaces PROVIDER_NOT_CONFIGURED instead of returning fabricated transcripts.
 */
@Singleton
class UnconfiguredHtrTranscriptionService @Inject constructor() : HtrTranscriptionService {
    override val engineId: String = "htr_provider_unconfigured"

    private val jobs = MutableStateFlow<Map<String, TranscriptionJob>>(emptyMap())

    override suspend fun submitManuscriptTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob> {
        val jobId = "htr_${UUID.randomUUID()}"
        val job = TranscriptionJob(
            jobId = jobId,
            mediaAssetId = asset.id,
            modality = TranscriptionModality.HTR,
            languageCode = languageCode,
            status = TranscriptionJobStatus.Failed(
                errorCode = "PROVIDER_NOT_CONFIGURED",
                message = "No live HTR recognition endpoint is configured for this environment.",
                isRetryable = true
            )
        )
        jobs.value = jobs.value + (jobId to job)
        return Result.success(job)
    }

    override fun observeJob(jobId: String): Flow<TranscriptionJob?> =
        jobs.map { it[jobId] }

    override suspend fun cancelJob(jobId: String): Result<Unit> {
        jobs.value = jobs.value - jobId
        return Result.success(Unit)
    }
}
