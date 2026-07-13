package com.lumi.app.player.ffmpeg

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log

class FFmpegAudioRenderer {

    companion object {
        private const val TAG = "FFmpegAudioRenderer"
        const val SAMPLE_RATE = 48000
        const val CHANNELS = 2
    }

    private var audioTrack: AudioTrack? = null

    @Volatile var audioPtsSec: Double = 0.0
        private set
    @Volatile var audioClockNs: Long = 0L
        private set

    val currentPositionSec: Double
        get() {
            val refPts = audioPtsSec
            val refNs = audioClockNs
            if (refNs == 0L) return 0.0
            return refPts + (System.nanoTime() - refNs) / 1_000_000_000.0
        }

    val isReady: Boolean get() = audioTrack != null

    fun init() {
        release()

        val bufferSize = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        audioTrack!!.play()
        Log.i(TAG, "AudioTrack initialized: ${SAMPLE_RATE}Hz stereo float32, buffer=$bufferSize")
    }

    fun write(data: FloatArray, frameCount: Int, ptsSec: Double) {
        val track = audioTrack ?: return
        val samplesToWrite = frameCount * CHANNELS // interleaved

        var offset = 0
        while (offset < samplesToWrite) {
            val written = track.write(
                data, offset, samplesToWrite - offset,
                AudioTrack.WRITE_BLOCKING
            )
            if (written < 0) {
                Log.e(TAG, "AudioTrack.write error: $written")
                break
            }
            offset += written
        }

        audioPtsSec = ptsSec
        audioClockNs = System.nanoTime()
    }

    fun pause() {
        try {
            audioTrack?.pause()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "pause failed: ${e.message}")
        }
    }

    fun resume() {
        try {
            audioTrack?.play()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "resume failed: ${e.message}")
        }
    }

    fun flush() {
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "flush failed: ${e.message}")
        }
        audioPtsSec = 0.0
        audioClockNs = 0L
    }

    fun release() {
        try {
            audioTrack?.stop()
        } catch (_: IllegalStateException) {}
        audioTrack?.release()
        audioTrack = null
        audioPtsSec = 0.0
        audioClockNs = 0L
    }
}
