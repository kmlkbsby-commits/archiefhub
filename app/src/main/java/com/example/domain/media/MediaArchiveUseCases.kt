package com.example.domain.media

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RequestTranscriptionUseCase @Inject constructor(
    private val mediaArchiveRepository: MediaArchiveRepository
) {
    suspend operator fun invoke(
        asset: ArchivalMediaAsset,
        languageCode: String
    ): Result<TranscriptionJob> {
        val uri = asset.sourceUri.trim()
        val isSupportedScheme = uri.startsWith("https://", ignoreCase = true) ||
            uri.startsWith("content://", ignoreCase = true)
        if (!isSupportedScheme) {
            return Result.failure(
                IllegalArgumentException("Unsupported or insecure media URI scheme for transcription")
            )
        }
        return mediaArchiveRepository.requestTranscription(asset, languageCode)
    }
}

@Singleton
class ObserveMediaArchiveUseCase @Inject constructor(
    private val mediaArchiveRepository: MediaArchiveRepository
) {
    operator fun invoke(
        recordId: String? = null,
        selectedAssetId: String? = null
    ): Flow<MediaArchiveUiState> {
        val assetsFlow = if (recordId.isNullOrBlank()) {
            mediaArchiveRepository.observeAllAssets()
        } else {
            mediaArchiveRepository.observeAssetsForRecord(recordId)
        }
        return combine(
            assetsFlow,
            mediaArchiveRepository.observeTranscriptionJobs()
        ) { assets, jobs ->
            if (assets.isEmpty()) {
                MediaArchiveUiState.Empty(recordId = recordId)
            } else {
                val selected = assets.firstOrNull { it.id == selectedAssetId } ?: assets.first()
                MediaArchiveUiState.Success(
                    assets = assets,
                    selectedAsset = selected,
                    transcriptionJobs = jobs
                )
            }
        }
    }
}
