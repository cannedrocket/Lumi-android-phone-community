package com.lumi.app.core.util

import java.util.concurrent.TimeUnit


fun Long.formatDuration(): String {
    val hours = TimeUnit.SECONDS.toHours(this)
    val minutes = TimeUnit.SECONDS.toMinutes(this) % 60
    val seconds = this % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun Long.formatDurationMs(): String = (this / 1000).formatDuration()

fun Long.formatFileSize(): String {
    if (this <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(this.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(
        "%.1f %s",
        this / Math.pow(1024.0, digitGroups.toDouble()),
        units[digitGroups.coerceAtMost(units.size - 1)]
    )
}

fun String.truncate(maxLength: Int): String {
    return if (this.length > maxLength) {
        this.take(maxLength - 1) + "…"
    } else {
        this
    }
}

fun String.normalizeUrl(): String {
    val trimmed = this.trim().trimEnd('/')
    return when {
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        trimmed.contains("://") -> trimmed
        else -> "http://$trimmed"
    }
}

fun isGenericEpisodeTitle(title: String?): Boolean {
    val t = title?.trim() ?: return true
    if (t.isEmpty()) return true
    if (Regex("^(?i)episode\\s*\\d+$").matches(t)) return true
    if (Regex("^\\u7b2c\\s*\\d+\\s*\\u96c6$").matches(t)) return true
    return false
}

fun getEpisodeDisplayTitle(
    title: String?,
    seasonNumber: Int?,
    episodeNumber: Int?,
    showTitle: String?,
): String {
    if (!isGenericEpisodeTitle(title)) return title!!
    val seLabel = when {
        seasonNumber != null && episodeNumber != null ->
            "S${"%02d".format(seasonNumber)}E${"%02d".format(episodeNumber)}"
        episodeNumber != null -> "E${"%02d".format(episodeNumber)}"
        else -> ""
    }
    if (!showTitle.isNullOrBlank()) {
        return if (seLabel.isNotEmpty()) "$showTitle $seLabel" else showTitle
    }
    return seLabel.ifEmpty { title ?: "" }
}
