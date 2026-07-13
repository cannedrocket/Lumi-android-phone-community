package com.lumi.app.player.ffmpeg

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FFmpegPlayerEngine {

    companion object {
        private const val TAG = "FFmpegPlayerEngine"
    }

    enum class State {
        IDLE,
        OPENING,
        PLAYING,
        ERROR,
    }

    val audioRenderer = FFmpegAudioRenderer()
    val videoRenderer = FFmpegVideoRenderer()

    private val stateRef = AtomicReference(State.IDLE)
    val state: State get() = stateRef.get()

    private var stateListener: ((State) -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val handleLock = Object()
    @Volatile private var nativeHandle: Long = 0L
    private var demuxThread: Thread? = null

    @Volatile var stoppedByUser: Boolean = false
        private set

    val renderedFrames: Long
        get() {
            val handle = nativeHandle
            return if (handle != 0L) FFmpegNative.nativeGetRenderedFrames(handle) else 0L
        }

    val droppedFrames: Long
        get() {
            val handle = nativeHandle
            return if (handle != 0L) FFmpegNative.nativeGetDroppedFrames(handle) else 0L
        }

    @Volatile var videoCodecName: String = ""
        private set
    @Volatile var audioCodecName: String = ""
        private set
    @Volatile var videoWidth: Int = 0
        private set
    @Volatile var videoHeight: Int = 0
        private set
    @Volatile var videoDisplayAspectRatio: Float = 16f / 9f
        private set
    @Volatile var isDeinterlaced: Boolean = false
        private set

    private val audioStreamsFlow = MutableStateFlow<List<StreamMeta>>(emptyList())
    val audioStreams: StateFlow<List<StreamMeta>> = audioStreamsFlow.asStateFlow()
    private val subtitleStreamsFlow = MutableStateFlow<List<StreamMeta>>(emptyList())
    val subtitleStreams: StateFlow<List<StreamMeta>> = subtitleStreamsFlow.asStateFlow()
    private val selectedAudioFlow = MutableStateFlow(-1)
    val selectedAudioStreamIndex: StateFlow<Int> = selectedAudioFlow.asStateFlow()
    private val selectedSubtitleFlow = MutableStateFlow(-1)
    val selectedSubtitleStreamIndex: StateFlow<Int> = selectedSubtitleFlow.asStateFlow()

    private val subtitleQueue = ArrayDeque<SubtitleCue>()
    private val subtitleLock = Object()
    private val activeSubtitlesFlow = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val activeSubtitles: StateFlow<List<SubtitleCue>> = activeSubtitlesFlow.asStateFlow()

    fun setStateListener(listener: ((State) -> Unit)?) {
        stateListener = listener
    }

    fun setSurface(surface: Surface?, width: Int = 0, height: Int = 0) {
        videoRenderer.setSurface(surface, width, height)
    }

    fun open(url: String, isTsStream: Boolean = false, headers: String? = null) {
        stop()

        stoppedByUser = false
        setState(State.OPENING)

        demuxThread = Thread({
            try {
                runDemuxLoop(url, isTsStream, headers)
            } catch (e: InterruptedException) {
                Log.i(TAG, "Demux thread interrupted")
            } catch (e: Exception) {
                Log.e(TAG, "Demux thread error", e)
                setState(State.ERROR)
            } finally {
                cleanup()
            }
        }, "FFmpeg-Demux").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        stoppedByUser = true
        synchronized(handleLock) {
            val handle = nativeHandle
            if (handle != 0L) {
                FFmpegNative.nativeStop(handle)
            }
        }

        demuxThread?.let { thread ->
            thread.interrupt()
            try {
                thread.join(3000)
                if (thread.isAlive) {
                    Log.w(TAG, "Demux thread still alive after 3s join timeout")
                }
            } catch (_: InterruptedException) {}
        }
        demuxThread = null
    }

    fun release() {
        stop()
        audioRenderer.release()
        videoRenderer.release()
        setState(State.IDLE)
    }


    private fun runDemuxLoop(url: String, isTsStream: Boolean, headers: String?) {
        val handle = FFmpegNative.nativeCreate()
        if (handle == 0L) {
            Log.e(TAG, "nativeCreate failed")
            setState(State.ERROR)
            return
        }
        synchronized(handleLock) {
            nativeHandle = handle
        }

        Log.i(TAG, "Opening: $url (ts=$isTsStream)")
        val ret = FFmpegNative.nativeOpen(handle, url, isTsStream, headers)
        if (ret < 0 || Thread.currentThread().isInterrupted) {
            Log.e(TAG, "nativeOpen failed: $ret (interrupted=${Thread.currentThread().isInterrupted})")
            FFmpegNative.nativeClose(handle)
            synchronized(handleLock) { nativeHandle = 0L }
            if (!Thread.currentThread().isInterrupted) {
                setState(State.ERROR)
            }
            return
        }

        videoWidth = FFmpegNative.nativeGetVideoWidth(handle)
        videoHeight = FFmpegNative.nativeGetVideoHeight(handle)
        videoDisplayAspectRatio = FFmpegNative.nativeGetVideoDisplayAspectRatio(handle)
            .takeIf { it.isFinite() && it > 0.2f && it < 5f }
            ?: 16f / 9f
        videoCodecName = FFmpegNative.nativeGetVideoCodecName(handle)
        audioCodecName = FFmpegNative.nativeGetAudioCodecName(handle)
        isDeinterlaced = FFmpegNative.nativeIsDeinterlaceEnabled(handle)

        Log.i(
            TAG,
            "Stream info: video=${videoCodecName} ${videoWidth}x${videoHeight}" +
                " displayAspect=$videoDisplayAspectRatio" +
                " deinterlace=$isDeinterlaced, audio=$audioCodecName"
        )

        audioRenderer.init()

        val surface = videoRenderer.surface
        if (surface != null && surface.isValid) {
            FFmpegNative.nativeSetSurface(handle, surface)
        } else {
            Log.w(TAG, "Surface not available for native rendering")
        }

        setState(State.PLAYING)

        val audioCallback = object : AudioFrameCallback {
            override fun onAudioFrame(
                data: FloatArray,
                frameCount: Int,
                pts: Double,
                ptsRaw: Long,
            ) {
                audioRenderer.write(data, frameCount, pts)
                tickSubtitles(pts)
            }
        }

        val subtitleCallback = object : SubtitleFrameCallback {
            override fun onSubtitleText(text: String, startSec: Double, endSec: Double) {
                enqueueSubtitle(SubtitleCue.Text(text, startSec, endSec))
            }
            override fun onSubtitleBitmap(
                rgba: ByteArray, width: Int, height: Int,
                nx: Float, ny: Float, nw: Float, nh: Float,
                startSec: Double, endSec: Double,
            ) {
                enqueueSubtitle(SubtitleCue.Bitmap(rgba, width, height, nx, ny, nw, nh, startSec, endSec))
            }
        }

        refreshTrackLists(handle)

        while (!Thread.currentThread().isInterrupted) {
            val result = FFmpegNative.nativeReadFrame(handle, null, audioCallback, subtitleCallback)
            when {
                result > 0 -> {  }
                result == 0 -> {
                    Log.i(TAG, "Stream EOF")
                    break
                }
                else -> {
                    if (stoppedByUser || Thread.currentThread().isInterrupted) {
                        Log.i(TAG, "nativeReadFrame stopped: $result")
                        break
                    }
                    Log.e(TAG, "nativeReadFrame error: $result")
                    setState(State.ERROR)
                    break
                }
            }
        }

        val rendered = FFmpegNative.nativeGetRenderedFrames(handle)
        val dropped = FFmpegNative.nativeGetDroppedFrames(handle)
        Log.i(TAG, "Demux loop ended. Rendered: $rendered, Dropped: $dropped")
    }

    private fun cleanup() {
        val wasStoppedByUser = stoppedByUser
        audioRenderer.release()

        synchronized(handleLock) {
            val handle = nativeHandle
            if (handle != 0L) {
                FFmpegNative.nativeSetSurface(handle, null)
                FFmpegNative.nativeClose(handle)
                nativeHandle = 0L
            }
        }

        if (stateRef.get() != State.ERROR && !wasStoppedByUser) {
            setState(State.IDLE)
        }
    }

    private fun setState(newState: State) {
        val old = stateRef.getAndSet(newState)
        if (old != newState) {
            Log.d(TAG, "State: $old → $newState")
            val listener = stateListener
            if (listener != null) {
                mainHandler.post { listener(newState) }
            }
        }
    }


    private fun refreshTrackLists(handle: Long) {
        audioStreamsFlow.value = FFmpegNative.nativeListAudioStreams(handle).mapNotNull { parseAudioMeta(it) }
        subtitleStreamsFlow.value = FFmpegNative.nativeListSubtitleStreams(handle).mapNotNull { parseSubtitleMeta(it) }
        selectedAudioFlow.value = FFmpegNative.nativeGetCurrentAudioStreamIndex(handle)
        selectedSubtitleFlow.value = FFmpegNative.nativeGetCurrentSubtitleStreamIndex(handle)
    }

    fun selectAudio(streamIndex: Int) {
        val handle = nativeHandle
        if (handle == 0L || streamIndex < 0) return
        FFmpegNative.nativeSelectAudioStream(handle, streamIndex)
        selectedAudioFlow.value = streamIndex
    }

    fun selectSubtitle(streamIndex: Int) {
        val handle = nativeHandle
        if (handle == 0L) return
        FFmpegNative.nativeSelectSubtitleStream(handle, streamIndex)
        selectedSubtitleFlow.value = streamIndex
        if (streamIndex < 0) {
            synchronized(subtitleLock) {
                subtitleQueue.clear()
                activeSubtitlesFlow.value = emptyList()
            }
        }
    }

    private fun enqueueSubtitle(cue: SubtitleCue) {
        synchronized(subtitleLock) {
            subtitleQueue.addLast(cue)
            while (subtitleQueue.size > 64) subtitleQueue.removeFirst()
        }
    }

    private fun tickSubtitles(currentSec: Double) {
        synchronized(subtitleLock) {
            val it = subtitleQueue.iterator()
            while (it.hasNext()) {
                if (it.next().endSec <= currentSec) it.remove()
            }
            val active = subtitleQueue.filter { it.startSec <= currentSec }
            if (active != activeSubtitlesFlow.value) {
                activeSubtitlesFlow.value = active
            }
        }
    }

    private fun parseAudioMeta(s: String): StreamMeta? {
        val parts = s.split("|", limit = 5)
        if (parts.size < 5) return null
        val idx = parts[0].toIntOrNull() ?: return null
        return StreamMeta(
            streamIndex = idx,
            language = parts[1].ifBlank { null },
            codec = parts[2].ifBlank { null },
            channels = parts[3].toIntOrNull(),
            title = parts[4].ifBlank { null },
        )
    }

    private fun parseSubtitleMeta(s: String): StreamMeta? {
        val parts = s.split("|", limit = 4)
        if (parts.size < 4) return null
        val idx = parts[0].toIntOrNull() ?: return null
        return StreamMeta(
            streamIndex = idx,
            language = parts[1].ifBlank { null },
            codec = parts[2].ifBlank { null },
            title = parts[3].ifBlank { null },
        )
    }
}

data class StreamMeta(
    val streamIndex: Int,
    val language: String?,
    val codec: String?,
    val title: String?,
    val channels: Int? = null,
)

sealed class SubtitleCue {
    abstract val startSec: Double
    abstract val endSec: Double

    data class Text(
        val text: String,
        override val startSec: Double,
        override val endSec: Double,
    ) : SubtitleCue()

    data class Bitmap(
        val rgba: ByteArray,
        val width: Int,
        val height: Int,
        val nx: Float,
        val ny: Float,
        val nw: Float,
        val nh: Float,
        override val startSec: Double,
        override val endSec: Double,
    ) : SubtitleCue() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Bitmap) return false
            return startSec == other.startSec && endSec == other.endSec &&
                width == other.width && height == other.height &&
                nx == other.nx && ny == other.ny && nw == other.nw && nh == other.nh
        }
        override fun hashCode(): Int {
            var r = startSec.hashCode()
            r = 31 * r + endSec.hashCode()
            r = 31 * r + width
            r = 31 * r + height
            return r
        }
    }
}
