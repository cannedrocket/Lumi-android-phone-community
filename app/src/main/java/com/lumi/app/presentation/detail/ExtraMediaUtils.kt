package com.lumi.app.presentation.detail

import com.lumi.app.R

private val extraTypeAliases = mapOf(
    "behindthescenes" to R.string.extra_type_behind_the_scenes,
    "behind-the-scenes" to R.string.extra_type_behind_the_scenes,
    "behind_the_scenes" to R.string.extra_type_behind_the_scenes,
    "behind the scene" to R.string.extra_type_behind_the_scenes,
    "behind the scenes" to R.string.extra_type_behind_the_scenes,
    "deleted" to R.string.extra_type_deleted_scenes,
    "deletedscene" to R.string.extra_type_deleted_scenes,
    "deleted-scene" to R.string.extra_type_deleted_scenes,
    "deleted_scene" to R.string.extra_type_deleted_scenes,
    "deleted scene" to R.string.extra_type_deleted_scenes,
    "deleted scenes" to R.string.extra_type_deleted_scenes,
    "interviews" to R.string.extra_type_interview,
    "interview" to R.string.extra_type_interview,
    "scenes" to R.string.extra_type_scene,
    "scene" to R.string.extra_type_scene,
    "samples" to R.string.extra_type_sample,
    "sample" to R.string.extra_type_sample,
    "shorts" to R.string.extra_type_short,
    "short" to R.string.extra_type_short,
    "featurettes" to R.string.extra_type_featurette,
    "featurette" to R.string.extra_type_featurette,
    "clips" to R.string.extra_type_clip,
    "clip" to R.string.extra_type_clip,
    "trailers" to R.string.trailers,
    "trailer" to R.string.trailers,
    "specials" to R.string.extra_type_special,
    "special-features" to R.string.extra_type_special,
    "special_features" to R.string.extra_type_special,
    "special features" to R.string.extra_type_special,
    "special" to R.string.extra_type_special,
    "bloopers" to R.string.extra_type_blooper,
    "blooper" to R.string.extra_type_blooper,
    "gag" to R.string.extra_type_gag_reel,
    "gagreel" to R.string.extra_type_gag_reel,
    "gag-reel" to R.string.extra_type_gag_reel,
    "gag_reel" to R.string.extra_type_gag_reel,
    "gag reel" to R.string.extra_type_gag_reel,
    "gag reels" to R.string.extra_type_gag_reel,
    "altending" to R.string.extra_type_alternate_ending,
    "alternateending" to R.string.extra_type_alternate_ending,
    "alternate-ending" to R.string.extra_type_alternate_ending,
    "alternate_ending" to R.string.extra_type_alternate_ending,
    "alternate ending" to R.string.extra_type_alternate_ending,
    "alternate endings" to R.string.extra_type_alternate_ending,
    "theme-song" to R.string.extra_type_theme_song,
    "theme_song" to R.string.extra_type_theme_song,
    "theme song" to R.string.extra_type_theme_song,
    "theme" to R.string.extra_type_theme_song,
    "theme-video" to R.string.extra_type_theme_video,
    "theme_video" to R.string.extra_type_theme_video,
    "theme video" to R.string.extra_type_theme_video,
    "theme-music" to R.string.extra_type_theme_music,
    "theme_music" to R.string.extra_type_theme_music,
    "theme music" to R.string.extra_type_theme_music,
    "backdrops" to R.string.extra_type_backdrop,
    "backdrop" to R.string.extra_type_backdrop,
    "extras" to R.string.extras,
    "extra" to R.string.extras,
    "other" to R.string.extras,
    "bonus" to R.string.extras,
    "bonuses" to R.string.extras,
)

internal fun isTrailerExtraType(value: String?): Boolean {
    return extraTypeAliases[normalizedExtraTypeKey(value)] == R.string.trailers
}

internal fun extraTypeStringRes(value: String?): Int {
    val normalized = normalizedExtraTypeKey(value) ?: return R.string.extras
    return extraTypeAliases[normalized] ?: R.string.extras
}

private fun normalizedExtraTypeKey(value: String?): String? {
    return value?.trim()?.lowercase()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotBlank() }
}
