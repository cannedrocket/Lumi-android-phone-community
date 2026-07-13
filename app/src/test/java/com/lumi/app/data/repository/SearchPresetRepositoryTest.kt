package com.lumi.app.data.repository

import com.lumi.app.data.remote.api.SearchPresetApi
import com.lumi.app.data.remote.dto.SearchPresetDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SearchPresetRepositoryTest {

    private lateinit var api: SearchPresetApi
    private lateinit var repository: SearchPresetRepository

    private val samplePreset = SearchPresetDto(
        id = "preset-1",
        name = "Action Movies",
        filters = buildJsonObject { put("genre", "Action") },
        sortBy = "rating",
        sortOrder = "desc",
        isDefault = true,
        displayOrder = 0,
        createdAt = "2025-01-01T00:00:00Z",
        updatedAt = "2025-01-02T00:00:00Z",
    )

    @Before
    fun setup() {
        api = mockk()
        repository = SearchPresetRepository(api)
    }

    @Test
    fun `getAll delegates to API`() = runTest {
        val presets = listOf(samplePreset, samplePreset.copy(id = "preset-2", name = "Comedy"))
        coEvery { api.getAll() } returns presets

        val result = repository.getAll()

        assertEquals(2, result.size)
        assertEquals("preset-1", result[0].id)
        assertEquals("Comedy", result[1].name)
        coVerify(exactly = 1) { api.getAll() }
    }

    @Test
    fun `getById delegates to API`() = runTest {
        coEvery { api.getById("preset-1") } returns samplePreset

        val result = repository.getById("preset-1")

        assertEquals("preset-1", result.id)
        assertEquals("Action Movies", result.name)
        coVerify(exactly = 1) { api.getById("preset-1") }
    }

    @Test
    fun `getDefault passes through null`() = runTest {
        coEvery { api.getDefault() } returns null

        val result = repository.getDefault()

        assertNull(result)
        coVerify(exactly = 1) { api.getDefault() }
    }

    @Test
    fun `getDefault passes through preset`() = runTest {
        coEvery { api.getDefault() } returns samplePreset

        val result = repository.getDefault()

        assertNotNull(result)
        assertEquals("preset-1", result?.id)
        assertTrue(result?.isDefault == true)
    }

    @Test
    fun `create passes all parameters`() = runTest {
        val filters = buildJsonObject { put("genre", "Comedy") }
        coEvery { api.create("New Preset", filters, "year", "asc", true) } returns
            samplePreset.copy(id = "new-1", name = "New Preset")

        val result = repository.create(
            name = "New Preset",
            filters = filters,
            sortBy = "year",
            sortOrder = "asc",
            isDefault = true,
        )

        assertEquals("new-1", result.id)
        assertEquals("New Preset", result.name)
        coVerify(exactly = 1) { api.create("New Preset", filters, "year", "asc", true) }
    }

    @Test
    fun `create passes only required parameters`() = runTest {
        coEvery { api.create("Minimal", null, null, null, null) } returns
            samplePreset.copy(id = "min-1", name = "Minimal")

        val result = repository.create(name = "Minimal")

        assertEquals("Minimal", result.name)
        coVerify(exactly = 1) { api.create("Minimal", null, null, null, null) }
    }

    @Test
    fun `update passes partial fields`() = runTest {
        coEvery { api.update("preset-1", "Updated", null, null, null, false) } returns
            samplePreset.copy(name = "Updated", isDefault = false)

        val result = repository.update(id = "preset-1", name = "Updated", isDefault = false)

        assertEquals("Updated", result.name)
        assertFalse(result.isDefault)
        coVerify(exactly = 1) { api.update("preset-1", "Updated", null, null, null, false) }
    }

    @Test
    fun `delete delegates to API`() = runTest {
        coEvery { api.delete("preset-1") } returns mockk()

        repository.delete("preset-1")

        coVerify(exactly = 1) { api.delete("preset-1") }
    }

    @Test
    fun `reorder passes orderedIds`() = runTest {
        val ids = listOf("id-3", "id-1", "id-2")
        coEvery { api.reorder(ids) } returns listOf(
            samplePreset.copy(id = "id-3", displayOrder = 0),
            samplePreset.copy(id = "id-1", displayOrder = 1),
            samplePreset.copy(id = "id-2", displayOrder = 2),
        )

        val result = repository.reorder(ids)

        assertEquals(3, result.size)
        assertEquals("id-3", result[0].id)
        assertEquals(0, result[0].displayOrder)
        coVerify(exactly = 1) { api.reorder(ids) }
    }

    @Test
    fun `getAll handles empty list`() = runTest {
        coEvery { api.getAll() } returns emptyList()

        val result = repository.getAll()

        assertTrue(result.isEmpty())
    }
}
