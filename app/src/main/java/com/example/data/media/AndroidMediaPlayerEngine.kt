package com.example.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.example.domain.media.ArchivalMediaAsset
import com.example.domain.media.ArchivalMediaPlayerEngine
import com.example.domain.media.MediaPlaybackState
import com.example.domain.media.MediaPlaybackStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidMediaPlayerEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : ArchivalMediaPlayerEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(MediaPlaybackState())
    override val playbackState: StateFlow<MediaPlaybackState> = _playbackState.asStateFlow()

    override suspend fun prepare(asset: ArchivalMediaAsset): Result<Unit> = withContext(Dispatchers.Main) {
        releaseInternal()
        val uriString = asset.sourceUri.trim()
        if (!uriString.startsWith("https://", ignoreCase = true) &&
            !uriString.startsWith("content://", ignoreCase = true)
        ) {
            val err = "Unsupported media URI scheme"
            _playbackState.value = MediaPlaybackState(
                assetId = asset.id,
                status = MediaPlaybackStatus.ERROR,
                errorMessage = err
            )
            return@withContext Result.failure(IllegalArgumentException(err))
        }

        _playbackState.value = MediaPlaybackState(
            assetId = asset.id,
            status = MediaPlaybackStatus.BUFFERING,
            durationMs = asset.durationMs ?: 0L
        )

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(context, Uri.parse(uriString))
                setOnPreparedListener { mp ->
                    _playbackState.value = _playbackState.value.copy(
                        status = MediaPlaybackStatus.PAUSED,
                        durationMs = mp.duration.toLong().coerceAtLeast(0L),
                        positionMs = 0L,
                        errorMessage = null
                    )
                }
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        status = MediaPlaybackStatus.ENDED,
                        positionMs = _playbackState.value.durationMs
                    )
                }
                setOnErrorListener { _, what, extra ->
                    progressJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        status = MediaPlaybackStatus.ERROR,
                        errorMessage = "MediaPlayer error ($what/$extra)"
                    )
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            Result.success(Unit)
        } catch (e: Exception) {
            _playbackState.value = MediaPlaybackState(
                assetId = asset.id,
                status = MediaPlaybackStatus.ERROR,
                errorMessage = e.message ?: "Media initialization failed"
            )
            Result.failure(e)
        }
    }

    override fun play() {
        val player = mediaPlayer ?: return
        try {
            player.start()
            _playbackState.value = _playbackState.value.copy(
                status = MediaPlaybackStatus.PLAYING,
                errorMessage = null
            )
            startProgressTicker()
        } catch (e: Exception) {
            _playbackState.value = _playbackState.value.copy(
                status = MediaPlaybackStatus.ERROR,
                errorMessage = e.message
            )
        }
    }

    override fun pause() {
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.pause()
            }
            progressJob?.cancel()
            _playbackState.value = _playbackState.value.copy(
                status = MediaPlaybackStatus.PAUSED,
                positionMs = player.currentPosition.toLong().coerceAtLeast(0L)
            )
        } catch (_: Exception) {
        }
    }

    override fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        try {
            val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(0L))
            player.seekTo(clamped.toInt())
            _playbackState.value = _playbackState.value.copy(positionMs = clamped)
        } catch (_: Exception) {
        }
    }

    override fun setSpeed(speed: Float) {
        val player = mediaPlayer
        val clamped = speed.coerceIn(0.5f, 2.0f)
        try {
            if (player != null) {
                val params = player.playbackParams
                params.speed = clamped
                player.playbackParams = params
            }
            _playbackState.value = _playbackState.value.copy(playbackSpeed = clamped)
        } catch (_: Exception) {
            _playbackState.value = _playbackState.value.copy(playbackSpeed = clamped)
        }
    }

    override fun release() {
        releaseInternal()
        _playbackState.value = MediaPlaybackState()
    }

    private fun releaseInternal() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.reset()
            mediaPlayer?.release()
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = player.currentPosition.toLong().coerceAtLeast(0L),
                        durationMs = player.duration.toLong().coerceAtLeast(_playbackState.value.durationMs)
                    )
                }
                delay(250L)
            }
        }
    }
}
