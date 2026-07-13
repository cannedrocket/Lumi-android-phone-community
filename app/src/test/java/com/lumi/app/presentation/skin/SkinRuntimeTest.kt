package com.lumi.app.presentation.skin

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkinRuntimeTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun builtInTokenFixtureValidates() {
        val bundle = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")

        assertTrue(bundle.isRuntimeValid("androidTablet", "tablet"))
        assertEquals("#09090B", bundle.tokens.color.background)
        assertEquals(1.06f, SkinTokenMapper.focusScale(bundle.tokens), 0.0001f)
    }

    @Test
    fun damagedBundleDoesNotValidate() {
        val bundle = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")
            .copy(schemaHash = "broken")
        val encoded = json.encodeToString(bundle)
        val decoded = json.decodeFromString(ResolvedSkinBundle.serializer(), encoded)

        assertEquals(false, decoded.isRuntimeValid("androidTablet", "tablet"))
    }

    @Test
    fun invalidTokenEnumDoesNotValidate() {
        val bundle = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")
        val invalidBundle = bundle.copy(
            tokens = bundle.tokens.copy(
                typography = bundle.tokens.typography.copy(fontFamily = "fantasy"),
            ),
        )

        assertEquals(false, invalidBundle.isRuntimeValid("androidTablet", "tablet"))
    }

    @Test
    fun navigationFixtureResolvesPlacementAndOrder() {
        val bundle = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")
        val items = bundle.navigationItems("androidTablet")

        assertEquals("bottomTabs", bundle.navigationPlacement("androidTablet"))
        assertEquals(5, bundle.navigationMaxVisibleItems("androidTablet", 5))
        assertEquals(listOf("home", "movies", "tv-shows", "anime", "live-tv"), items.take(5).map { it.id })
        assertEquals("offline_downloads", items.first { it.id == "offline-downloads" }.route)
        assertEquals(true, items.indexOfFirst { it.id == "dvr" } < items.indexOfFirst { it.id == "offline-downloads" })
        assertEquals(true, items.indexOfFirst { it.id == "offline-downloads" } < items.indexOfFirst { it.id == "collections" })
        assertEquals(false, items.any { it.id == "admin" })
    }

    @Test
    fun componentRendererFixturesMatchSharedSnapshots() {
        val fixtures = loadComponentRendererFixtures("androidTablet")

        assertEquals(13, fixtures.size)
        fixtures.forEach { fixture ->
            assertEquals(
                fixture.snapshot,
                SkinPresentationComponentRenderer.describe(fixture.component, fixture.data),
            )
        }
    }

    @Test
    fun componentRendererFallsBackUnknownVariantsAndDefendsUnknownComponents() {
        val unknownVariant = SkinPresentationComponentRenderer.describe(
            SkinComponentConfiguration(type = "posterCard", id = "posterCardDefault", variant = "immersiveSpin"),
        )
        val unknownComponent = SkinPresentationComponentRenderer.describe(
            SkinComponentConfiguration(type = "scriptRunner", id = "unsafeComponent", variant = "default"),
        )

        assertEquals("posterCard", unknownVariant.type)
        assertEquals("standard", unknownVariant.variant)
        assertEquals(true, unknownVariant.fallbackUsed)
        assertEquals("errorState", unknownComponent.type)
        assertEquals("unsupported", unknownComponent.role)
        assertEquals(true, unknownComponent.fallbackUsed)
    }

    @Test
    fun surfaceRendererFixturesMatchSharedSnapshotsAndGateHomeRoute() {
        val fixtures = loadSurfaceRendererFixtures("androidTablet")
        val builtIn = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")
        val enabledBundle = builtIn.copy(
            surfaces = mapOf("home" to json.encodeToJsonElement(fixtures.first().surface)),
        )

        assertEquals(1, fixtures.size)
        fixtures.forEach { fixture ->
            assertEquals(
                fixture.snapshot,
                SkinPresentationSurfaceRenderer.describe(fixture.surface, fixture.data),
            )
        }
        assertEquals(false, builtIn.homeSurfaceEnabled())
        assertEquals(true, enabledBundle.homeSurfaceEnabled())
    }

    @Test
    fun featureRendererFixturesMatchSharedSnapshotsAndGateFeatureRoutes() {
        val fixtures = loadFeatureRendererFixtures("androidTablet")
        val builtIn = ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet")
        val enabledBundle = builtIn.copy(
            surfaces = mapOf(fixtures.first().surface.surface to json.encodeToJsonElement(fixtures.first().surface)),
        )

        assertEquals(listOf("dvr", "epgGuide", "player", "search"), fixtures.map { it.surface.surface }.sorted())
        fixtures.forEach { fixture ->
            assertEquals(
                fixture.snapshots.getValue("androidTablet"),
                describeWithFeatureController(fixture.surface, "androidTablet"),
            )
            assertEquals(
                fixture.snapshots.getValue("androidTablet"),
                SkinFeatureSurfaceController.describe(fixture.surface, "androidTablet"),
            )
        }
        assertEquals(
            setOf(
                DvrFeatureController.name,
                LiveTvFeatureController.name,
                PlayerFeatureController.name,
                SearchFeatureController.name,
            ),
            fixtures.map { it.snapshots.getValue("androidTablet").controller }.toSet(),
        )
        fixtures.forEach { fixture ->
            val tvSnapshot = describeWithFeatureController(fixture.surface, "androidTv")
            assertEquals(expectedDpadFocusPath(fixture.surface.surface), SkinFeatureSurfaceController.dpadFocusPath(tvSnapshot))
            assertFeaturePerformanceBaseline(tvSnapshot)
        }
        assertEquals(false, builtIn.featureSurfaceEnabled(fixtures.first().surface.surface, "androidTablet"))
        assertEquals(true, enabledBundle.featureSurfaceEnabled(fixtures.first().surface.surface, "androidTablet"))

        val mismatchedSurface = fixtures.first().surface.copy(
            feature = if (fixtures.first().surface.feature == "search") "player" else "search",
        )
        val mismatchedBundle = builtIn.copy(
            surfaces = mapOf(fixtures.first().surface.surface to json.encodeToJsonElement(mismatchedSurface)),
        )
        assertEquals(null, mismatchedBundle.featureSurface(fixtures.first().surface.surface))
        assertEquals(false, mismatchedBundle.featureSurfaceEnabled(fixtures.first().surface.surface, "androidTablet"))
    }

    private fun expectedDpadFocusPath(surface: String): List<String> = when (surface) {
        "search" -> listOf("query", "filters", "sort", "results")
        "dvr" -> listOf("tabs", "recordings", "schedule", "rules", "detail")
        "epgGuide" -> listOf("channels", "guide")
        "player" -> listOf("controls")
        else -> emptyList()
    }

    private fun assertFeaturePerformanceBaseline(snapshot: SkinFeatureRendererSnapshot) {
        when (snapshot.surface) {
            "search" -> assertTrue((snapshot.performanceBudget.resultPageSize ?: 0) >= 12)
            "dvr", "epgGuide" -> {
                assertTrue((snapshot.performanceBudget.timelineHourWindow ?: 0) >= 2)
                assertTrue((snapshot.performanceBudget.listRegionCount ?: 0) >= 1)
                assertEquals(true, snapshot.performanceBudget.listVirtualized)
            }
            "player" -> {
                assertEquals(false, snapshot.performanceBudget.virtualized)
                assertTrue((snapshot.performanceBudget.autoHideMs ?: -1) >= 0)
            }
        }
    }

    private fun describeWithFeatureController(
        surface: SkinFeatureSurfaceConfiguration,
        client: String,
    ): SkinFeatureRendererSnapshot = when (surface.surface) {
        SearchFeatureController.surface -> SearchFeatureController.describe(surface, client)
        DvrFeatureController.surface -> DvrFeatureController.describe(surface, client)
        PlayerFeatureController.surface -> PlayerFeatureController.describe(surface, client)
        else -> LiveTvFeatureController.describe(surface, client)
    }

    private fun loadComponentRendererFixtures(client: String): List<SkinComponentRendererFixture> {
        val fixtureDir = componentRendererFixtureDirectory()
        return fixtureDir.listFiles { file -> file.extension == "json" }
            .orEmpty()
            .sortedBy { it.name }
            .map { json.decodeFromString(SkinComponentRendererFixture.serializer(), it.readText()) }
            .filter { client in it.targetClients }
    }

    private fun componentRendererFixtureDirectory(): File {
        return fixtureDirectory("component-renderer")
    }

    private fun loadSurfaceRendererFixtures(client: String): List<SkinSurfaceRendererFixture> {
        val fixtureDir = surfaceRendererFixtureDirectory()
        return fixtureDir.listFiles { file -> file.extension == "json" }
            .orEmpty()
            .sortedBy { it.name }
            .map { json.decodeFromString(SkinSurfaceRendererFixture.serializer(), it.readText()) }
            .filter { client in it.targetClients }
    }

    private fun surfaceRendererFixtureDirectory(): File {
        return fixtureDirectory("surface-renderer")
    }

    private fun loadFeatureRendererFixtures(client: String): List<SkinFeatureRendererFixture> {
        val fixtureDir = featureRendererFixtureDirectory()
        return fixtureDir.listFiles { file -> file.extension == "json" }
            .orEmpty()
            .sortedBy { it.name }
            .map { json.decodeFromString(SkinFeatureRendererFixture.serializer(), it.readText()) }
            .filter { client in it.targetClients }
    }

    private fun featureRendererFixtureDirectory(): File {
        return fixtureDirectory("feature-renderer")
    }

    private fun fixtureDirectory(name: String): File {
        listOf(
            "src/test/resources/skin-contract/fixtures/valid/$name",
            "app/src/test/resources/skin-contract/fixtures/valid/$name",
        ).forEach { path ->
            val local = File(path).canonicalFile
            if (local.isDirectory) return local
        }

        var current = File(".").canonicalFile
        while (current.parentFile != null) {
            val candidate = File(current, "packages/skin-contract/fixtures/valid/$name")
            if (candidate.isDirectory) return candidate
            current = current.parentFile ?: break
        }
        error("$name fixtures not found")
    }
}
