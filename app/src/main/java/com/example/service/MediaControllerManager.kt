package com.example.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.example.data.ActiveMediaInfo
import com.example.data.IslandEventType
import com.example.data.IslandStateHub
import com.example.util.ColorExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Observes active system media sessions via MediaSessionManager and forwards
 * playback controls (play/pause, next, previous, seek) directly to the active player.
 */
class MediaControllerManager(context: Context) {

    private val sessionMgr = context.getSystemService(MediaSessionManager::class.java)
    private val uiHandler = Handler(Looper.getMainLooper())
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentController: MediaController? = null
    private var tickerJob: Job? = null
    private var listening = false

    private val activeListObserver =
        MediaSessionManager.OnActiveSessionsChangedListener { list ->
            selectController(list.orEmpty())
        }

    private val sessionCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = syncMediaSnapshot()
        override fun onMetadataChanged(metadata: MediaMetadata?) = syncMediaSnapshot()
        override fun onSessionDestroyed() {
            currentController = null
            stopTicker()
            IslandStateHub.updateRuntime { st ->
                val next = if (st.activeEvent == IslandEventType.MEDIA) {
                    IslandEventType.IDLE
                } else st.activeEvent
                st.copy(activeMedia = null, activeEvent = next)
            }
        }
    }

    fun start(listenerComponent: ComponentName) {
        if (listening) return
        val mgr = sessionMgr ?: return
        runCatching {
            mgr.addOnActiveSessionsChangedListener(activeListObserver, listenerComponent, uiHandler)
            selectController(mgr.getActiveSessions(listenerComponent))
            listening = true
            IslandStateHub.mediaTogglePlayPause = ::togglePlayback
            IslandStateHub.mediaSkipNext = ::nextTrack
            IslandStateHub.mediaSkipPrevious = ::previousTrack
            IslandStateHub.mediaSeekTo = ::seekToPosition
        }
    }

    fun stop() {
        if (!listening) return
        runCatching {
            sessionMgr?.removeOnActiveSessionsChangedListener(activeListObserver)
            currentController?.unregisterCallback(sessionCallback)
        }
        currentController = null
        stopTicker()
        listening = false
    }

    private fun selectController(list: List<MediaController>) {
        val chosen = list.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: list.firstOrNull()

        if (currentController?.sessionToken == chosen?.sessionToken) {
            syncMediaSnapshot()
            return
        }

        runCatching { currentController?.unregisterCallback(sessionCallback) }
        currentController = chosen
        runCatching { chosen?.registerCallback(sessionCallback, uiHandler) }
        syncMediaSnapshot()
    }

    private fun syncMediaSnapshot() {
        val ctrl = currentController
        if (ctrl == null) {
            stopTicker()
            IslandStateHub.updateRuntime { st ->
                val next = if (st.activeEvent == IslandEventType.MEDIA) {
                    IslandEventType.IDLE
                } else st.activeEvent
                st.copy(activeMedia = null, activeEvent = next)
            }
            return
        }

        val meta = ctrl.metadata ?: return
        val pb = ctrl.playbackState
        val trackTitle = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        if (trackTitle.isBlank()) return

        val trackArtist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ctrl.packageName
        val artBmp = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val totalMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val playing = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING
        val posMs = (pb?.position ?: 0L).coerceAtLeast(0L)
        val accent = ColorExtractor.extractDominantColor(artBmp, 0xFFD71921L)

        val snapshot = ActiveMediaInfo(
            packageName = ctrl.packageName,
            title = trackTitle,
            artist = trackArtist,
            albumArt = artBmp,
            isPlaying = playing,
            durationMs = totalMs,
            positionMs = posMs,
            dominantColorArgb = accent,
            updatedAtMs = System.currentTimeMillis()
        )

        IslandStateHub.updateRuntime { st ->
            val promote = st.activeCall == null &&
                st.activeEvent != IslandEventType.NOTIFICATION &&
                (playing || st.activeEvent == IslandEventType.IDLE)
            st.copy(
                activeMedia = snapshot,
                activeEvent = if (promote) IslandEventType.MEDIA else st.activeEvent
            )
        }

        if (playing) startTicker() else stopTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = coroutineScope.launch {
            while (isActive) {
                delay(1000L)
                val ctrl = currentController ?: break
                val pb = ctrl.playbackState ?: continue
                if (pb.state == PlaybackState.STATE_PLAYING) {
                    val pos = pb.position.coerceAtLeast(0L)
                    IslandStateHub.updateRuntime { st ->
                        val m = st.activeMedia ?: return@updateRuntime st
                        st.copy(activeMedia = m.copy(positionMs = pos))
                    }
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun togglePlayback() {
        val ctrl = currentController ?: return
        if (ctrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
            ctrl.transportControls.pause()
        } else {
            ctrl.transportControls.play()
        }
    }

    fun nextTrack() {
        currentController?.transportControls?.skipToNext()
    }

    fun previousTrack() {
        currentController?.transportControls?.skipToPrevious()
    }

    fun seekToPosition(positionMs: Long) {
        currentController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    }
}
