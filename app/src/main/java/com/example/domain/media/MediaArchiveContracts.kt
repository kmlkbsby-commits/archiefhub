package com.example.domain.media

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ArchivalMediaPlayerEngine {
    val playbackState: StateFlow<MediaPlaybackState>
    suspend fun prepare(asset: ArchivalMediaAsset): Result<Unit>
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun release()
}

interface AsrTranscriptionService {
    val engineId: String
    suspend fun submitAudioTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob>
    fun observeJob(jobId: String): Flow<TranscriptionJob?>
    suspend fun cancelJob(jobId: String): Result<Unit>
}

interface HtrTranscriptionService {
    val engineId: String
    suspend fun submitManuscriptTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob>
    fun observeJob(jobId: String): Flow<TranscriptionJob?>
    suspend fun cancelJob(jobId: String): Result<Unit>
}

interface MediaArchiveRepository {
    fun observeAllAssets(): Flow<List<ArchivalMediaAsset>>
    fun observeAssetsForRecord(recordId: String): Flow<List<ArchivalMediaAsset>>
    fun observeTranscriptionJobs(): Flow<Map<String, TranscriptionJob>>
    suspend fun registerAsset(asset: ArchivalMediaAsset): Result<Unit>
    suspend fun requestTranscription(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob>
    suspend fun cancelTranscription(jobId: String): Result<Unit>
}
