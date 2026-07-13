package com.lumi.app.core.util

import android.util.Log
import com.lumi.app.BuildConfig

class AppLogger(private val tag: String) {

    companion object {
        enum class Level(val value: Int) {
            SILENT(0),
            ERROR(1),
            WARN(2),
            INFO(3),
            DEBUG(4),
            TRACE(5);
        }

        var logLevel: Level = if (BuildConfig.DEBUG) Level.DEBUG else Level.INFO
    }

    fun error(message: String, throwable: Throwable? = null, extra: Map<String, Any>? = null) {
        if (logLevel.value < Level.ERROR.value) return

        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
    }

    fun warn(message: String, throwable: Throwable? = null) {
        if (logLevel.value < Level.WARN.value) return
        if (throwable != null) {
            Log.w(tag, message, throwable)
        } else {
            Log.w(tag, message)
        }
    }

    fun info(message: String) {
        if (logLevel.value < Level.INFO.value) return
        Log.i(tag, message)
    }

    fun debug(message: String) {
        if (logLevel.value < Level.DEBUG.value) return
        Log.d(tag, message)
    }

    fun trace(message: String) {
        if (logLevel.value < Level.TRACE.value) return
        Log.v(tag, message)
    }
}
