package com.lumi.app.player

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.util.Log

object HardwareDecodeDetector {

    private const val TAG = "HWDecodeDetector"

    private const val MIME_AVC = "video/avc"        // H.264
    private const val MIME_HEVC = "video/hevc"       // H.265
    private const val MIME_MPEG2 = "video/mpeg2"
    private const val MIME_VP9 = "video/x-vnd.on2.vp9"
    private const val MIME_AV1 = "video/av01"
    private const val MIME_DOLBY_VISION = "video/dolby-vision"

    private var cachedResult: HardwareDecodeInfo? = null

    data class HardwareDecodeInfo(
        val hasHardwareAvc: Boolean,
        val hasHardwareHevc: Boolean,
        val hasHardwareMpeg2: Boolean,
        val hasHardwareVp9: Boolean = false,
        val hasHardwareAv1: Boolean = false,
        val hasHardwareDolbyVision: Boolean = false,
        val hardwareDecoders: List<String>,
    ) {
        val canHardwareDecodeTsStream: Boolean
            get() = hasHardwareAvc
    }

    fun canHardwareDecodeTsStream(): Boolean {
        return getInfo().canHardwareDecodeTsStream
    }

    fun getInfo(): HardwareDecodeInfo {
        cachedResult?.let { return it }

        val info = detectHardwareDecoders()
        cachedResult = info

        Log.i(TAG, buildString {
            append("Hardware decode detection: ")
            append("AVC=${info.hasHardwareAvc}, ")
            append("HEVC=${info.hasHardwareHevc}, ")
            append("MPEG2=${info.hasHardwareMpeg2}, ")
            append("VP9=${info.hasHardwareVp9}, ")
            append("AV1=${info.hasHardwareAv1}, ")
            append("DoVi=${info.hasHardwareDolbyVision}")
            append(" → canHardwareDecode=${info.canHardwareDecodeTsStream}")
            append(" | Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.HARDWARE})")
            append(" | Decoders: ${info.hardwareDecoders}")
        })

        return info
    }

    private fun detectHardwareDecoders(): HardwareDecodeInfo {
        val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
        val allCodecInfos = codecList.codecInfos

        var hasHwAvc = false
        var hasHwHevc = false
        var hasHwMpeg2 = false
        var hasHwVp9 = false
        var hasHwAv1 = false
        var hasHwDolbyVision = false
        val hwDecoderNames = mutableListOf<String>()

        for (codecInfo in allCodecInfos) {
            if (codecInfo.isEncoder) continue

            if (!isHardwareAccelerated(codecInfo)) continue

            for (mimeType in codecInfo.supportedTypes) {
                when (mimeType.lowercase()) {
                    MIME_AVC -> {
                        hasHwAvc = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_AVC)")
                    }
                    MIME_HEVC -> {
                        hasHwHevc = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_HEVC)")
                    }
                    MIME_MPEG2 -> {
                        hasHwMpeg2 = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_MPEG2)")
                    }
                    MIME_VP9 -> {
                        hasHwVp9 = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_VP9)")
                    }
                    MIME_AV1 -> {
                        hasHwAv1 = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_AV1)")
                    }
                    MIME_DOLBY_VISION -> {
                        hasHwDolbyVision = true
                        hwDecoderNames.add("${codecInfo.name}($MIME_DOLBY_VISION)")
                    }
                }
            }
        }

        return HardwareDecodeInfo(
            hasHardwareAvc = hasHwAvc,
            hasHardwareHevc = hasHwHevc,
            hasHardwareMpeg2 = hasHwMpeg2,
            hasHardwareVp9 = hasHwVp9,
            hasHardwareAv1 = hasHwAv1,
            hasHardwareDolbyVision = hasHwDolbyVision,
            hardwareDecoders = hwDecoderNames,
        )
    }

    private fun isHardwareAccelerated(codecInfo: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return codecInfo.isHardwareAccelerated
        }

        val name = codecInfo.name.lowercase()
        val softwarePrefixes = listOf(
            "omx.google.",
            "c2.android.",
            "c2.google.",
            "omx.ffmpeg.",
            "omx.sec.avc.sw.",
        )
        return softwarePrefixes.none { name.startsWith(it) }
    }
}
