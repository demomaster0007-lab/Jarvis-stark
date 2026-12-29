package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.MediaTrackEntity
import com.example.service.UltronMediaPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AudioPlaybackUiState(
    val currentTrack: MediaTrackEntity? = null,
    val queue: List<MediaTrackEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val playbackSpeed: Float = 1f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val eqPresetName: String = "Normal",
    val errorMessage: String? = null
)

data class VideoPlaybackUiState(
    val currentVideo: VideoSearchResult? = null,
    val localVideoTrack: MediaTrackEntity? = null,
    val videoQueue: List<VideoSearchResult> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val useWebEmbed: Boolean = false,
    val embedOrWatchUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val playbackSpeed: Float = 1f,
    val aspectMode: String = "FIT", // "FIT" | "FILL" | "ZOOM"
    val errorMessage: String? = null
)

class UltronMediaPlayerManager(
    private val context: Context,
    private val onTrackProgressed: (trackId: String, positionMs: Long) -> Unit = { _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var audioPlayer: Player? = null
    private var fallbackAudioPlayer: ExoPlayer? = null
    private var videoExoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null

    private val _audioState = MutableStateFlow(AudioPlaybackUiState())
    val audioState: StateFlow<AudioPlaybackUiState> = _audioState.asStateFlow()

    private val _videoState = MutableStateFlow(VideoPlaybackUiState())
    val videoState: StateFlow<VideoPlaybackUiState> = _videoState.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val audioEffects = AudioEffectsController()
    private val _equalizerState = MutableStateFlow(EqualizerState())
    val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

    private fun refreshAudioEffectsSession() {
        val id = (fallbackAudioPlayer?.audioSessionId?.takeIf { it > 0 }
            ?: (audioPlayer as? ExoPlayer)?.audioSessionId?.takeIf { it > 0 }
            ?: UltronMediaPlaybackService.activeAudioSessionId.value.takeIf { it > 0 }
            ?: 0)
        _audioSessionId.value = id
        if (id > 0) {
            _equalizerState.value = audioEffects.bindToSession(id)
        }
    }

    private val audioListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _audioState.value = _audioState.value.copy(isPlaying = isPlaying)
            if (isPlaying) {
                refreshAudioEffectsSession()
                ensureProgressTickerRunning()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _audioState.value = _audioState.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING
            )
            if (playbackState == Player.STATE_READY) {
                syncAudioTimeline()
                refreshAudioEffectsSession()
                if (audioPlayer?.isPlaying == true) ensureProgressTickerRunning()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val idx = audioPlayer?.currentMediaItemIndex ?: -1
            val queue = _audioState.value.queue
            if (idx in queue.indices) {
                _audioState.value = _audioState.value.copy(currentTrack = queue[idx], errorMessage = null)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _audioState.value = _audioState.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = "Audio playback error: ${error.errorCodeName}"
            )
        }
    }

    private val videoListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _videoState.value = _videoState.value.copy(isPlaying = isPlaying)
            if (isPlaying) ensureProgressTickerRunning()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _videoState.value = _videoState.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING
            )
            if (playbackState == Player.STATE_READY) {
                syncVideoTimeline()
                if (videoExoPlayer?.isPlaying == true) ensureProgressTickerRunning()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _videoState.value = _videoState.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = "Video format/network error (${error.errorCodeName})"
            )
        }
    }

    /**
     * Lightweight startup hook: intentionally defers binding UltronMediaPlaybackService /
     * MediaSession until audio playback is actually requested. This eliminates unnecessary
     * startup memory/binder overhead and avoids eager Android Auto provider probes on launch.
     */
    fun initialize() {
        // Lazy-connected inside playAudioTrack() when playback starts.
    }

    private fun connectAudioSessionController() {
        if (controllerFuture != null) return
        runCatching {
            val token = SessionToken(context, ComponentName(context, UltronMediaPlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    runCatching {
                        val controller = future.get()
                        // Transfer state and cleanly RELEASE any fallback ExoPlayer so two players never play simultaneously!
                        val prevFallback = fallbackAudioPlayer
                        val wasPlaying = prevFallback?.isPlaying == true
                        val prevTrack = _audioState.value.currentTrack
                        val prevQueue = _audioState.value.queue
                        val prevPos = prevFallback?.currentPosition ?: 0L
                        if (prevFallback != null) {
                            prevFallback.removeListener(audioListener)
                            prevFallback.playWhenReady = false
                            prevFallback.stop()
                            prevFallback.clearMediaItems()
                            prevFallback.release()
                            fallbackAudioPlayer = null
                        }
                        audioPlayer?.removeListener(audioListener)
                        audioPlayer = controller
                        controller.addListener(audioListener)
                        if (wasPlaying && prevTrack != null) {
                            val list = if (prevQueue.any { it.id == prevTrack.id }) prevQueue else listOf(prevTrack) + prevQueue
                            val startIdx = list.indexOfFirst { it.id == prevTrack.id }.coerceAtLeast(0)
                            controller.setMediaItems(list.map { toMediaItem(it) }, startIdx, prevPos.coerceAtLeast(0L))
                            controller.prepare()
                            controller.play()
                        }
                    }.onFailure {
                        ensureFallbackAudioPlayer()
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }.onFailure {
            ensureFallbackAudioPlayer()
        }
    }

    private fun ensureFallbackAudioPlayer(): Player {
        audioPlayer?.let { return it }
        fallbackAudioPlayer?.let {
            audioPlayer = it
            return it
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.addListener(audioListener)
        fallbackAudioPlayer = exo
        audioPlayer = exo
        return exo
    }

    fun getOrCreateVideoPlayer(): ExoPlayer {
        videoExoPlayer?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val exo = ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.addListener(videoListener)
        videoExoPlayer = exo
        return exo
    }

    fun playAudioTrack(track: MediaTrackEntity, queue: List<MediaTrackEntity> = listOf(track)) {
        mainHandler.post {
            connectAudioSessionController()
            val player = audioPlayer ?: ensureFallbackAudioPlayer()
            val normalizedQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
            val startIndex = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            val mediaItems = normalizedQueue.map { toMediaItem(it) }

            _audioState.value = _audioState.value.copy(
                currentTrack = track,
                queue = normalizedQueue,
                errorMessage = null
            )

            player.setMediaItems(mediaItems, startIndex, track.lastPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.play()
            ensureProgressTickerRunning()
        }
    }

    fun toggleAudioPlayPause() {
        mainHandler.post {
            val player = audioPlayer ?: return@post
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    fun pauseAudio() {
        mainHandler.post { audioPlayer?.pause() }
    }

    fun resumeAudio() {
        mainHandler.post { audioPlayer?.play() }
    }

    /**
     * Completely stops playback, resets position to 0, prevents auto-resume,
     * and stops both controller and any fallback ExoPlayer instance.
     */
    fun stopAudio() {
        mainHandler.post {
            audioPlayer?.let { p ->
                p.playWhenReady = false
                p.pause()
                p.stop()
                p.seekTo(0L)
            }
            fallbackAudioPlayer?.let { fp ->
                fp.playWhenReady = false
                fp.pause()
                fp.stop()
                fp.seekTo(0L)
            }
            _audioState.value = _audioState.value.copy(
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L
            )
        }
    }

    /**
     * Called when closing the Media Player window: immediately stops playback,
     * clears queued media items, releases fallback player resources, hides mini-player,
     * and stops the foreground MediaSessionService.
     */
    fun closeAndReleaseAudio() {
        mainHandler.post {
            audioPlayer?.let { p ->
                p.playWhenReady = false
                p.pause()
                p.stop()
                p.clearMediaItems()
            }
            fallbackAudioPlayer?.let { fp ->
                fp.removeListener(audioListener)
                fp.playWhenReady = false
                fp.stop()
                fp.clearMediaItems()
                fp.release()
                if (audioPlayer === fp) audioPlayer = null
                fallbackAudioPlayer = null
            }
            _audioState.value = AudioPlaybackUiState(
                volume = _audioState.value.volume,
                playbackSpeed = _audioState.value.playbackSpeed,
                eqPresetName = _audioState.value.eqPresetName
            )
            audioPlayer?.removeListener(audioListener)
            controllerFuture?.let { MediaController.releaseFuture(it) }
            controllerFuture = null
            audioPlayer = null
            runCatching {
                context.stopService(Intent(context, UltronMediaPlaybackService::class.java))
            }
        }
    }

    fun nextAudioTrack(): Boolean {
        val player = audioPlayer ?: return false
        return if (player.hasNextMediaItem()) {
            mainHandler.post { player.seekToNextMediaItem() }
            true
        } else false
    }

    fun previousAudioTrack(): Boolean {
        val player = audioPlayer ?: return false
        return if (player.hasPreviousMediaItem()) {
            mainHandler.post { player.seekToPreviousMediaItem() }
            true
        } else false
    }

    fun seekAudioTo(positionMs: Long) {
        mainHandler.post {
            audioPlayer?.seekTo(positionMs.coerceAtLeast(0L))
            syncAudioTimeline()
        }
    }

    fun setAudioVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        mainHandler.post {
            audioPlayer?.volume = v
            _audioState.value = _audioState.value.copy(volume = v)
        }
    }

    fun seekAudioBy(deltaMs: Long) {
        mainHandler.post {
            val p = audioPlayer ?: return@post
            val target = (p.currentPosition + deltaMs).coerceAtLeast(0L)
            val dur = p.duration.takeIf { it > 0 && it != C.TIME_UNSET }
            p.seekTo(if (dur != null) target.coerceAtMost(dur) else target)
            syncAudioTimeline()
        }
    }

    fun cycleAudioSpeed(): Float {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val cur = _audioState.value.playbackSpeed
        val next = speeds[(speeds.indexOfFirst { it == cur } + 1) % speeds.size]
        mainHandler.post {
            audioPlayer?.setPlaybackSpeed(next)
            _audioState.value = _audioState.value.copy(playbackSpeed = next)
        }
        return next
    }

    fun toggleShuffle(): Boolean {
        val next = !_audioState.value.shuffleEnabled
        mainHandler.post {
            audioPlayer?.shuffleModeEnabled = next
            _audioState.value = _audioState.value.copy(shuffleEnabled = next)
        }
        return next
    }

    fun cycleRepeatMode(): Int {
        val next = when (_audioState.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        mainHandler.post {
            audioPlayer?.repeatMode = next
            _audioState.value = _audioState.value.copy(repeatMode = next)
        }
        return next
    }

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
        refreshAudioEffectsSession()
        _equalizerState.value = audioEffects.setBandLevel(bandIndex, levelMb)
    }

    fun setBassBoostStrength(strength: Int) {
        refreshAudioEffectsSession()
        _equalizerState.value = audioEffects.setBassStrength(strength)
    }

    fun cycleEqualizerPreset(): String {
        val presets = listOf("Normal", "Bass Boost", "Vocal", "Night")
        val cur = _audioState.value.eqPresetName
        val next = presets[(presets.indexOf(cur) + 1) % presets.size]
        _audioState.value = _audioState.value.copy(eqPresetName = next)
        refreshAudioEffectsSession()
        val state = _equalizerState.value
        if (state.supported) {
            val lo = state.minBandMb
            val hi = state.maxBandMb
            val bands = state.bandLevelsMb.size
            for (b in 0 until bands) {
                val level = when (next) {
                    "Bass Boost" -> if (b <= 1) (hi * 0.7f).toInt() else 0
                    "Vocal" -> if (b in 1..(bands - 2)) (hi * 0.5f).toInt() else (lo * 0.15f).toInt()
                    "Night" -> if (b == 0) (hi * 0.35f).toInt() else (lo * 0.25f).toInt()
                    else -> 0
                }
                _equalizerState.value = audioEffects.setBandLevel(b, level)
            }
            _equalizerState.value = audioEffects.setBassStrength(if (next == "Bass Boost") 650 else 0)
        }
        return next
    }

    fun playVideoResult(
        video: VideoSearchResult,
        queue: List<VideoSearchResult> = _videoState.value.videoQueue
    ) {
        mainHandler.post {
            val resolvedQueue = if (queue.any { it.id == video.id }) queue else listOf(video) + queue
            if (video.isYouTube) {
                // Pause native ExoPlayer so WebView embed holds focus cleanly without double audio
                videoExoPlayer?.pause()
                _videoState.value = _videoState.value.copy(
                    currentVideo = video,
                    localVideoTrack = null,
                    videoQueue = resolvedQueue,
                    useWebEmbed = true,
                    embedOrWatchUrl = video.streamOrEmbedUrl,
                    isPlaying = true,
                    isBuffering = false,
                    errorMessage = null
                )
            } else {
                val player = getOrCreateVideoPlayer()
                val item = MediaItem.Builder()
                    .setMediaId(video.id)
                    .setUri(Uri.parse(video.streamOrEmbedUrl))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(video.title)
                            .setArtist(video.channel)
                            .build()
                    )
                    .build()
                _videoState.value = _videoState.value.copy(
                    currentVideo = video,
                    localVideoTrack = null,
                    videoQueue = resolvedQueue,
                    useWebEmbed = false,
                    embedOrWatchUrl = "",
                    errorMessage = null
                )
                player.setMediaItem(item)
                player.prepare()
                player.play()
            }
        }
    }

    fun playLocalVideoTrack(track: MediaTrackEntity) {
        mainHandler.post {
            val player = getOrCreateVideoPlayer()
            val item = toMediaItem(track)
            _videoState.value = _videoState.value.copy(
                currentVideo = VideoSearchResult(
                    id = track.id,
                    title = track.title,
                    channel = track.artist,
                    durationLabel = "Local",
                    thumbnailUrl = track.artworkUrl,
                    streamOrEmbedUrl = track.uriString,
                    watchUrl = track.uriString,
                    isYouTube = false
                ),
                localVideoTrack = track,
                useWebEmbed = false,
                embedOrWatchUrl = "",
                errorMessage = null
            )
            player.setMediaItem(item, track.lastPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.play()
        }
    }

    fun switchVideoToWatchFallback() {
        val cur = _videoState.value.currentVideo ?: return
        if (cur.isYouTube) {
            _videoState.value = _videoState.value.copy(
                useWebEmbed = true,
                embedOrWatchUrl = cur.watchUrl,
                errorMessage = null
            )
        }
    }

    fun toggleVideoPlayPause() {
        mainHandler.post {
            val st = _videoState.value
            if (st.useWebEmbed) {
                _videoState.value = st.copy(isPlaying = !st.isPlaying)
            } else {
                val p = videoExoPlayer ?: return@post
                if (p.isPlaying) p.pause() else p.play()
            }
        }
    }

    fun pauseVideo() {
        mainHandler.post {
            if (_videoState.value.useWebEmbed) {
                _videoState.value = _videoState.value.copy(isPlaying = false)
            } else {
                videoExoPlayer?.pause()
            }
        }
    }

    fun playNextVideo(): Boolean {
        val q = _videoState.value.videoQueue
        val cur = _videoState.value.currentVideo ?: return false
        val idx = q.indexOfFirst { it.id == cur.id }
        return if (idx in q.indices && idx + 1 < q.size) {
            playVideoResult(q[idx + 1], q)
            true
        } else false
    }

    fun seekVideoTo(positionMs: Long) {
        mainHandler.post {
            videoExoPlayer?.seekTo(positionMs.coerceAtLeast(0L))
            syncVideoTimeline()
        }
    }

    fun setVideoVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        mainHandler.post {
            videoExoPlayer?.volume = v
            _videoState.value = _videoState.value.copy(volume = v)
        }
    }

    fun seekVideoBy(deltaMs: Long) {
        mainHandler.post {
            val p = videoExoPlayer ?: return@post
            val target = (p.currentPosition + deltaMs).coerceAtLeast(0L)
            val dur = p.duration.takeIf { it > 0 && it != C.TIME_UNSET }
            p.seekTo(if (dur != null) target.coerceAtMost(dur) else target)
            syncVideoTimeline()
        }
    }

    fun cycleVideoSpeed(): Float {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val cur = _videoState.value.playbackSpeed
        val next = speeds[(speeds.indexOfFirst { it == cur } + 1) % speeds.size]
        mainHandler.post {
            videoExoPlayer?.setPlaybackSpeed(next)
            _videoState.value = _videoState.value.copy(playbackSpeed = next)
        }
        return next
    }

    fun cycleVideoAspectMode(): String {
        val modes = listOf("FIT", "FILL", "ZOOM")
        val next = modes[(modes.indexOf(_videoState.value.aspectMode) + 1) % modes.size]
        _videoState.value = _videoState.value.copy(aspectMode = next)
        return next
    }

    fun stopVideo() {
        mainHandler.post {
            saveCurrentVideoPosition()
            videoExoPlayer?.let { vp ->
                vp.playWhenReady = false
                vp.pause()
                vp.stop()
                vp.clearMediaItems()
            }
            _videoState.value = VideoPlaybackUiState(videoQueue = _videoState.value.videoQueue)
        }
    }

    fun closeAndReleaseVideo() {
        mainHandler.post {
            saveCurrentVideoPosition()
            videoExoPlayer?.let { vp ->
                vp.removeListener(videoListener)
                vp.playWhenReady = false
                vp.stop()
                vp.clearMediaItems()
                vp.release()
            }
            videoExoPlayer = null
            _videoState.value = VideoPlaybackUiState()
        }
    }

    private fun toMediaItem(track: MediaTrackEntity): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .apply {
                if (track.artworkUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(track.artworkUrl))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(track.uriString))
            .setMediaMetadata(meta)
            .build()
    }

    private fun ensureProgressTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            var tick = 0
            while (true) {
                val audioActive = audioPlayer?.isPlaying == true || _audioState.value.isPlaying
                val videoActive = (videoExoPlayer?.isPlaying == true && !_videoState.value.useWebEmbed) ||
                    (_videoState.value.isPlaying && !_videoState.value.useWebEmbed)
                if (!audioActive && !videoActive) {
                    break
                }
                delay(500L)
                syncAudioTimeline()
                syncVideoTimeline()
                tick++
                if (tick % 6 == 0) {
                    _audioState.value.currentTrack?.let { t ->
                        val pos = _audioState.value.positionMs
                        if (pos > 0) onTrackProgressed(t.id, pos)
                    }
                    saveCurrentVideoPosition()
                }
            }
            tickerJob = null
        }
    }

    private fun syncAudioTimeline() {
        val p = audioPlayer ?: return
        val dur = p.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: _audioState.value.currentTrack?.durationMs ?: 0L
        _audioState.value = _audioState.value.copy(
            positionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            isPlaying = p.isPlaying
        )
    }

    private fun syncVideoTimeline() {
        val p = videoExoPlayer ?: return
        if (_videoState.value.useWebEmbed) return
        val dur = p.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        _videoState.value = _videoState.value.copy(
            positionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            isPlaying = p.isPlaying
        )
    }

    private fun saveCurrentVideoPosition() {
        val local = _videoState.value.localVideoTrack ?: return
        val pos = videoExoPlayer?.currentPosition ?: return
        if (pos > 0L) onTrackProgressed(local.id, pos)
    }

    fun release() {
        tickerJob?.cancel()
        audioEffects.release()
        saveCurrentVideoPosition()
        audioPlayer?.removeListener(audioListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        fallbackAudioPlayer?.let {
            it.removeListener(audioListener)
            it.stop()
            it.release()
        }
        fallbackAudioPlayer = null
        if (audioPlayer is ExoPlayer) {
            (audioPlayer as ExoPlayer).stop()
            (audioPlayer as ExoPlayer).release()
        }
        audioPlayer = null
        videoExoPlayer?.removeListener(videoListener)
        videoExoPlayer?.stop()
        videoExoPlayer?.release()
        videoExoPlayer = null
        runCatching {
            context.stopService(Intent(context, UltronMediaPlaybackService::class.java))
        }
    }
}
