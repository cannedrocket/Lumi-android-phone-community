package com.lumi.app.player.ffmpeg

import android.view.Surface

internal object FFmpegNative {

    init {
        System.loadLibrary("avutil")
        System.loadLibrary("swresample")
        System.loadLibrary("swscale")
        System.loadLibrary("avcodec")
        System.loadLibrary("avformat")
        System.loadLibrary("avfilter")
        System.loadLibrary("lumi_ffmpeg")
    }

    external fun nativeCreate(): Long

    external fun nativeOpen(handle: Long, url: String, isTsStream: Boolean, headers: String?): Int

    external fun nativeReadFrame(
        handle: Long,
        videoCallback: VideoFrameCallback?,
        audioCallback: AudioFrameCallback?,
        subtitleCallback: SubtitleFrameCallback? = null,
    ): Int

    external fun nativeSetSurface(handle: Long, surface: Surface?): Unit

    external fun nativeGetRenderedFrames(handle: Long): Long

    external fun nativeGetDroppedFrames(handle: Long): Long

    external fun nativeGetVideoWidth(handle: Long): Int

    external fun nativeGetVideoHeight(handle: Long): Int

    external fun nativeGetVideoDisplayAspectRatio(handle: Long): Float

    external fun nativeGetSampleRate(handle: Long): Int

    external fun nativeGetChannels(handle: Long): Int

    external fun nativeGetVideoCodecName(handle: Long): String

    external fun nativeGetAudioCodecName(handle: Long): String

    external fun nativeIsDeinterlaceEnabled(handle: Long): Boolean

    external fun nativeFlush(handle: Long)

    external fun nativeStop(handle: Long)

    external fun nativeClose(handle: Long)


    external fun nativeListAudioStreams(handle: Long): Array<String>
    external fun nativeListSubtitleStreams(handle: Long): Array<String>
    external fun nativeGetCurrentAudioStreamIndex(handle: Long): Int
    external fun nativeGetCurrentSubtitleStreamIndex(handle: Long): Int
    external fun nativeSelectAudioStream(handle: Long, streamIdx: Int)
    external fun nativeSelectSubtitleStream(handle: Long, streamIdx: Int)
}

interface SubtitleFrameCallback {
    fun onSubtitleText(text: String, startSec: Double, endSec: Double)
    fun onSubtitleBitmap(
        rgba: ByteArray, width: Int, height: Int,
        nx: Float, ny: Float, nw: Float, nh: Float,
        startSec: Double, endSec: Double
    )
}

interface VideoFrameCallback {
    fun onVideoFrame(data: ByteArray, width: Int, height: Int, pts: Double, ptsRaw: Long)
}

interface AudioFrameCallback {
    fun onAudioFrame(data: FloatArray, frameCount: Int, pts: Double, ptsRaw: Long)
}
