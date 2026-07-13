package com.lumi.app.presentation.common

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lumi.app.R
import com.lumi.app.presentation.skin.LocalLumiSkin
import com.lumi.app.presentation.skin.SkinNavigationItem
import com.lumi.app.presentation.skin.navigationItems
import com.lumi.app.presentation.skin.navigationMaxVisibleItems
import com.lumi.app.presentation.skin.navigationPlacement
import com.lumi.app.presentation.theme.*

data class NavItem(
    val route: String,
    val icon: ImageVector,
    val labelResId: Int,
    val requiresAnimeLibrary: Boolean = false,
)

val bottomNavItems = listOf(
    NavItem("home", LucideIcons.Home, R.string.home),
    NavItem("movies", LucideIcons.Film, R.string.movies),
    NavItem("tv_shows", LucideIcons.Tv, R.string.tv_shows),
    NavItem("live_tv", LucideIcons.Radio, R.string.live_tv),
    NavItem("more", LucideIcons.LayoutGrid, R.string.more),
)

val allNavItems = listOf(
    NavItem("home", LucideIcons.Home, R.string.home),
    NavItem("movies", LucideIcons.Film, R.string.movies),
    NavItem("tv_shows", LucideIcons.Tv, R.string.tv_shows),
    NavItem("anime", LucideIcons.Sparkles, R.string.anime, requiresAnimeLibrary = true),
    NavItem("live_tv", LucideIcons.Radio, R.string.live_tv),
    NavItem("poster_wall", LucideIcons.LayoutGrid, R.string.poster_wall),
    NavItem("explore", LucideIcons.Compass, R.string.explore),
    NavItem("favorites", LucideIcons.Heart, R.string.favorites),
    NavItem("guide", LucideIcons.Calendar, R.string.schedule),
    NavItem("dvr", LucideIcons.CircleDot, R.string.dvr),
    NavItem("offline_downloads", LucideIcons.Film, R.string.offline_files),
    NavItem("collections", LucideIcons.Bookmark, R.string.collections),
    NavItem("playlists", LucideIcons.Bookmark, R.string.playlists),
    NavItem("agent", LucideIcons.Compass, R.string.agent),
)

val moreNavItem = NavItem("more", LucideIcons.LayoutGrid, R.string.more)

private val requiredLocalNavRoutes = setOf("anime", "offline_downloads")

@Composable
fun skinNavigationPlacement(): String {
    val placement = LocalLumiSkin.current.bundle.navigationPlacement("androidTablet")
    return when (placement) {
        "sidebar", "topTabs", "bottomTabs", "hidden" -> placement
        else -> "bottomTabs"
    }
}

@Composable
private fun schemaNavItems(hasAnime: Boolean): List<NavItem> {
    val skinItems = LocalLumiSkin.current.bundle.navigationItems("androidTablet")
        .mapNotNull { it.toNavItem() }
        .filter { !it.requiresAnimeLibrary || hasAnime }
    if (skinItems.isEmpty()) {
        return fallbackNavItems(hasAnime)
    }

    return mergeRequiredLocalNavItems(skinItems, hasAnime)
}

private fun mergeRequiredLocalNavItems(skinItems: List<NavItem>, hasAnime: Boolean): List<NavItem> {
    val routes = skinItems.map { it.route }.toSet()
    val requiredItems = allNavItems.filter {
        it.route in requiredLocalNavRoutes &&
            it.route !in routes &&
            (!it.requiresAnimeLibrary || hasAnime)
    }
    if (requiredItems.isEmpty()) return skinItems

    val merged = skinItems.toMutableList()
    requiredItems.forEach { item ->
        val collectionsIndex = merged.indexOfFirst { it.route == "collections" }
        if (collectionsIndex >= 0) {
            merged.add(collectionsIndex, item)
        } else {
            merged.add(item)
        }
    }
    return merged
}

private fun fallbackNavItems(hasAnime: Boolean): List<NavItem> {
    return allNavItems.filter {
        !it.requiresAnimeLibrary || hasAnime
    }
}

@Composable
private fun bottomVisibleNavItems(hasAnime: Boolean): Pair<List<NavItem>, List<NavItem>> {
    val items = schemaNavItems(hasAnime)
    val maxVisible = LocalLumiSkin.current.bundle.navigationMaxVisibleItems("androidTablet", 5).coerceAtLeast(2)
    val visibleCount = (maxVisible - 1).coerceAtLeast(1)
    return if (items.size <= maxVisible) {
        items to emptyList()
    } else {
        items.take(visibleCount) to items.drop(visibleCount)
    }
}

@Composable
fun computeRailItems(hasAnime: Boolean = false): Pair<List<NavItem>, List<NavItem>> {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val screenMaxItems = (screenHeightDp - 32) / 72
    val maxItems = minOf(
        screenMaxItems,
        LocalLumiSkin.current.bundle.navigationMaxVisibleItems("androidTablet", screenMaxItems),
    )
    val filteredItems = schemaNavItems(hasAnime)

    return remember(screenHeightDp, hasAnime, filteredItems, maxItems) {
        if (filteredItems.size <= maxItems) {
            filteredItems to emptyList()
        } else {
            val visibleCount = (maxItems - 1).coerceAtLeast(1)
            val visible = filteredItems.take(visibleCount)
            val overflow = filteredItems.drop(visibleCount)
            visible to overflow
        }
    }
}

@Composable
fun getMoreMenuItems(hasAnime: Boolean = false): List<NavItem> {
    return when (skinNavigationPlacement()) {
        "sidebar" -> computeRailItems(hasAnime).second
        "hidden" -> emptyList()
        else -> bottomVisibleNavItems(hasAnime).second
    }
}

@Composable
fun shouldUseNavigationRail(): Boolean {
    return LocalConfiguration.current.screenWidthDp >= 600
}

@Composable
fun BottomNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    hasAnime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (visibleItems, overflowItems) = bottomVisibleNavItems(hasAnime)
    val navigationItems = if (overflowItems.isEmpty()) visibleItems else visibleItems + moreNavItem
    val directRoutes = visibleItems.map { it.route }.toSet()
    val allRoutes = (visibleItems + overflowItems).map { it.route }.toSet()

    NavigationBar(
        modifier = modifier,
        containerColor = LumiSurface,
        contentColor = LumiOnSurface,
    ) {
        navigationItems.forEach { item ->
            val isSelected = isRouteSelected(currentRoute, item.route, directRoutes, allRoutes)
            val label = stringResource(item.labelResId)
            NavigationBarItem(
                selected = isSelected,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.semantics { contentDescription = label },
                icon = {
                    Icon(
                        item.icon,
                        contentDescription = label,
                    )
                },
                label = {
                    Text(label)
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = LumiPrimary,
                    selectedTextColor = LumiPrimary,
                    unselectedIconColor = LumiOnSurfaceVariant,
                    unselectedTextColor = LumiOnSurfaceVariant,
                    indicatorColor = LumiPrimary.copy(alpha = 0.12f),
                ),
            )
        }
    }
}

@Composable
fun NavRail(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    hasAnime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (visibleItems, overflowItems) = computeRailItems(hasAnime)
    val showMore = overflowItems.isNotEmpty()

    NavigationRail(
        modifier = modifier,
        containerColor = LumiSurface,
        contentColor = LumiOnSurface,
        header = { Spacer(modifier = Modifier) },
    ) {
        Spacer(modifier = Modifier.weight(1f))
        visibleItems.forEach { item ->
            val isSelected = isRouteSelected(
                currentRoute = currentRoute,
                itemRoute = item.route,
                directRoutes = visibleItems.map { it.route }.toSet(),
                allRoutes = (visibleItems + overflowItems).map { it.route }.toSet(),
            )
            val label = stringResource(item.labelResId)
            NavigationRailItem(
                selected = isSelected,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.semantics { contentDescription = label },
                icon = {
                    Icon(
                        item.icon,
                        contentDescription = label,
                    )
                },
                label = {
                    Text(label)
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = LumiPrimary,
                    selectedTextColor = LumiPrimary,
                    unselectedIconColor = LumiOnSurfaceVariant,
                    unselectedTextColor = LumiOnSurfaceVariant,
                    indicatorColor = LumiPrimary.copy(alpha = 0.12f),
                ),
            )
        }
        if (showMore) {
            val moreLabel = stringResource(moreNavItem.labelResId)
            val isMoreSelected = isRouteSelected(
                currentRoute = currentRoute,
                itemRoute = moreNavItem.route,
                directRoutes = visibleItems.map { it.route }.toSet(),
                allRoutes = (visibleItems + overflowItems).map { it.route }.toSet(),
            )
            NavigationRailItem(
                selected = isMoreSelected,
                onClick = { onNavigate(moreNavItem.route) },
                modifier = Modifier.semantics { contentDescription = moreLabel },
                icon = {
                    Icon(
                        moreNavItem.icon,
                        contentDescription = moreLabel,
                    )
                },
                label = {
                    Text(moreLabel)
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = LumiPrimary,
                    selectedTextColor = LumiPrimary,
                    unselectedIconColor = LumiOnSurfaceVariant,
                    unselectedTextColor = LumiOnSurfaceVariant,
                    indicatorColor = LumiPrimary.copy(alpha = 0.12f),
                ),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

private fun isRouteSelected(
    currentRoute: String,
    itemRoute: String,
    directRoutes: Set<String> = bottomNavItems.map { it.route }.toSet(),
    allRoutes: Set<String> = allNavItems.map { it.route }.toSet(),
): Boolean {
    if (currentRoute == itemRoute) return true
    if (itemRoute == "more") {
        val excludedRoutes = setOf("server_config", "login", "register", "search")
        val excludedPrefixes = listOf("movie/", "tv_show/", "player/", "collection/", "person/")
        if (currentRoute in excludedRoutes) return false
        if (excludedPrefixes.any { currentRoute.startsWith(it) }) return false
        if (currentRoute in directRoutes) return false
        if (currentRoute in allRoutes) return true
        return true
    }
    return false
}

private fun SkinNavigationItem.toNavItem(): NavItem? {
    val icon = when (icon) {
        "home" -> LucideIcons.Home
        "film" -> LucideIcons.Film
        "tv" -> LucideIcons.Tv
        "sparkles" -> LucideIcons.Sparkles
        "heart" -> LucideIcons.Heart
        "folder" -> LucideIcons.Bookmark
        "search" -> LucideIcons.Compass
        "radio" -> LucideIcons.Radio
        "calendar" -> LucideIcons.Calendar
        "record" -> LucideIcons.CircleDot
        "user" -> LucideIcons.Bookmark
        "settings" -> LucideIcons.LayoutGrid
        "shield" -> LucideIcons.LayoutGrid
        "grid" -> LucideIcons.LayoutGrid
        "compass" -> LucideIcons.Compass
        "bookmark" -> LucideIcons.Bookmark
        "fileText" -> LucideIcons.Bookmark
        "bot" -> LucideIcons.Compass
        "more" -> LucideIcons.LayoutGrid
        else -> LucideIcons.LayoutGrid
    }
    val labelRes = when (route) {
        "home" -> R.string.home
        "movies" -> R.string.movies
        "tv_shows" -> R.string.tv_shows
        "anime" -> R.string.anime
        "live_tv" -> R.string.live_tv
        "poster_wall" -> R.string.poster_wall
        "explore" -> R.string.explore
        "search" -> R.string.search
        "favorites" -> R.string.favorites
        "guide" -> R.string.schedule
        "dvr" -> R.string.dvr
        "offline_downloads" -> R.string.offline_files
        "collections" -> R.string.collections
        "playlists" -> R.string.playlists
        "agent" -> R.string.agent
        "profile" -> R.string.profile
        else -> return null
    }
    return NavItem(route = route, icon = icon, labelResId = labelRes, requiresAnimeLibrary = route == "anime")
}
