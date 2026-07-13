package com.lumi.app.data.remote.dto

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.*
import org.junit.Test

class SearchPresetDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun `decodes complete JSON`() {
        val jsonStr = """
        {
            "id": "preset-1",
            "name": "Action Movies",
            "filters": {"genres": ["Action"], "yearFrom": 2020},
            "sortBy": "rating",
            "sortOrder": "desc",
            "isDefault": true,
            "displayOrder": 0,
            "createdAt": "2025-01-01T00:00:00Z",
            "updatedAt": "2025-01-02T00:00:00Z"
        }
        """

        val preset = json.decodeFromString<SearchPresetDto>(jsonStr)

        assertEquals("preset-1", preset.id)
        assertEquals("Action Movies", preset.name)
        assertEquals("rating", preset.sortBy)
        assertEquals("desc", preset.sortOrder)
        assertTrue(preset.isDefault)
        assertEquals(0, preset.displayOrder)
        assertNotNull(preset.filters)
    }

    @Test
    fun `decodes null filters`() {
        val jsonStr = """
        {
            "id": "preset-2",
            "name": "Default",
            "filters": null,
            "sortBy": null,
            "sortOrder": null,
            "isDefault": false,
            "displayOrder": 1,
            "createdAt": "2025-01-01T00:00:00Z",
            "updatedAt": "2025-01-01T00:00:00Z"
        }
        """

        val preset = json.decodeFromString<SearchPresetDto>(jsonStr)

        assertNull(preset.filters)
        assertNull(preset.sortBy)
        assertNull(preset.sortOrder)
        assertFalse(preset.isDefault)
    }

    @Test
    fun `uses correct defaults`() {
        val jsonStr = """{}"""

        val preset = json.decodeFromString<SearchPresetDto>(jsonStr)

        assertEquals("", preset.id)
        assertEquals("", preset.name)
        assertNull(preset.filters)
        assertNull(preset.sortBy)
        assertNull(preset.sortOrder)
        assertFalse(preset.isDefault)
        assertEquals(0, preset.displayOrder)
    }

    @Test
    fun `round trips through encode and decode`() {
        val original = SearchPresetDto(
            id = "rt-1",
            name = "Round Trip",
            filters = buildJsonObject { put("key", "value") },
            sortBy = "title",
            sortOrder = "asc",
            isDefault = true,
            displayOrder = 5,
            createdAt = "2025-06-01T00:00:00Z",
            updatedAt = "2025-06-02T00:00:00Z",
        )

        val encoded = json.encodeToString(SearchPresetDto.serializer(), original)
        val decoded = json.decodeFromString<SearchPresetDto>(encoded)

        assertEquals(original.id, decoded.id)
        assertEquals(original.name, decoded.name)
        assertEquals(original.sortBy, decoded.sortBy)
        assertEquals(original.sortOrder, decoded.sortOrder)
        assertEquals(original.isDefault, decoded.isDefault)
        assertEquals(original.displayOrder, decoded.displayOrder)
    }

    @Test
    fun `ignores unknown fields`() {
        val jsonStr = """
        {
            "id": "p1",
            "name": "Test",
            "unknownField": "should be ignored",
            "anotherUnknown": 42
        }
        """

        val preset = json.decodeFromString<SearchPresetDto>(jsonStr)
        assertEquals("p1", preset.id)
        assertEquals("Test", preset.name)
    }

    @Test
    fun `decodes filters with complex structure`() {
        val jsonStr = """
        {
            "id": "p1",
            "name": "Complex",
            "filters": {
                "genres": ["Action", "Sci-Fi"],
                "yearFrom": 2020,
                "yearTo": 2025,
                "rating": 7.5
            }
        }
        """

        val preset = json.decodeFromString<SearchPresetDto>(jsonStr)
        assertNotNull(preset.filters)
        assertTrue(preset.filters!!.containsKey("genres"))
        assertTrue(preset.filters!!.containsKey("yearFrom"))
    }
}
