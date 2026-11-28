package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.example.lrc.SyncEngine
import com.example.model.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.pow

data class PlaybackState(
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isKaraokeMode: Boolean = false,
    val vocalReductionStrength: Float = VocalReducerAudioProcessor.DEFAULT_STRENGTH,
    val pitchSemitones: Int = 0,
    val playbackError: String? = null,
)

class AudioPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val syncEngine: SyncEngine,
    private val onTrackChanged: (AudioTrack) -> Unit,
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val vocalReducerProcessor = VocalReducerAudioProcessor()
    private val waveformAnalyzer = WaveformBufferAnalyzer()
    val waveformState: StateFlow<WaveformSnapshot> = waveformAnalyzer.state

    private var player: ExoPlayer? = null
    private var calibrationJob: Job? = null
    private var currentQueue: List<AudioTrack> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            calibrateSyncEngine(forceSnap = true)
            if (isPlaying) {
                startCalibrationLoop()
            } else {
                stopCalibrationLoop()
                waveformAnalyzer.onPlaybackPaused()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            calibrateSyncEngine(forceSnap = true)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val mediaId = mediaItem?.mediaId ?: return
            val matched = currentQueue.firstOrNull { it.contentUri == mediaId }
            if (matched != null && matched.contentUri != _state.value.currentTrack?.contentUri) {
                val playerDur = player?.duration?.coerceAtLeast(0L) ?: 0L
                _state.update {
                    it.copy(
                        currentTrack = matched,
                        durationMs = matched.durationMs.coerceAtLeast(playerDur),
                        playbackError = null,
                    )
                }
                onTrackChanged(matched)
            }
            calibrateSyncEngine(forceSnap = true)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    playbackError = error.localizedMessage ?: "Unable to play this audio file",
                )
            }
            calibrateSyncEngine(forceSnap = true)
        }
    }

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParameters: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(
                        arrayOf(
                            vocalReducerProcessor,
                            TeeAudioProcessor(waveformAnalyzer),
                        )
                    )
                    .build()
            }
        }

        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.addListener(playerListener)
                player = exo
            }
    }

    fun connect() {
        ensurePlayer()
    }

    fun playTrack(track: AudioTrack, queue: List<AudioTrack>) {
        currentQueue = if (queue.any { it.contentUri == track.contentUri }) queue else listOf(track) + queue
        val exo = ensurePlayer()
        val mediaItems = currentQueue.map { it.toMediaItem() }
        val startIndex = currentQueue.indexOfFirst { it.contentUri == track.contentUri }.coerceAtLeast(0)

        exo.setMediaItems(mediaItems, startIndex, 0L)
        exo.playbackParameters = PlaybackParameters(
            _state.value.playbackSpeed,
            semitonesToPitch(_state.value.pitchSemitones),
        )
        exo.prepare()
        exo.play()

        _state.update {
            it.copy(
                currentTrack = track,
                durationMs = track.durationMs,
                positionMs = 0L,
                playbackError = null,
            )
        }
        syncEngine.syncWithPlayer(
            playerPositionMs = 0L,
            durationMs = track.durationMs,
            isPlaying = true,
            playbackSpeed = _state.value.playbackSpeed,
            forceSnap = true,
        )
        onTrackChanged(track)
    }

    fun updateQueueMetadata(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        currentQueue = tracks
        val activeUri = _state.value.currentTrack?.contentUri ?: return
        val updatedActive = tracks.firstOrNull { it.contentUri == activeUri } ?: return
        _state.update { it.copy(currentTrack = updatedActive) }
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) {
                exo.seekTo(0L)
            }
            exo.play()
        }
    }

    fun pause() {
        player?.pause()
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val maxDur = exo.duration.takeIf { it > 0L } ?: _state.value.durationMs
        val clamped = if (maxDur > 0L) positionMs.coerceIn(0L, maxDur) else positionMs.coerceAtLeast(0L)
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        syncEngine.syncWithPlayer(
            playerPositionMs = clamped,
            durationMs = maxDur,
            isPlaying = exo.isPlaying,
            playbackSpeed = _state.value.playbackSpeed,
            forceSnap = true,
        )
    }

    fun seekRelative(deltaMs: Long) {
        val base = syncEngine.currentPositionMs()
        seekTo(base + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 1.5f)
        val exo = player
        exo?.playbackParameters = PlaybackParameters(
            clamped,
            semitonesToPitch(_state.value.pitchSemitones),
        )
        _state.update { it.copy(playbackSpeed = clamped) }
        val pos = exo?.currentPosition?.coerceAtLeast(0L) ?: syncEngine.currentPositionMs()
        val dur = exo?.duration?.takeIf { it > 0L } ?: _state.value.durationMs
        syncEngine.syncWithPlayer(
            playerPositionMs = pos,
            durationMs = dur,
            isPlaying = exo?.isPlaying == true,
            playbackSpeed = clamped,
            forceSnap = true,
        )
    }

    fun setKaraokeMode(enabled: Boolean) {
        vocalReducerProcessor.setKaraokeEnabled(enabled)
        _state.update { it.copy(isKaraokeMode = enabled) }
    }

    fun toggleKaraokeMode() {
        setKaraokeMode(!_state.value.isKaraokeMode)
    }

    fun setVocalReductionStrength(strength: Float) {
        val clamped = strength.coerceIn(0f, 1f)
        vocalReducerProcessor.setReductionStrength(clamped)
        _state.update { it.copy(vocalReductionStrength = clamped) }
    }

    fun setPitchSemitones(semitones: Int) {
        val clamped = semitones.coerceIn(-6, 6)
        player?.playbackParameters = PlaybackParameters(
            _state.value.playbackSpeed,
            semitonesToPitch(clamped),
        )
        _state.update { it.copy(pitchSemitones = clamped) }
    }

    private fun semitonesToPitch(semitones: Int): Float {
        return 2.0.pow(semitones / 12.0).toFloat()
    }

    fun skipNext() {
        val exo = player ?: return
        if (exo.hasNextMediaItem()) {
            exo.seekToNextMediaItem()
            exo.play()
        }
    }

    fun skipPrevious() {
        val exo = player ?: return
        if (exo.currentPosition > 3000L) {
            seekTo(0L)
        } else if (exo.hasPreviousMediaItem()) {
            exo.seekToPreviousMediaItem()
            exo.play()
        } else {
            seekTo(0L)
        }
    }

    private fun startCalibrationLoop() {
        if (calibrationJob?.isActive == true) return
        calibrationJob = scope.launch {
            while (isActive) {
                calibrateSyncEngine(forceSnap = false)
                delay(100L)
            }
        }
    }

    private fun stopCalibrationLoop() {
        calibrationJob?.cancel()
        calibrationJob = null
    }

    private fun calibrateSyncEngine(forceSnap: Boolean) {
        val exo = player ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val rawDur = exo.duration
        val resolvedDur = if (rawDur > 0L) rawDur else (_state.value.currentTrack?.durationMs ?: 0L)
        _state.update {
            it.copy(
                positionMs = pos,
                durationMs = resolvedDur,
                isPlaying = exo.isPlaying,
            )
        }
        syncEngine.syncWithPlayer(
            playerPositionMs = pos,
            durationMs = resolvedDur,
            isPlaying = exo.isPlaying,
            playbackSpeed = _state.value.playbackSpeed,
            forceSnap = forceSnap,
        )
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
        if (!albumArtUri.isNullOrBlank()) {
            metaBuilder.setArtworkUri(Uri.parse(albumArtUri))
        }
        return MediaItem.Builder()
            .setMediaId(contentUri)
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    fun release() {
        stopCalibrationLoop()
        syncEngine.reset()
        waveformAnalyzer.resetBars()
        player?.removeListener(playerListener)
        player?.release()
        player = null
    }
}
