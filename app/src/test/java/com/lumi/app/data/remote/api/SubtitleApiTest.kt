package com.lumi.app.data.remote.api

import com.lumi.app.core.network.TrpcClient
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SubtitleApiTest {

    private lateinit var trpcClient: TrpcClient
    private lateinit var subtitleApi: SubtitleApi

    @Before
    fun setup() {
        trpcClient = mockk()
        subtitleApi = SubtitleApi(trpcClient)
    }

    @Test
    fun `quickAlign should call subtitleAlignment quickAlign and decode response`() = runBlocking {
        coEvery { trpcClient.mutate("subtitleAlignment.quickAlign", any()) } returns JsonObject(
            mapOf(
                "needsAlignment" to JsonPrimitive(true),
                "offset" to JsonPrimitive(1320),
                "alignedVtt" to JsonPrimitive("WEBVTT\\n"),
                "cached" to JsonPrimitive(false),
            ),
        )

        val result = subtitleApi.quickAlign("file-1", 2)

        assertTrue(result.needsAlignment)
        assertEquals(1320, result.offset)
        assertTrue(result.alignedVtt?.startsWith("WEBVTT") == true)
        assertFalse(result.cached)
        coVerify(exactly = 1) { trpcClient.mutate("subtitleAlignment.quickAlign", any()) }
    }

    @Test
    fun `preciseAlign should return null when server returns JsonNull`() = runBlocking {
        coEvery { trpcClient.mutate("subtitleAlignment.preciseAlign", any()) } returns JsonNull

        val result = subtitleApi.preciseAlign("file-2", 1)

        assertNull(result)
        coVerify(exactly = 1) { trpcClient.mutate("subtitleAlignment.preciseAlign", any()) }
    }

    @Test
    fun `preciseAlign should decode deltas and alignedVtt`() = runBlocking {
        coEvery { trpcClient.mutate("subtitleAlignment.preciseAlign", any()) } returns JsonObject(
            mapOf(
                "deltas" to JsonArray(listOf(JsonPrimitive(10), JsonPrimitive(-20), JsonPrimitive(5))),
                "alignedVtt" to JsonPrimitive("WEBVTT\\n00:00:01.000 --> 00:00:02.000\\nHi"),
            ),
        )

        val result = subtitleApi.preciseAlign("file-3", 0)

        requireNotNull(result)
        assertEquals(listOf(10, -20, 5), result.deltas)
        assertTrue(result.alignedVtt.startsWith("WEBVTT"))
        coVerify(exactly = 1) { trpcClient.mutate("subtitleAlignment.preciseAlign", any()) }
    }
}
