package com.lumi.app.presentation.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object ServerConfig : Screen("server_config")

    data object Login : Screen("login")
    data object Register : Screen("register")

    data object Home : Screen("home")
    data object Movies : Screen("movies")
    data object TvShows : Screen("tv_shows")
    data object Anime : Screen("anime")
    data object LiveTv : Screen("live_tv")
    data object PosterWall : Screen("poster_wall")
    data object Search : Screen("search")
    data object Favorites : Screen("favorites")
    data object Collections : Screen("collections")
    data object Playlists : Screen("playlists")
    data object Profile : Screen("profile")

    // EPG / DVR / Explore / Agent
    data object EpgGuide : Screen("guide")
    data object Dvr : Screen("dvr")
    data object OfflineDownloads : Screen("offline_downloads")
    data object Explore : Screen("explore")
    data object Agent : Screen("agent")
    data object MovieDetail : Screen("movie/{id}") {
        fun createRoute(id: String) = "movie/$id"
    }
    data object TvShowDetail : Screen("tv_show/{id}") {
        fun createRoute(id: String) = "tv_show/$id"
    }
    data object CollectionDetail : Screen("collection/{id}") {
        fun createRoute(id: String) = "collection/$id"
    }
    data object PersonDetail : Screen("person/{id}") {
        fun createRoute(id: String) = "person/$id"
    }

    data object Player : Screen("player/{type}/{id}?fileId={fileId}&position={position}&audioTrack={audioTrack}&subtitleTrack={subtitleTrack}&playbackSpeed={playbackSpeed}&isExtra={isExtra}&noProgress={noProgress}") {
        fun createRoute(
            type: String,
            id: String,
            fileId: String? = null,
            position: Double? = null,
            audioTrack: Int? = null,
            subtitleTrack: Int? = null,
            playbackSpeed: Double? = null,
            isExtra: Boolean = false,
            noProgress: Boolean = false,
        ): String {
            val params = buildList {
                fileId?.let { add("fileId=${Uri.encode(it)}") }
                position?.let { add("position=$it") }
                audioTrack?.let { add("audioTrack=$it") }
                subtitleTrack?.let { add("subtitleTrack=$it") }
                playbackSpeed?.let { add("playbackSpeed=$it") }
                if (isExtra) add("isExtra=1")
                if (noProgress) add("noProgress=1")
            }
            val baseRoute = "player/${Uri.encode(type)}/${Uri.encode(id)}"
            return if (params.isEmpty()) baseRoute else "$baseRoute?${params.joinToString("&")}"
        }
    }
    data object LivePlayer : Screen("player/live/{id}") {
        fun createRoute(id: String) = "player/live/$id"
    }

    data object Admin : Screen("admin")
    data object AdminLibraries : Screen("admin/libraries")
    data object AdminUsers : Screen("admin/users")
    data object AdminSettings : Screen("admin/settings")
    data object AdminDownloads : Screen("admin/downloads")
    data object AdminScheduler : Screen("admin/scheduler")
    data object AdminLogs : Screen("admin/logs")
    data object AdminLiveTv : Screen("admin/live_tv")
}
