package com.lumi.app.presentation.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.lumi.app.presentation.agent.AgentScreen
import com.lumi.app.presentation.anime.AnimeScreen
import com.lumi.app.presentation.auth.LoginScreen
import com.lumi.app.presentation.auth.RegisterScreen
import com.lumi.app.presentation.browse.MoviesScreen
import com.lumi.app.presentation.browse.TvShowsScreen
import com.lumi.app.presentation.collections.CollectionDetailScreen
import com.lumi.app.presentation.collections.CollectionsScreen
import com.lumi.app.presentation.common.BottomNavBar
import com.lumi.app.presentation.common.NavRail
import com.lumi.app.presentation.common.SearchOverlay
import com.lumi.app.presentation.common.skinNavigationPlacement
import com.lumi.app.presentation.detail.MovieDetailScreen
import com.lumi.app.presentation.detail.TvShowDetailScreen
import com.lumi.app.presentation.dvr.DvrScreen
import com.lumi.app.presentation.explore.ExploreScreen
import com.lumi.app.presentation.favorites.FavoritesScreen
import com.lumi.app.presentation.home.HomeSkinSurface
import com.lumi.app.presentation.home.HomeScreen
import com.lumi.app.presentation.livetv.LivePlayerScreen
import com.lumi.app.presentation.livetv.LiveTvScreen
import com.lumi.app.presentation.more.MoreScreen
import com.lumi.app.presentation.offline.OfflineDownloadsScreen
import com.lumi.app.presentation.person.PersonDetailScreen
import com.lumi.app.presentation.player.PlayerScreen
import com.lumi.app.presentation.playlists.PlaylistsScreen
import com.lumi.app.presentation.posterwall.PosterWallScreen
import com.lumi.app.presentation.schedule.ScheduleScreen
import com.lumi.app.presentation.search.SearchScreen
import com.lumi.app.presentation.server.ServerConfigScreen
import com.lumi.app.presentation.skin.FeatureSkinSurface
import com.lumi.app.presentation.skin.LocalLumiSkin
import com.lumi.app.presentation.skin.featureSurfaceEnabled
import com.lumi.app.presentation.skin.homeSurfaceEnabled
import com.lumi.app.presentation.theme.LumiBackground

private val HIDDEN_BOTTOM_NAV_ROUTES = setOf(
    Screen.ServerConfig.route,
    Screen.Login.route,
    Screen.Register.route,
    Screen.Player.route,
    Screen.LivePlayer.route,
)

@Composable
fun LumiNavGraph(
    navController: NavHostController,
    startDestination: String,
    hasAnime: Boolean = false,
) {
    fun navigateToDetail(type: String, id: String) {
        when (type.uppercase()) {
            "MOVIE" -> navController.navigate(Screen.MovieDetail.createRoute(id))
            "TV_SHOW", "SERIES" -> navController.navigate(Screen.TvShowDetail.createRoute(id))
            else -> navController.navigate(Screen.MovieDetail.createRoute(id))
        }
    }

    fun bottomNavNavigate(route: String) {
        if (route == navController.currentDestination?.route) return
        navController.navigate(route) {
            popUpTo(Screen.Home.route) {
                inclusive = (route == Screen.Home.route)
            }
            launchSingleTop = true
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ""
    val showNav = currentRoute !in HIDDEN_BOTTOM_NAV_ROUTES
    val navigationPlacement = skinNavigationPlacement()
    val showSkinNavigation = showNav && navigationPlacement != "hidden"

    var isSearchOverlayVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showSkinNavigation && navigationPlacement == "sidebar") {
                NavRail(
                    currentRoute = currentRoute,
                    onNavigate = ::bottomNavNavigate,
                    hasAnime = hasAnime,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
            if (showSkinNavigation && navigationPlacement == "topTabs") {
                BottomNavBar(
                    currentRoute = currentRoute,
                    onNavigate = ::bottomNavNavigate,
                    hasAnime = hasAnime,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = {
                        fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 12 }
                    },
                    exitTransition = {
                        fadeOut(tween(200))
                    },
                    popEnterTransition = {
                        fadeIn(tween(300))
                    },
                    popExitTransition = {
                        fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 12 }
                    },
                ) {
                    composable(Screen.ServerConfig.route) {
                        ServerConfigScreen(
                            onConfigured = {
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(Screen.ServerConfig.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Screen.Login.route) {
                        LoginScreen(
                            onLoginSuccess = {
                                navController.navigate(Screen.Home.route) {
                                    popUpTo(Screen.Login.route) { inclusive = true }
                                }
                            },
                            onNavigateToRegister = {
                                navController.navigate(Screen.Register.route)
                            },
                        )
                    }

                    composable(Screen.Register.route) {
                        RegisterScreen(
                            onRegisterSuccess = {
                                navController.navigate(Screen.Home.route) {
                                    popUpTo(Screen.Login.route) { inclusive = true }
                                }
                            },
                            onNavigateToLogin = {
                                navController.popBackStack()
                            },
                        )
                    }

                    composable(Screen.Home.route) {
                        val useSkinHome = LocalLumiSkin.current.bundle.homeSurfaceEnabled()
                        val onMovieDetail: (String) -> Unit = { id ->
                            navController.navigate(Screen.MovieDetail.createRoute(id))
                        }
                        val onTvShowDetail: (String) -> Unit = { id ->
                            navController.navigate(Screen.TvShowDetail.createRoute(id))
                        }
                        val onPlayer: (String, String) -> Unit = { type, id ->
                            navController.navigate(Screen.Player.createRoute(type, id))
                        }
                        val onLivePlayer: (String) -> Unit = { channelId ->
                            navController.navigate(Screen.LivePlayer.createRoute(channelId))
                        }
                        if (useSkinHome) {
                            HomeSkinSurface(
                                onNavigateToMovieDetail = onMovieDetail,
                                onNavigateToTvShowDetail = onTvShowDetail,
                                onNavigateToPlayer = onPlayer,
                                onNavigateToLivePlayer = onLivePlayer,
                            )
                        } else {
                            HomeScreen(
                                onNavigateToMovieDetail = onMovieDetail,
                                onNavigateToTvShowDetail = onTvShowDetail,
                                onNavigateToPlayer = onPlayer,
                                onNavigateToLivePlayer = onLivePlayer,
                            )
                        }
                    }

                    composable(Screen.Movies.route) {
                        MoviesScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onMovieClick = { id -> navController.navigate(Screen.MovieDetail.createRoute(id)) },
                            onNavigateToCollections = { bottomNavNavigate(Screen.Collections.route) },
                            onNavigateToFavorites = { bottomNavNavigate(Screen.Favorites.route) },
                            onSearchClick = { isSearchOverlayVisible = true },
                            onSettingsClick = { navController.navigate(Screen.ServerConfig.route) },
                        )
                    }

                    composable(Screen.TvShows.route) {
                        TvShowsScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onTvShowClick = { id -> navController.navigate(Screen.TvShowDetail.createRoute(id)) },
                            onNavigateToFavorites = { bottomNavNavigate(Screen.Favorites.route) },
                            onSearchClick = { isSearchOverlayVisible = true },
                            onSettingsClick = { navController.navigate(Screen.ServerConfig.route) },
                        )
                    }

                    composable(Screen.Anime.route) {
                        AnimeScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onMovieClick = { id -> navController.navigate(Screen.MovieDetail.createRoute(id)) },
                            onTvShowClick = { id -> navController.navigate(Screen.TvShowDetail.createRoute(id)) },
                        )
                    }

                    composable(Screen.Search.route) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("search", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "search", client = "androidTablet")
                        } else {
                            SearchScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onItemClick = { type, id -> navigateToDetail(type, id) },
                            )
                        }
                    }

                    composable(Screen.Favorites.route) {
                        FavoritesScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onItemClick = { type, id -> navigateToDetail(type, id) },
                        )
                    }

                    composable(Screen.Collections.route) {
                        CollectionsScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onCollectionClick = { id ->
                                navController.navigate(Screen.CollectionDetail.createRoute(id))
                            },
                        )
                    }

                    composable(
                        route = Screen.CollectionDetail.route,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) {
                        CollectionDetailScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onMovieClick = { id -> navController.navigate(Screen.MovieDetail.createRoute(id)) },
                        )
                    }

                    composable(Screen.LiveTv.route) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("liveTv", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "liveTv", client = "androidTablet")
                        } else {
                            LiveTvScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onChannelClick = { channelId ->
                                    navController.navigate(Screen.LivePlayer.createRoute(channelId))
                                },
                            )
                        }
                    }

                    composable(Screen.PosterWall.route) {
                        PosterWallScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onItemClick = { type, id -> navigateToDetail(type, id) },
                        )
                    }

                    composable(Screen.Explore.route) {
                        ExploreScreen(
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }

                    composable(Screen.EpgGuide.route) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("epgGuide", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "epgGuide", client = "androidTablet")
                        } else {
                            ScheduleScreen(
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(Screen.Dvr.route) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("dvr", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "dvr", client = "androidTablet")
                        } else {
                            DvrScreen(
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }

                    composable(Screen.OfflineDownloads.route) {
                        OfflineDownloadsScreen(
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }

                    composable(Screen.Playlists.route) {
                        PlaylistsScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onItemClick = { type, id -> navigateToDetail(type, id) },
                        )
                    }

                    // === AI Agent ===
                    composable(Screen.Agent.route) {
                        AgentScreen(
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }

                    composable("more") {
                        MoreScreen(
                            onNavigate = { route -> bottomNavNavigate(route) },
                            hasAnime = hasAnime,
                        )
                    }

                    composable(
                        route = Screen.MovieDetail.route,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) {
                        MovieDetailScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onPlayClick = { type, id, fileId, position, audioTrack, subtitleTrack, playbackSpeed, isExtra ->
                                navController.navigate(
                                    Screen.Player.createRoute(
                                        type = type,
                                        id = id,
                                        fileId = fileId,
                                        position = position,
                                        audioTrack = audioTrack,
                                        subtitleTrack = subtitleTrack,
                                        playbackSpeed = playbackSpeed,
                                        isExtra = isExtra,
                                        noProgress = isExtra,
                                    ),
                                )
                            },
                            onPersonClick = { id ->
                                navController.navigate(Screen.PersonDetail.createRoute(id))
                            },
                            onSimilarClick = { id ->
                                navController.navigate(Screen.MovieDetail.createRoute(id))
                            },
                            onCollectionClick = { id ->
                                navController.navigate(Screen.CollectionDetail.createRoute(id))
                            },
                            onDeleteSuccess = {
                                navController.navigate(Screen.Movies.route) {
                                    popUpTo(Screen.Home.route) { inclusive = false }
                                }
                            },
                        )
                    }

                    composable(
                        route = Screen.TvShowDetail.route,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) {
                        TvShowDetailScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onPlayEpisode = { type, id, fileId, position, audioTrack, subtitleTrack, playbackSpeed, isExtra ->
                                navController.navigate(
                                    Screen.Player.createRoute(
                                        type = type,
                                        id = id,
                                        fileId = fileId,
                                        position = position,
                                        audioTrack = audioTrack,
                                        subtitleTrack = subtitleTrack,
                                        playbackSpeed = playbackSpeed,
                                        isExtra = isExtra,
                                        noProgress = isExtra,
                                    ),
                                )
                            },
                            onPersonClick = { id ->
                                navController.navigate(Screen.PersonDetail.createRoute(id))
                            },
                            onSimilarClick = { id ->
                                navController.navigate(Screen.TvShowDetail.createRoute(id))
                            },
                            onDeleteSuccess = {
                                navController.navigate(Screen.TvShows.route) {
                                    popUpTo(Screen.Home.route) { inclusive = false }
                                }
                            },
                        )
                    }

                    composable(
                        route = Screen.PersonDetail.route,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) {
                        PersonDetailScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onMovieClick = { id -> navController.navigate(Screen.MovieDetail.createRoute(id)) },
                            onTvShowClick = { id -> navController.navigate(Screen.TvShowDetail.createRoute(id)) },
                        )
                    }

                    composable(
                        route = Screen.Player.route,
                        arguments = listOf(
                            navArgument("type") { type = NavType.StringType },
                            navArgument("id") { type = NavType.StringType },
                            navArgument("fileId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("position") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("audioTrack") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("subtitleTrack") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("playbackSpeed") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("isExtra") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("noProgress") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                        ),
                    ) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("player", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "player", client = "androidTablet")
                        } else {
                            PlayerScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onPlayNextEpisode = { type, id ->
                                    navController.navigate(Screen.Player.createRoute(type, id)) {
                                        popUpTo(Screen.Player.route) { inclusive = true }
                                    }
                                },
                            )
                        }
                    }

                    composable(
                        route = Screen.LivePlayer.route,
                        arguments = listOf(
                            navArgument("id") { type = NavType.StringType },
                        ),
                    ) {
                        if (LocalLumiSkin.current.bundle.featureSurfaceEnabled("player", "androidTablet")) {
                            FeatureSkinSurface(surfaceId = "player", client = "androidTablet")
                        } else {
                            LivePlayerScreen(
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }
                }  // NavHost

                SearchOverlay(
                    visible = isSearchOverlayVisible,
                    onDismiss = { isSearchOverlayVisible = false },
                    onItemClick = { type, id ->
                        isSearchOverlayVisible = false
                        navigateToDetail(type, id)
                    },
                )
            }  // Box (content area)

            if (showSkinNavigation && navigationPlacement == "bottomTabs") {
                BottomNavBar(
                    currentRoute = currentRoute,
                    onNavigate = ::bottomNavNavigate,
                    hasAnime = hasAnime,
                )
            }
            }  // Column
        }  // Row
    }  // Box
}
