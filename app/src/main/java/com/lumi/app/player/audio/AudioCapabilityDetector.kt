package com.lumi.app.player.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecList
import android.util.Log
import com.lumi.app.data.remote.dto.ClientAudioCapabilitiesDto

class AudioCapabilityDetector(private val context: Context) {
    companion object {
        private const val TAG = "AudioCapDetector"

        private val PASSTHROUGH_ENCODING_MAP = mapOf(
            AudioFormat.ENCODING_AC3 to "ac3",
            AudioFormat.ENCODING_E_AC3 to "eac3",
            AudioFormat.ENCODING_E_AC3_JOC to "eac3-joc",
            AudioFormat.ENCODING_DTS to "dts",
            AudioFormat.ENCODING_DTS_HD to "dts-hd",
            AudioFormat.ENCODING_DOLBY_TRUEHD to "truehd",
        )

        private val HDMI_DEVICE_TYPES = setOf(
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_HDMI_ARC,
            AudioDeviceInfo.TYPE_HDMI_EARC,
        )

        private val DECODE_MIME_MAP = mapOf(
            "aac" to listOf("audio/mp4a-latm"),
            "ac3" to listOf("audio/ac3"),
            "eac3" to listOf("audio/eac3"),
            "eac3-joc" to listOf("audio/eac3-joc"),
            "dts" to listOf("audio/vnd.dts"),
            "dts-hd" to listOf("audio/vnd.dts.hd"),
            "truehd" to listOf("audio/true-hd"),
            "flac" to listOf("audio/flac"),
            "opus" to listOf("audio/opus"),
            "mp3" to listOf("audio/mpeg"),
        )
    }

    fun detect(): ClientAudioCapabilitiesDto {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val hdmiDevice = audioManager
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type in HDMI_DEVICE_TYPES }

        val passthroughCodecs = hdmiDevice
            ?.encodings
            ?.map { encoding -> PASSTHROUGH_ENCODING_MAP[encoding] }
            ?.filterNotNull()
            ?.distinct()
            ?: emptyList()

        val maxChannels = hdmiDevice?.channelCounts
            ?.takeIf { it.isNotEmpty() }
            ?.maxOrNull()
            ?: if (hdmiDevice != null) 8 else 2

        val decodeCodecs = detectDecodeCodecs()
        val capabilities = ClientAudioCapabilitiesDto(
            maxChannels = maxChannels,
            passthroughCodecs = passthroughCodecs,
            decodeCodecs = decodeCodecs,
            hasHdmiOutput = hdmiDevice != null,
            supportsAtmos = "eac3-joc" in passthroughCodecs || "eac3-joc" in decodeCodecs,
            supportsDtsHd = "dts-hd" in passthroughCodecs || "dts-hd" in decodeCodecs,
        )

        Log.i(TAG, "audio caps: maxChannels=$maxChannels, passthrough=$passthroughCodecs, decode=$decodeCodecs, hdmi=${capabilities.hasHdmiOutput}")
        return capabilities
    }

    private fun detectDecodeCodecs(): List<String> {
        val supportedTypes = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            .codecInfos
            .asSequence()
            .filterNot { it.isEncoder }
            .flatMap { it.supportedTypes.asSequence() }
            .map { it.lowercase() }
            .toSet()

        return DECODE_MIME_MAP
            .filter { (_, mimeTypes) -> mimeTypes.any { it in supportedTypes } }
            .keys
            .toList()
    }
}

fun preferredAudioOutputMode(capabilities: ClientAudioCapabilitiesDto): String {
    return when {
        capabilities.hasHdmiOutput && capabilities.passthroughCodecs.isNotEmpty() -> "passthrough"
        capabilities.maxChannels > 2 -> "multichannel"
        else -> "stereo"
    }
}
