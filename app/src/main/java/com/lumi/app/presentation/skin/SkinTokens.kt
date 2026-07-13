package com.lumi.app.presentation.skin

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

@Serializable
data class SkinColorTokens(
    val background: String,
    val surface: String,
    val elevatedSurface: String,
    val accent: String,
    val textPrimary: String,
    val textSecondary: String,
    val focusRing: String,
    val danger: String,
    val success: String,
)

@Serializable
data class SkinRadiusTokens(
    val card: Int,
    val poster: Int,
    val button: Int,
    val sheet: Int,
)

@Serializable
data class SkinSpacingTokens(
    val xs: Int,
    val sm: Int,
    val md: Int,
    val lg: Int,
    val xl: Int,
    val safeAreaHorizontal: Int,
)

@Serializable
data class SkinTypographyTokens(
    val fontFamily: String,
    val fontScale: Float,
    val titleWeight: String,
    val bodyWeight: String,
)

@Serializable
data class SkinMotionTokens(
    val focusScale: Float,
    val transitionMs: Int,
    val animationIntensity: String,
    val reduceTransparency: Boolean,
)

@Serializable
data class SkinTokens(
    val color: SkinColorTokens,
    val radius: SkinRadiusTokens,
    val spacing: SkinSpacingTokens,
    val typography: SkinTypographyTokens,
    val motion: SkinMotionTokens,
    val density: String,
) {
    fun isRuntimeValid(): Boolean =
        color.allColorsAreValid()
            && listOf(radius.card, radius.poster, radius.button, radius.sheet).all { it in 0..64 }
            && listOf(spacing.xs, spacing.sm, spacing.md, spacing.lg, spacing.xl, spacing.safeAreaHorizontal).all { it in 0..240 }
            && typography.fontFamily in SupportedFontFamilies
            && typography.fontScale in 0.85f..1.3f
            && typography.titleWeight in SupportedTitleWeights
            && typography.bodyWeight in SupportedBodyWeights
            && motion.focusScale in 1.0f..1.12f
            && motion.transitionMs in 0..450
            && motion.animationIntensity in SupportedAnimationIntensities
            && density in SupportedDensities

    companion object {
        val BuiltInDefault = SkinTokens(
            color = SkinColorTokens(
                background = "#09090B",
                surface = "#18181B",
                elevatedSurface = "#27272A",
                accent = "#E5A00D",
                textPrimary = "#FAFAFA",
                textSecondary = "#A1A1AA",
                focusRing = "#FDE68A",
                danger = "#EF4444",
                success = "#22C55E",
            ),
            radius = SkinRadiusTokens(card = 12, poster = 10, button = 8, sheet = 16),
            spacing = SkinSpacingTokens(xs = 4, sm = 8, md = 16, lg = 24, xl = 40, safeAreaHorizontal = 72),
            typography = SkinTypographyTokens(fontFamily = "system", fontScale = 1f, titleWeight = "semibold", bodyWeight = "regular"),
            motion = SkinMotionTokens(focusScale = 1.06f, transitionMs = 180, animationIntensity = "standard", reduceTransparency = false),
            density = "comfortable",
        )
    }
}

@Serializable
data class SkinFallback(
    val used: Boolean,
    val skinId: String? = null,
    val reason: String? = null,
)

data class SkinNavigationItem(
    val id: String,
    val labelKey: String,
    val icon: String,
    val route: String,
    val enabled: Boolean,
    val platforms: List<String> = emptyList(),
    val requiredCapabilities: List<String> = emptyList(),
)

@Serializable
data class ResolvedSkinBundle(
    val schemaVersion: Int,
    val bundleId: String,
    val bundleVersion: String,
    val schemaHash: String,
    val contractVersion: Int,
    val client: String,
    val deviceClass: String,
    val sourceSkinId: String,
    val requiredCapabilities: List<String>,
    val capabilities: List<String>,
    val fallback: SkinFallback,
    val tokens: SkinTokens,
    val navigation: JsonElement = JsonObject(emptyMap()),
    val surfaces: Map<String, JsonElement> = emptyMap(),
) {
    fun isRuntimeValid(expectedClient: String, expectedDeviceClass: String): Boolean =
        schemaVersion == 1
            && contractVersion == 1
            && client == expectedClient
            && deviceClass == expectedDeviceClass
            && schemaHash.isValidSkinSchemaHash()
            && bundleId.isNotBlank()
            && bundleVersion.isNotBlank()
            && sourceSkinId.isNotBlank()
            && surfaces.isNotEmpty()
            && tokens.isRuntimeValid()
            && requiredCapabilities.all { capabilities.contains(it) }

    companion object {
        fun builtIn(client: String, deviceClass: String): ResolvedSkinBundle {
            val capabilities = defaultCapabilities(client)
            val placement = defaultNavigationPlacement(client)
            val requiredCapabilities = listOf(navigationCapabilityForPlacement(placement)) +
                capabilities.filterNot { it.startsWith("navigation.") }
            return ResolvedSkinBundle(
                schemaVersion = 1,
                bundleId = "com.lumi.skin.default",
                bundleVersion = "1.0.0",
                schemaHash = "sha256-${"0".repeat(64)}",
                contractVersion = 1,
                client = client,
                deviceClass = deviceClass,
                sourceSkinId = "com.lumi.skin.default",
                requiredCapabilities = requiredCapabilities,
                capabilities = capabilities,
                fallback = SkinFallback(used = true, skinId = "com.lumi.skin.default", reason = "built-in client fallback"),
                tokens = SkinTokens.BuiltInDefault,
                navigation = builtInNavigation(client),
                surfaces = mapOf(
                    "home" to buildJsonObject {
                        put("surface", "home")
                        put("kind", "presentation")
                        put("layout", "verticalFeed")
                        put("nodes", JsonArray(emptyList()))
                    },
                ),
            )
        }

        fun defaultCapabilities(client: String): List<String> {
            val navigation = if (client == "androidTablet") {
                listOf(
                    "navigation.sidebar.v1",
                    "navigation.topTabs.v1",
                    "navigation.bottomTabs.v1",
                    "navigation.hidden.v1",
                )
            } else {
                listOf(
                    "navigation.sidebar.v1",
                    "navigation.topTabs.v1",
                    "navigation.hidden.v1",
                )
            }
            val feature = when (client) {
                "appleTv", "androidTv" -> listOf(
                    "feature.search.resultsWithFilterSheet.v1",
                    "feature.liveTv.channelTimeline.v1",
                    "feature.epgGuide.channelTimeline.v1",
                    "feature.dvr.tabbedRows.v1",
                    "feature.player.fullScreenOverlay.v1",
                )
                else -> listOf(
                    "feature.search.filterSidebarWithGrid.v1",
                    "feature.liveTv.masterDetail.v1",
                    "feature.epgGuide.channelTimeline.v1",
                    "feature.dvr.masterDetail.v1",
                    "feature.player.overlayControls.v1",
                )
            }
            return listOf(
                *navigation.toTypedArray(),
                "surface.home.verticalFeed.v1",
                "component.hero.v1",
                "component.hero.cinematicBackdrop.v1",
                "component.rail.v1",
                *feature.toTypedArray(),
            )
        }

        private fun builtInNavigation(client: String): JsonObject {
            val placement = defaultNavigationPlacement(client)
            val items = listOf(
                navigationItem("home", "nav.home", "home", "route", "routeId", "home"),
                navigationItem("movies", "nav.movies", "film", "surface", "surfaceId", "movies"),
                navigationItem("tv-shows", "nav.tvShows", "tv", "surface", "surfaceId", "tvShows"),
                navigationItem("anime", "nav.anime", "sparkles", "surface", "surfaceId", "anime"),
                navigationItem("live-tv", "nav.liveTv", "radio", "route", "routeId", "liveTv"),
                navigationItem("search", "nav.search", "search", "route", "routeId", "search"),
                navigationItem("poster-wall", "nav.posterWall", "grid", "route", "routeId", "posterWall", listOf("web", "androidTv", "ipad", "androidTablet")),
                navigationItem("explore", "nav.explore", "compass", "route", "routeId", "explore"),
                navigationItem("favorites", "nav.favorites", "heart", "route", "routeId", "favorites"),
                navigationItem("guide", "nav.schedule", "calendar", "route", "routeId", "epgGuide"),
                navigationItem("dvr", "nav.dvr", "record", "route", "routeId", "dvr"),
                navigationItem("offline-downloads", "nav.offlineDownloads", "fileText", "route", "routeId", "offlineDownloads", listOf("androidTablet")),
                navigationItem("collections", "nav.collections", "bookmark", "surface", "surfaceId", "collections"),
                navigationItem("agent", "nav.agent", "bot", "route", "routeId", "agent"),
                navigationItem("profile", "nav.profile", "user", "route", "routeId", "profile"),
                navigationItem("admin", "nav.admin", "shield", "adminRoute", "routeId", "system", listOf("web")),
            ).filter { item ->
                val platforms = (item["platforms"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
                platforms.isEmpty() || platforms.contains(client)
            }

            return buildJsonObject {
                put("placement", buildJsonObject { put(client, placement) })
                put("chrome", buildJsonObject {
                    put(client, buildJsonObject {
                        put("component", if (client == "androidTablet") "tabBar" else "navigationBar")
                        put("variant", if (client == "androidTablet") "bottom" else "sidebar")
                        put("props", buildJsonObject {
                            put("maxVisibleItems", if (client == "androidTablet") 5 else 8)
                            put("overflowItem", "more")
                        })
                    })
                })
                put("items", JsonArray(items))
            }
        }

        private fun defaultNavigationPlacement(client: String): String =
            if (client == "androidTablet") "bottomTabs" else "sidebar"

        private fun navigationCapabilityForPlacement(placement: String): String =
            "navigation.$placement.v1"

        private fun navigationItem(
            id: String,
            labelKey: String,
            icon: String,
            targetType: String,
            targetKey: String,
            targetId: String,
            platforms: List<String> = emptyList(),
        ): JsonObject = buildJsonObject {
            put("id", id)
            put("labelKey", labelKey)
            put("icon", icon)
            put("target", buildJsonObject {
                put("type", targetType)
                put(targetKey, targetId)
            })
            put("enabled", true)
            if (platforms.isNotEmpty()) {
                put("platforms", JsonArray(platforms.map(::JsonPrimitive)))
            }
        }
    }
}

@Serializable
data class SkinComponentConfiguration(
    val type: String,
    val id: String,
    val variant: String,
    val props: JsonObject? = null,
)

@Serializable
data class SkinComponentRendererFixture(
    val id: String,
    val targetClients: List<String>,
    val component: SkinComponentConfiguration,
    val data: JsonObject,
    val snapshot: SkinComponentRenderSnapshot,
)

@Serializable
data class SkinComponentRenderSnapshot(
    val type: String,
    val variant: String,
    val role: String,
    val itemCount: Int,
    val primaryText: String? = null,
    val actionCount: Int? = null,
    val tabCount: Int? = null,
    val fallbackUsed: Boolean,
    val supportsFocus: Boolean,
)

@Serializable
data class SkinSurfaceNodeConfiguration(
    val id: String,
    val type: String,
    val variant: String,
    val titleKey: String? = null,
    val dataSource: String? = null,
    val limit: Int? = null,
    val component: SkinComponentConfiguration? = null,
    val requiredCapabilities: List<String> = emptyList(),
)

@Serializable
data class SkinPresentationSurfaceConfiguration(
    val surface: String,
    val kind: String,
    val layout: String,
    val enabledForClient: Boolean? = null,
    val requiredCapabilities: List<String> = emptyList(),
    val nodes: List<SkinSurfaceNodeConfiguration> = emptyList(),
)

@Serializable
data class SkinRendererImage(
    val url: String,
    val kind: String,
    val alt: String? = null,
)

@Serializable
data class SkinSurfaceRenderMediaItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val progress: Double? = null,
    val image: SkinRendererImage? = null,
    val backdropImage: SkinRendererImage? = null,
    val logoImage: SkinRendererImage? = null,
    val badges: List<String> = emptyList(),
)

@Serializable
data class SkinSurfaceRenderData(
    val titles: Map<String, String> = emptyMap(),
    val dataSources: Map<String, List<SkinSurfaceRenderMediaItem>> = emptyMap(),
)

@Serializable
data class SkinSurfaceNodeRenderSnapshot(
    val id: String,
    val type: String,
    val variant: String,
    val dataSource: String? = null,
    val limit: Int? = null,
    val itemCount: Int,
    val primaryText: String? = null,
    val fallbackUsed: Boolean,
    val supportsFocus: Boolean,
)

@Serializable
data class SkinSurfaceRendererSnapshot(
    val surface: String,
    val layout: String,
    val enabledForClient: Boolean,
    val nodeCount: Int,
    val fallbackUsed: Boolean,
    val renderedNodes: List<SkinSurfaceNodeRenderSnapshot>,
)

@Serializable
data class SkinSurfaceRendererFixture(
    val id: String,
    val targetClients: List<String>,
    val surface: SkinPresentationSurfaceConfiguration,
    val data: SkinSurfaceRenderData,
    val snapshot: SkinSurfaceRendererSnapshot,
)

@Serializable
data class SkinFeatureWidgetConfiguration(
    val widget: String,
    val variant: String? = null,
    val props: JsonObject? = null,
    val groups: List<String> = emptyList(),
    val options: List<String> = emptyList(),
    val items: List<String> = emptyList(),
    val pageSize: Int? = null,
    val sections: List<String> = emptyList(),
    val resource: String? = null,
)

@Serializable
data class SkinFeatureSurfaceConfiguration(
    val surface: String,
    val kind: String,
    val feature: String,
    val enabledForClient: Boolean? = null,
    val layout: Map<String, String> = emptyMap(),
    val requiredCapabilities: List<String> = emptyList(),
    val regions: Map<String, SkinFeatureWidgetConfiguration> = emptyMap(),
)

@Serializable
data class SkinFeaturePerformanceBudget(
    val maxRegions: Int,
    val virtualized: Boolean,
    val resultPageSize: Int? = null,
    val timelineHourWindow: Int? = null,
    val listRegionCount: Int? = null,
    val listVirtualized: Boolean? = null,
    val autoHideMs: Int? = null,
)

@Serializable
data class SkinFeatureRegionSnapshot(
    val id: String,
    val widget: String,
    val variant: String,
    val role: String,
    val itemCount: Int,
    val propCount: Int,
    val fallbackUsed: Boolean,
    val businessOwned: Boolean,
)

@Serializable
data class SkinFeatureRendererSnapshot(
    val surface: String,
    val feature: String,
    val layout: String,
    val enabledForClient: Boolean,
    val controller: String,
    val focusPolicy: String,
    val regionCount: Int,
    val businessRulesLocked: Boolean,
    val performanceBudget: SkinFeaturePerformanceBudget,
    val fallbackUsed: Boolean,
    val renderedRegions: List<SkinFeatureRegionSnapshot>,
)

@Serializable
data class SkinFeatureRendererFixture(
    val id: String,
    val targetClients: List<String>,
    val surface: SkinFeatureSurfaceConfiguration,
    val snapshots: Map<String, SkinFeatureRendererSnapshot>,
)

object SkinPresentationSurfaceRenderer {
    private val surfaceJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun homeSurface(bundle: ResolvedSkinBundle): SkinPresentationSurfaceConfiguration? {
        val element = bundle.surfaces["home"] ?: return null
        return runCatching {
            surfaceJson.decodeFromJsonElement<SkinPresentationSurfaceConfiguration>(element)
        }.getOrNull()
    }

    fun isHomeSurfaceEnabled(bundle: ResolvedSkinBundle): Boolean {
        val surface = homeSurface(bundle) ?: return false
        return surface.surface == "home" &&
            surface.kind == "presentation" &&
            surface.layout == "verticalFeed" &&
            surface.enabledForClient == true &&
            surface.nodes.isNotEmpty()
    }

    fun describe(
        surface: SkinPresentationSurfaceConfiguration,
        data: SkinSurfaceRenderData = SkinSurfaceRenderData(),
    ): SkinSurfaceRendererSnapshot {
        val renderedNodes = surface.nodes.map { node ->
            val component = node.component ?: SkinComponentConfiguration(node.type, node.id, node.variant)
            val componentSnapshot = SkinPresentationComponentRenderer.describe(component, renderDataForNode(node, data))
            SkinSurfaceNodeRenderSnapshot(
                id = node.id,
                type = componentSnapshot.type,
                variant = componentSnapshot.variant,
                dataSource = node.dataSource,
                limit = node.limit,
                itemCount = componentSnapshot.itemCount,
                primaryText = componentSnapshot.primaryText,
                fallbackUsed = componentSnapshot.fallbackUsed,
                supportsFocus = componentSnapshot.supportsFocus,
            )
        }

        return SkinSurfaceRendererSnapshot(
            surface = surface.surface,
            layout = surface.layout,
            enabledForClient = surface.enabledForClient == true,
            nodeCount = surface.nodes.size,
            fallbackUsed = renderedNodes.any { it.fallbackUsed },
            renderedNodes = renderedNodes,
        )
    }

    private fun renderDataForNode(node: SkinSurfaceNodeConfiguration, data: SkinSurfaceRenderData): JsonObject {
        val items = node.dataSource?.let { data.dataSources[it].orEmpty() }.orEmpty().take(node.limit ?: Int.MAX_VALUE)
        val title = node.titleKey?.let { data.titles[it] }
        val firstItem = items.firstOrNull()
        return buildJsonObject {
            when (node.type) {
                "rail", "grid" -> {
                    put("title", title ?: node.id)
                    put("items", JsonArray(items.map { it.toJsonObject() }))
                }
                "hero", "detailHeader" -> {
                    put("title", firstItem?.title ?: title ?: node.id)
                    firstItem?.subtitle?.let { put("subtitle", it) }
                }
                "sectionHeader" -> put("title", title ?: node.id)
                else -> put("title", title ?: firstItem?.title ?: node.id)
            }
        }
    }

    private fun SkinSurfaceRenderMediaItem.toJsonObject(): JsonObject = buildJsonObject {
        put("id", id)
        put("title", title)
        subtitle?.let { put("subtitle", it) }
    }
}

object SkinFeatureSurfaceController {
    private val surfaceJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val controllerBySurface = mapOf(
        "search" to "SearchFeatureController",
        "liveTv" to "LiveTvFeatureController",
        "epgGuide" to "LiveTvFeatureController",
        "dvr" to "DvrFeatureController",
        "player" to "PlayerFeatureController",
    )

    private val featureBySurface = mapOf(
        "search" to "search",
        "liveTv" to "liveTvGuide",
        "epgGuide" to "liveTvGuide",
        "dvr" to "dvr",
        "player" to "player",
    )

    private val defaultVariants = mapOf(
        "SearchInput" to "large",
        "FilterPanel" to "groupedFacets",
        "SearchResultGrid" to "posterGrid",
        "SortMenu" to "menu",
        "LiveChannelList" to "logoRows",
        "EpgTimeline" to "channelTimeline",
        "DvrTabSelector" to "segmented",
        "DvrRecordingList" to "posterRows",
        "DvrScheduleTimeline" to "channelTimeline",
        "DvrRuleList" to "compactRows",
        "DvrDetailPane" to "sidePanel",
        "PlayerOverlay" to "fullScreenOverlay",
        "PlayerControls" to "full",
    )

    private val roleByRegion = mapOf(
        "query" to "query",
        "filters" to "filters",
        "sort" to "sort",
        "results" to "results",
        "channels" to "channels",
        "guide" to "timeline",
        "tabs" to "tabs",
        "recordings" to "recordings",
        "schedule" to "timeline",
        "rules" to "rules",
        "detail" to "detail",
        "overlay" to "overlay",
        "controls" to "controls",
    )

    private val regionOrder = listOf(
        "query",
        "filters",
        "sort",
        "results",
        "channels",
        "guide",
        "tabs",
        "recordings",
        "schedule",
        "rules",
        "detail",
        "overlay",
        "controls",
    )

    fun featureSurface(bundle: ResolvedSkinBundle, surfaceId: String): SkinFeatureSurfaceConfiguration? {
        val element = bundle.surfaces[surfaceId] ?: return null
        return runCatching {
            surfaceJson.decodeFromJsonElement<SkinFeatureSurfaceConfiguration>(element)
        }.getOrNull()?.takeIf {
            it.surface == surfaceId && it.kind == "feature" && it.feature == featureBySurface[surfaceId] && it.regions.isNotEmpty()
        }
    }

    fun isFeatureSurfaceEnabled(bundle: ResolvedSkinBundle, surfaceId: String, client: String): Boolean {
        val surface = featureSurface(bundle, surfaceId) ?: return false
        return surface.enabledForClient == true && surface.layout[client] != null
    }

    fun describe(surface: SkinFeatureSurfaceConfiguration, client: String): SkinFeatureRendererSnapshot {
        val regions = surface.regions.entries
            .sortedWith(
                compareBy<Map.Entry<String, SkinFeatureWidgetConfiguration>> { regionOrder.indexOf(it.key).let { index -> if (index == -1) Int.MAX_VALUE else index } }
                    .thenBy { it.key },
            )
            .map { (id, region) ->
            SkinFeatureRegionSnapshot(
                id = id,
                widget = region.widget,
                variant = region.variant ?: defaultVariants[region.widget] ?: "default",
                role = roleByRegion[id] ?: "results",
                itemCount = itemCount(region),
                propCount = region.props?.keys?.size ?: 0,
                fallbackUsed = false,
                businessOwned = true,
            )
        }

        return SkinFeatureRendererSnapshot(
            surface = surface.surface,
            feature = surface.feature,
            layout = surface.layout[client].orEmpty(),
            enabledForClient = surface.enabledForClient == true,
            controller = controllerBySurface[surface.surface] ?: "SearchFeatureController",
            focusPolicy = focusPolicy(client),
            regionCount = regions.size,
            businessRulesLocked = true,
            performanceBudget = performanceBudget(surface),
            fallbackUsed = regions.any { it.fallbackUsed },
            renderedRegions = regions,
        )
    }

    private fun focusPolicy(client: String): String = when (client) {
        "appleTv", "androidTv" -> "dpad"
        "ipad", "androidTablet" -> "touch"
        else -> "platform"
    }

    private fun itemCount(region: SkinFeatureWidgetConfiguration): Int = when (region.widget) {
        "FilterPanel" -> region.groups.size
        "SortMenu" -> region.options.size
        "DvrTabSelector" -> region.items.size
        "SearchResultGrid" -> region.pageSize ?: 0
        "DvrScheduleTimeline", "EpgTimeline" -> (region.props?.get("hourWindow") as? JsonPrimitive)?.intOrNull ?: 0
        "PlayerControls" -> listOf("showTimeline", "showSecondaryActions").count {
            (region.props?.get(it) as? JsonPrimitive)?.booleanOrNull == true
        }
        else -> 0
    }

    private fun performanceBudget(surface: SkinFeatureSurfaceConfiguration): SkinFeaturePerformanceBudget {
        val results = surface.regions["results"]
        val timeline = surface.regions["schedule"] ?: surface.regions["guide"]
        val overlay = surface.regions["overlay"]
        val listRegionCount = surface.regions.values.count {
            it.widget == "LiveChannelList" || it.widget == "DvrRecordingList" || it.widget == "DvrRuleList"
        }
        return SkinFeaturePerformanceBudget(
            maxRegions = surface.regions.size,
            virtualized = surface.surface != "player",
            resultPageSize = results?.pageSize,
            timelineHourWindow = (timeline?.props?.get("hourWindow") as? JsonPrimitive)?.intOrNull,
            listRegionCount = listRegionCount.takeIf { it > 0 },
            listVirtualized = true.takeIf { listRegionCount > 0 },
            autoHideMs = (overlay?.props?.get("autoHideMs") as? JsonPrimitive)?.intOrNull,
        )
    }

    fun dpadFocusPath(snapshot: SkinFeatureRendererSnapshot): List<String> =
        if (snapshot.focusPolicy == "dpad") {
            snapshot.renderedRegions.filter { it.role != "overlay" }.map { it.id }
        } else {
            emptyList()
        }
}

object SearchFeatureController {
    const val name = "SearchFeatureController"
    const val surface = "search"

    fun describe(surface: SkinFeatureSurfaceConfiguration, client: String): SkinFeatureRendererSnapshot =
        SkinFeatureSurfaceController.describe(surface, client)
}

object DvrFeatureController {
    const val name = "DvrFeatureController"
    const val surface = "dvr"

    fun describe(surface: SkinFeatureSurfaceConfiguration, client: String): SkinFeatureRendererSnapshot =
        SkinFeatureSurfaceController.describe(surface, client)
}

object LiveTvFeatureController {
    const val name = "LiveTvFeatureController"
    const val surface = "liveTv"

    fun describe(surface: SkinFeatureSurfaceConfiguration, client: String): SkinFeatureRendererSnapshot =
        SkinFeatureSurfaceController.describe(surface, client)
}

object PlayerFeatureController {
    const val name = "PlayerFeatureController"
    const val surface = "player"

    fun describe(surface: SkinFeatureSurfaceConfiguration, client: String): SkinFeatureRendererSnapshot =
        SkinFeatureSurfaceController.describe(surface, client)
}

object SkinPresentationComponentRenderer {
    private val defaultVariants = mapOf(
        "posterCard" to "standard",
        "bannerCard" to "standard",
        "hero" to "standardBackdrop",
        "rail" to "posterRail",
        "grid" to "posterGrid",
        "sectionHeader" to "plain",
        "detailHeader" to "backdropHeader",
        "metadataBlock" to "inline",
        "actionBar" to "primaryPlay",
        "tabs" to "underline",
        "emptyState" to "plain",
        "loadingState" to "skeleton",
        "errorState" to "plain",
    )

    private val variantsByType = mapOf(
        "posterCard" to setOf("standard", "posterOnly", "compact", "focusTitle"),
        "bannerCard" to setOf("standard", "compact", "progress", "channel"),
        "hero" to setOf("standardBackdrop", "cinematicBackdrop", "compact", "carousel"),
        "rail" to setOf("posterRail", "wideRail", "compactRail", "continueWatching"),
        "grid" to setOf("posterGrid", "compactGrid", "wideGrid"),
        "sectionHeader" to setOf("plain", "withAction", "eyebrow"),
        "detailHeader" to setOf("backdropHeader", "posterHeader", "compactHeader"),
        "metadataBlock" to setOf("inline", "stacked", "badges"),
        "actionBar" to setOf("primaryPlay", "compact", "iconRow"),
        "tabs" to setOf("underline", "segmented", "sidebar"),
        "emptyState" to setOf("plain", "illustrated", "compact"),
        "loadingState" to setOf("skeleton", "spinner", "minimal"),
        "errorState" to setOf("plain", "inline", "fullPage"),
    )

    private val roleByType = mapOf(
        "posterCard" to "card",
        "bannerCard" to "banner",
        "hero" to "hero",
        "rail" to "rail",
        "grid" to "grid",
        "sectionHeader" to "header",
        "detailHeader" to "detailHeader",
        "metadataBlock" to "metadata",
        "actionBar" to "actions",
        "tabs" to "tabs",
        "emptyState" to "state",
        "loadingState" to "state",
        "errorState" to "state",
    )

    private val focusableTypes = setOf("posterCard", "bannerCard", "hero", "actionBar", "tabs", "errorState")

    fun describe(component: SkinComponentConfiguration, data: JsonObject = JsonObject(emptyMap())): SkinComponentRenderSnapshot {
        val defaultVariant = defaultVariants[component.type]
            ?: return SkinComponentRenderSnapshot(
                type = "errorState",
                variant = "plain",
                role = "unsupported",
                itemCount = 0,
                primaryText = data.primaryText(null),
                fallbackUsed = true,
                supportsFocus = false,
            )
        val fallbackUsed = component.variant !in variantsByType.getValue(component.type)
        val variant = if (fallbackUsed) defaultVariant else component.variant

        return SkinComponentRenderSnapshot(
            type = component.type,
            variant = variant,
            role = roleByType[component.type] ?: "unsupported",
            itemCount = itemCount(component.type, data),
            primaryText = data.primaryText(component.id),
            actionCount = data.arraySize("actions"),
            tabCount = data.arraySize("tabs"),
            fallbackUsed = fallbackUsed,
            supportsFocus = component.type in focusableTypes,
        )
    }

    private fun itemCount(type: String, data: JsonObject): Int = when (type) {
        "rail", "grid" -> data.arraySize("items") ?: 0
        "metadataBlock" -> data.arraySize("metadata") ?: 0
        "actionBar" -> data.arraySize("actions") ?: 0
        "tabs" -> data.arraySize("tabs") ?: 0
        "loadingState" -> (data["rows"] as? JsonPrimitive)?.intOrNull ?: 1
        "sectionHeader", "emptyState", "errorState" -> 0
        else -> 1
    }
}

data class LumiSkin(
    val bundle: ResolvedSkinBundle,
) {
    val tokens: SkinTokens = bundle.tokens
}

fun skinResolveInput(client: String, deviceClass: String, appVersion: String): JsonObject = buildJsonObject {
    put("client", client)
    put("deviceClass", deviceClass)
    put("appVersion", appVersion)
    put("contractVersion", 1)
    put("capabilities", JsonArray(ResolvedSkinBundle.defaultCapabilities(client).map(::JsonPrimitive)))
}

fun ResolvedSkinBundle.navigationPlacement(client: String): String {
    val navigationObject = navigation as? JsonObject ?: return if (client == "androidTablet") "bottomTabs" else "sidebar"
    val placement = navigationObject["placement"] as? JsonObject ?: return if (client == "androidTablet") "bottomTabs" else "sidebar"
    return (placement[client] as? JsonPrimitive)?.contentOrNull ?: if (client == "androidTablet") "bottomTabs" else "sidebar"
}

fun ResolvedSkinBundle.navigationMaxVisibleItems(client: String, defaultValue: Int): Int {
    val navigationObject = navigation as? JsonObject ?: return defaultValue
    val chromeByClient = navigationObject["chrome"] as? JsonObject ?: return defaultValue
    val chrome = chromeByClient[client] as? JsonObject ?: return defaultValue
    val props = chrome["props"] as? JsonObject ?: return defaultValue
    return (props["maxVisibleItems"] as? JsonPrimitive)?.intOrNull ?: defaultValue
}

fun ResolvedSkinBundle.homePresentationSurface(): SkinPresentationSurfaceConfiguration? =
    SkinPresentationSurfaceRenderer.homeSurface(this)

fun ResolvedSkinBundle.homeSurfaceEnabled(): Boolean =
    SkinPresentationSurfaceRenderer.isHomeSurfaceEnabled(this)

fun ResolvedSkinBundle.featureSurface(surfaceId: String): SkinFeatureSurfaceConfiguration? =
    SkinFeatureSurfaceController.featureSurface(this, surfaceId)

fun ResolvedSkinBundle.featureSurfaceEnabled(surfaceId: String, client: String): Boolean =
    SkinFeatureSurfaceController.isFeatureSurfaceEnabled(this, surfaceId, client)

fun ResolvedSkinBundle.navigationItems(client: String): List<SkinNavigationItem> {
    val navigationObject = navigation as? JsonObject ?: return emptyList()
    val items = navigationObject["items"] as? JsonArray ?: return emptyList()
    return items.mapNotNull { element ->
        val item = element as? JsonObject ?: return@mapNotNull null
        val id = item.stringValue("id") ?: return@mapNotNull null
        val labelKey = item.stringValue("labelKey") ?: return@mapNotNull null
        val icon = item.stringValue("icon") ?: return@mapNotNull null
        val enabled = item.booleanValue("enabled") ?: return@mapNotNull null
        val platforms = item.stringArrayValue("platforms")
        if (platforms.isNotEmpty() && client !in platforms) return@mapNotNull null
        val requiredCapabilities = item.stringArrayValue("requiredCapabilities")
        if (requiredCapabilities.any { it !in capabilities }) return@mapNotNull null
        val target = item["target"] as? JsonObject ?: return@mapNotNull null
        val route = navigationTargetRoute(target) ?: return@mapNotNull null
        SkinNavigationItem(
            id = id,
            labelKey = labelKey,
            icon = icon,
            route = route,
            enabled = enabled,
            platforms = platforms,
            requiredCapabilities = requiredCapabilities,
        )
    }.filter { it.enabled }
}

private fun navigationTargetRoute(target: JsonObject): String? {
    return when (target.stringValue("type")) {
        "route" -> routeIdToAndroidRoute(target.stringValue("routeId"))
        "surface" -> routeIdToAndroidRoute(target.stringValue("surfaceId"))
        "collection" -> target.stringValue("collectionId")?.let { "collection/$it" }
        "playlist" -> "collections"
        "searchPreset" -> "search"
        "liveChannelGroup" -> "live_tv"
        else -> null
    }
}

private fun routeIdToAndroidRoute(routeId: String?): String? = when (routeId) {
    "home" -> "home"
    "movies" -> "movies"
    "tvShows" -> "tv_shows"
    "anime" -> "anime"
    "liveTv" -> "live_tv"
    "search" -> "search"
    "favorites" -> "favorites"
    "collections" -> "collections"
    "epgGuide" -> "guide"
    "dvr" -> "dvr"
    "offlineDownloads" -> "offline_downloads"
    "profile" -> "profile"
    "posterWall" -> "poster_wall"
    "explore" -> "explore"
    "playlists" -> "playlists"
    "agent" -> "agent"
    else -> null
}

private fun JsonObject.stringValue(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.booleanValue(key: String): Boolean? =
    (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.stringArrayValue(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()

private fun JsonObject.arraySize(key: String): Int? =
    (this[key] as? JsonArray)?.size

private fun JsonObject.firstObjectString(arrayKey: String, valueKey: String): String? =
    ((this[arrayKey] as? JsonArray)?.firstOrNull() as? JsonObject)?.stringValue(valueKey)

private fun JsonObject.primaryText(fallback: String?): String? =
    stringValue("title")
        ?: stringValue("message")
        ?: firstObjectString("metadata", "value")
        ?: firstObjectString("actions", "label")
        ?: firstObjectString("tabs", "label")
        ?: fallback

private fun SkinColorTokens.allColorsAreValid(): Boolean =
    listOf(background, surface, elevatedSurface, accent, textPrimary, textSecondary, focusRing, danger, success)
        .all { it.isValidSkinHexColor() }

private fun String.isValidSkinHexColor(): Boolean =
    matches(Regex("^#[0-9A-Fa-f]{6}$"))

private fun String.isValidSkinSchemaHash(): Boolean =
    matches(Regex("^sha256-[0-9a-f]{64}$"))

private val SupportedFontFamilies = setOf("system", "serif", "rounded", "mono")
private val SupportedTitleWeights = setOf("regular", "medium", "semibold", "bold")
private val SupportedBodyWeights = setOf("regular", "medium")
private val SupportedAnimationIntensities = setOf("reduced", "standard", "expressive")
private val SupportedDensities = setOf("compact", "comfortable", "spacious")
