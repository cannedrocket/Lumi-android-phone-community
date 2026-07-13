package com.lumi.app.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.view.Display
import com.lumi.app.data.remote.dto.ClientVideoCapabilitiesDto

class VideoCapabilityDetector(private val context: Context) {
    fun detect(): ClientVideoCapabilitiesDto {
        val hw = HardwareDecodeDetector.getInfo()
        val display = currentDisplay()
        val hdrFormats = detectHdrFormats(display, hw.hasHardwareDolbyVision)
        val codecs = buildList {
            if (hw.hasHardwareAvc) add("h264")
            if (hw.hasHardwareHevc || hw.hasHardwareDolbyVision) add("hevc")
            if (hw.hasHardwareVp9) add("vp9")
            if (hw.hasHardwareAv1) add("av1")
        }.distinct()

        val capabilities = ClientVideoCapabilitiesDto(
            hardwareDecodeCodecs = codecs,
            hdrFormats = hdrFormats,
            maxBitDepth = if (hdrFormats.isNotEmpty()) 10 else 8,
        )

        Log.i(TAG, "video caps: codecs=$codecs, hdr=$hdrFormats, max=${capabilities.maxWidth}x${capabilities.maxHeight}, bitDepth=${capabilities.maxBitDepth}")
        return capabilities
    }

    @Suppress("DEPRECATION")
    private fun currentDisplay(): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                context.display?.let { return it }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Context is not associated with a display, falling back to DisplayManager", e)
            }
        }
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    private fun detectHdrFormats(display: Display?, hasHardwareDolbyVision: Boolean): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || display == null) return emptyList()

        val formats = mutableListOf<String>()
        for (type in display.hdrCapabilities.supportedHdrTypes) {
            when (type) {
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> formats.add("hdr10")
                Display.HdrCapabilities.HDR_TYPE_HLG -> formats.add("hlg")
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> if (hasHardwareDolbyVision) formats.add("dolbyvision")
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> formats.add("hdr10plus")
            }
        }
        return formats.distinct()
    }

    private companion object {
        private const val TAG = "VideoCapabilityDetector"
    }
}
