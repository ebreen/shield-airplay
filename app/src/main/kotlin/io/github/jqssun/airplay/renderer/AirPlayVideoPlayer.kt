package io.github.jqssun.airplay.renderer

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.util.Locale

// rate is 0 while buffering; speed is the configured rate regardless of pause state
// native reads the effective rate, overlay reads playWhenReady + speed + skipSilence
data class PlaybackSnapshot(
    val position: Float,
    val duration: Float,
    val rate: Float,
    val ready: Boolean,
    val playWhenReady: Boolean,
    val speed: Float = 1f,
    val skipSilence: Boolean = false,
    val buffering: Boolean = false,
    val bufferedPositionMs: Long = 0L,
    val isLive: Boolean = false,
)

data class MediaTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val detail: String = "",
    val selected: Boolean = false,
)

data class VideoStreamStats(
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val videoCodec: String = "",
    val dynamicRange: String = "",
    val videoBitrateBps: Long = 0L,
    val audioCodec: String = "",
    val audioChannels: Int = 0,
    val audioSampleRate: Int = 0,
    val bufferedAheadMs: Long = 0L,
    val droppedFrames: Long = 0L,
    val isLive: Boolean = false,
) {
    val resolutionBadge: String get() = VideoStreamFormatter.resolutionBadge(width, height)
    val fpsBadge: String get() = VideoStreamFormatter.fpsBadge(frameRate)
    val channelBadge: String get() = VideoStreamFormatter.channelLayoutLabel(audioChannels)
    val isHdr: Boolean get() = dynamicRange.isNotEmpty() && dynamicRange != "SDR"
}

data class VideoPlayerOptions(
    val preferHighestQuality: Boolean = true,
    val tunneledPlayback: Boolean = false,
    val frameRateMatchMode: FrameRateMatchMode = FrameRateMatchMode.SEAMLESS,
    val autoSubtitles: Boolean = false,
)

// exoplayer calls stay on the main thread; native only reads the onPlaybackInfo snapshot
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class AirPlayVideoPlayer(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var playerListener: Player.Listener? = null
    private var analyticsListener: AnalyticsListener? = null
    private val callbacks = CallbackGate()
    private var hasBeenReady = false
    private var pendingSurface: Surface? = null
    private var droppedFramesTotal = 0L
    private var options = VideoPlayerOptions()

    var onPlaybackInfo: ((PlaybackSnapshot) -> Unit)? = null
    var onVideoSize: ((width: Int, height: Int, aspect: Float) -> Unit)? = null
    var onTitle: ((String?) -> Unit)? = null
    var onEnded: (() -> Unit)? = null
    var onUnrecoverableError: (() -> Unit)? = null
    var onStreamStats: ((VideoStreamStats) -> Unit)? = null
    var onTracksChanged: ((audio: List<MediaTrackOption>, subtitles: List<MediaTrackOption>) -> Unit)? = null
    var onCues: ((List<String>) -> Unit)? = null

    private var recoveryAttempts = 0
    private var pendingRecovery: Runnable? = null

    // Execute inline on main so a following native /stop sees the just-applied pause.
    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post { action() }
    }

    private val _reportTick = object : Runnable {
        override fun run() {
            _reportPlaybackInfo()
            _reportStreamStats()
            mainHandler.postDelayed(this, REPORT_INTERVAL_MS)
        }
    }

    fun updateOptions(newOptions: VideoPlayerOptions) = onMain {
        options = newOptions
        trackSelector?.let { selector ->
            selector.parameters = selector.buildUponParameters()
                .setForceHighestSupportedBitrate(newOptions.preferHighestQuality)
                .setTunnelingEnabled(newOptions.tunneledPlayback)
                .build()
        }
    }

    private fun listenerFor(p: ExoPlayer, token: Long) = object : Player.Listener {
        private fun current() = callbacks.isCurrent(token) && player === p
        override fun onEvents(player: Player, events: Player.Events) {
            if (current()) {
                _reportPlaybackInfo()
                _reportStreamStats()
            }
        }
        override fun onPlayerError(error: PlaybackException) {
            if (!current()) return
            val behind = error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
            val status = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
            val decision = VideoRecoveryPolicy.decide(behind, VideoRecoveryPolicy.isRecoverable(error.errorCode, status), recoveryAttempts)
            // Never log the Throwable: source exceptions embed signed URLs.
            Log.i("AirPlaySession", "PLAYER_ERROR_${decision.name} positionMs=${p.currentPosition}")
            pendingRecovery?.let(mainHandler::removeCallbacks)
            if (decision == VideoRecoveryPolicy.Decision.GIVE_UP) {
                pendingRecovery = null
                onUnrecoverableError?.invoke()
                return
            }
            val position = p.currentPosition
            val delay = VideoRecoveryPolicy.delayMs(recoveryAttempts++)
            pendingRecovery = Runnable {
                if (!current()) return@Runnable
                pendingRecovery = null
                if (decision == VideoRecoveryPolicy.Decision.REPOSITION) p.seekToDefaultPosition()
                else p.seekTo(position)
                p.prepare() // retain playWhenReady, including pauses during the backoff
            }.also { mainHandler.postDelayed(it, delay) }
            _reportPlaybackInfo()
        }
        override fun onPlaybackStateChanged(state: Int) {
            if (!current()) return
            if (state == Player.STATE_READY) hasBeenReady = true
            if (state == Player.STATE_ENDED) {
                if (p.isCurrentMediaItemLive) {
                    onPlayerError(PlaybackException("Live timeline ended", null, PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
                } else onEnded?.invoke()
            } else {
                _reportPlaybackInfo()
                _reportStreamStats()
            }
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (current()) _reportPlaybackInfo()
        }
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            // Publish established duration without blocking the native HTTP thread.
            if (current()) _reportPlaybackInfo()
        }
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            if (current()) onTitle?.invoke(mediaMetadata.title?.toString())
        }
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (!current() || videoSize.height == 0) return
            val width = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt()
            onVideoSize?.invoke(width, videoSize.height, width.toFloat() / videoSize.height)
            _reportStreamStats()
        }
        override fun onTracksChanged(tracks: Tracks) {
            if (!current()) return
            _publishTracks(tracks)
            _reportStreamStats()
        }
        override fun onCues(cueGroup: CueGroup) {
            if (!current()) return
            val lines = cueGroup.cues.mapNotNull { cue ->
                cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            }
            onCues?.invoke(lines)
        }
    }

    fun play(location: String, startPositionSeconds: Float) = onMain {
        // recycling must not report the stopped sentinel: senders poll right after /play
        _stopInternal(reportStopped = false)
        recoveryAttempts = 0
        hasBeenReady = false
        droppedFramesTotal = 0L

        val loadPolicy = object : DefaultLoadErrorHandlingPolicy(6) {
            override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val delay = super.getRetryDelayMsFor(info)
                return if (delay == C.TIME_UNSET) delay else delay.coerceIn(1_000L, 5_000L)
            }
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val selector = DefaultTrackSelector(context).apply {
            val lang = Locale.getDefault().language
            parameters = buildUponParameters()
                .setForceHighestSupportedBitrate(options.preferHighestQuality)
                .setTunnelingEnabled(options.tunneledPlayback)
                .setPreferredAudioLanguage(lang)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !options.autoSubtitles)
                .apply {
                    if (options.autoSubtitles) setPreferredTextLanguage(lang)
                }
                .build()
        }
        trackSelector = selector

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val frameRateStrategy = when (options.frameRateMatchMode) {
            FrameRateMatchMode.OFF -> C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
            FrameRateMatchMode.SEAMLESS, FrameRateMatchMode.ALWAYS ->
                C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS
        }

        val p = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setLoadErrorHandlingPolicy(loadPolicy))
            .setAudioAttributes(audioAttributes, true)
            .setVideoChangeFrameRateStrategy(frameRateStrategy)
            .build()
        player = p
        val token = callbacks.token()
        playerListener = listenerFor(p, token).also(p::addListener)
        analyticsListener = object : AnalyticsListener {
            override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
                if (callbacks.isCurrent(token) && player === p) {
                    droppedFramesTotal += droppedFrames
                }
            }
        }.also(p::addAnalyticsListener)
        pendingSurface?.let(p::setVideoSurface)
        onPlaybackInfo?.invoke(PlaybackSnapshot(startPositionSeconds.coerceAtLeast(0f), 0f, 0f, false, true, buffering = true))
        onStreamStats?.invoke(VideoStreamStats())
        onTracksChanged?.invoke(emptyList(), emptyList())
        onCues?.invoke(emptyList())
        p.playWhenReady = true
        p.setMediaItem(MediaItem.fromUri(location), (startPositionSeconds * 1000).toLong().coerceAtLeast(0))
        p.prepare()
        _reportPlaybackInfo()
        mainHandler.postDelayed(_reportTick, REPORT_INTERVAL_MS)
    }

    fun selectAudioTrack(option: MediaTrackOption) = onMain {
        val p = player ?: return@onMain
        val selector = trackSelector ?: return@onMain
        val group = p.currentTracks.groups.getOrNull(option.groupIndex) ?: return@onMain
        if (group.type != C.TRACK_TYPE_AUDIO) return@onMain
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: MediaTrackOption?) = onMain {
        val p = player ?: return@onMain
        val selector = trackSelector ?: return@onMain
        if (option == null) {
            selector.parameters = selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            onCues?.invoke(emptyList())
            return@onMain
        }
        val group = p.currentTracks.groups.getOrNull(option.groupIndex) ?: return@onMain
        if (group.type != C.TRACK_TYPE_TEXT) return@onMain
        selector.parameters = selector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun scrub(positionSeconds: Float) = onMain {
        player?.seekTo((positionSeconds * 1000).toLong().coerceAtLeast(0))
        _reportPlaybackInfo()
    }

    // coalesces the seek spam from drag-seeking
    fun setScrubbing(enabled: Boolean) = onMain {
        player?.isScrubbingModeEnabled = enabled
    }

    fun setRate(rate: Float) = onMain {
        val p = player ?: return@onMain
        if (rate <= 0f) {
            p.playWhenReady = false
        } else {
            p.playbackParameters = PlaybackParameters(rate.coerceAtLeast(0.1f))
            p.playWhenReady = true
        }
        _reportPlaybackInfo()
    }

    // The native snapshot also drives reverse /event state notifications.
    fun setPlaying(playing: Boolean) = onMain {
        player?.playWhenReady = playing
        _reportPlaybackInfo()
    }

    // local speed toggle: unlike setRate it must not resume a paused player
    fun setSpeed(speed: Float) = onMain {
        player?.playbackParameters = PlaybackParameters(speed.coerceAtLeast(0.1f))
        _reportPlaybackInfo()
    }

    fun setSkipSilence(enabled: Boolean) = onMain {
        player?.skipSilenceEnabled = enabled
        _reportPlaybackInfo()
    }

    fun seekBy(deltaMs: Long) = onMain {
        val p = player ?: return@onMain
        var target = (p.currentPosition + deltaMs).coerceAtLeast(0)
        val duration = p.duration
        if (duration != C.TIME_UNSET) {
            target = target.coerceAtMost(duration)
        }
        p.seekTo(target)
        _reportPlaybackInfo()
    }

    fun setSurface(surface: Surface) = onMain {
        pendingSurface = surface
        player?.setVideoSurface(surface)
    }

    // no-op if a newer surface already replaced this one
    fun clearSurface(surface: Surface) = onMain {
        if (pendingSurface !== surface) return@onMain
        pendingSurface = null
        player?.setVideoSurface(null)
    }

    fun stop(reportStopped: Boolean = true) = onMain { _stopInternal(reportStopped) }

    private fun _stopInternal(reportStopped: Boolean) {
        pendingRecovery?.let(mainHandler::removeCallbacks)
        pendingRecovery = null
        mainHandler.removeCallbacks(_reportTick)
        callbacks.invalidate()
        val oldPlayer = player
        player = null // Invalidate before release can dispatch any final events.
        trackSelector = null
        oldPlayer?.let {
            playerListener?.let(it::removeListener)
            analyticsListener?.let(it::removeAnalyticsListener)
            it.release()
        }
        playerListener = null
        analyticsListener = null
        droppedFramesTotal = 0L
        onStreamStats?.invoke(VideoStreamStats())
        onTracksChanged?.invoke(emptyList(), emptyList())
        onCues?.invoke(emptyList())
        // duration=-1 is the "video finished" sentinel for the playback-info handler
        if (reportStopped) {
            onPlaybackInfo?.invoke(PlaybackSnapshot(0f, -1f, 0f, false, false))
        }
    }

    private fun _publishTracks(tracks: Tracks) {
        val audio = mutableListOf<MediaTrackOption>()
        val subtitles = mutableListOf<MediaTrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type != C.TRACK_TYPE_AUDIO && group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val fmt = group.getTrackFormat(i)
                val selected = group.isTrackSelected(i)
                val label = _trackLabel(fmt, group.type, if (group.type == C.TRACK_TYPE_AUDIO) audio.size + 1 else subtitles.size + 1)
                val detail = if (group.type == C.TRACK_TYPE_AUDIO) {
                    listOfNotNull(
                        VideoStreamFormatter.codecShortName(fmt.sampleMimeType).takeIf { it.isNotEmpty() },
                        VideoStreamFormatter.channelLayoutLabel(fmt.channelCount).takeIf { it.isNotEmpty() },
                        fmt.bitrate.takeIf { it > 0 }?.let { "${it / 1000} kbps" },
                    ).joinToString(" · ")
                } else {
                    VideoStreamFormatter.codecShortName(fmt.sampleMimeType)
                }
                val opt = MediaTrackOption(groupIdx, i, label, detail, selected)
                if (group.type == C.TRACK_TYPE_AUDIO) audio.add(opt) else subtitles.add(opt)
            }
        }
        onTracksChanged?.invoke(audio, subtitles)
    }

    private fun _trackLabel(fmt: Format, type: Int, fallbackIndex: Int): String {
        val langName = fmt.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
            ?.let { Locale.forLanguageTag(it).displayLanguage }
            ?.takeIf { it.isNotBlank() }
        val rawLabel = fmt.label?.takeIf { it.isNotBlank() }
        return when {
            rawLabel != null && langName != null && !rawLabel.contains(langName, ignoreCase = true) ->
                "$langName ($rawLabel)"
            rawLabel != null -> rawLabel
            langName != null -> langName
            type == C.TRACK_TYPE_AUDIO -> "Audio $fallbackIndex"
            else -> "Subtitle $fallbackIndex"
        }
    }

    private fun _reportStreamStats() {
        val p = player ?: return
        val vf = p.videoFormat
        val af = p.audioFormat
        val width = if (vf != null && vf.width > 0) vf.width else p.videoSize.width
        val height = if (vf != null && vf.height > 0) vf.height else p.videoSize.height
        val colorTransfer = vf?.colorInfo?.colorTransfer ?: Format.NO_VALUE
        val dr = if (vf != null) VideoStreamFormatter.dynamicRangeBadge(colorTransfer, vf.sampleMimeType) else ""
        val bufferedAhead = (p.bufferedPosition - p.currentPosition).coerceAtLeast(0L)
        onStreamStats?.invoke(
            VideoStreamStats(
                width = width,
                height = height,
                frameRate = vf?.frameRate?.takeIf { it > 0f } ?: 0f,
                videoCodec = VideoStreamFormatter.codecShortName(vf?.sampleMimeType),
                dynamicRange = dr,
                videoBitrateBps = vf?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L,
                audioCodec = VideoStreamFormatter.codecShortName(af?.sampleMimeType),
                audioChannels = af?.channelCount?.takeIf { it > 0 } ?: 0,
                audioSampleRate = af?.sampleRate?.takeIf { it > 0 } ?: 0,
                bufferedAheadMs = bufferedAhead,
                droppedFrames = droppedFramesTotal,
                isLive = p.isCurrentMediaItemLive,
            )
        )
    }

    private fun _reportPlaybackInfo() {
        val p = player ?: return
        val durationMs = p.duration
        val position = p.currentPosition / 1000f
        // 0 = live/unknown (TIME_UNSET); a real value only exists for vod
        val duration = if (durationMs == C.TIME_UNSET) 0f else (durationMs / 1000f).coerceAtLeast(0f)
        val rate = if (p.playWhenReady && p.playbackState == Player.STATE_READY) p.playbackParameters.speed else 0f
        // Once a live timeline was playable, pause/seek/rebuffer must not erase it.
        val ready = if (p.isCurrentMediaItemLive) hasBeenReady else durationMs != C.TIME_UNSET
        onPlaybackInfo?.invoke(
            PlaybackSnapshot(
                position = position,
                duration = duration,
                rate = rate,
                ready = ready,
                playWhenReady = p.playWhenReady,
                speed = p.playbackParameters.speed,
                skipSilence = p.skipSilenceEnabled,
                buffering = p.playbackState == Player.STATE_BUFFERING || pendingRecovery != null,
                bufferedPositionMs = p.bufferedPosition.coerceAtLeast(0L),
                isLive = p.isCurrentMediaItemLive,
            )
        )
    }

    companion object {
        private const val REPORT_INTERVAL_MS = 250L
        private const val MIN_BUFFER_MS = 15_000
        private const val MAX_BUFFER_MS = 60_000
        private const val BUFFER_FOR_PLAYBACK_MS = 1_000
        private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000
    }
}
