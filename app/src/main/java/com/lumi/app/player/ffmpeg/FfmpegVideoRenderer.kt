package com.lumi.app.player.ffmpeg

import android.util.Log
import android.view.Surface

class FFmpegVideoRenderer {

    companion object {
        private const val TAG = "FFmpegVideoRenderer"
    }

    var surface: Surface? = null
        private set

    fun setSurface(surface: Surface?, width: Int = 0, height: Int = 0) {
        this.surface = surface
        Log.i(TAG, "Surface set: ${width}x${height}, valid=${surface?.isValid}")
    }

    fun release() {
        surface = null
    }
}
