package com.lumi.app.core.network

import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for the community direct-connection strategy.
 */
class ConnectionStrategyTest {

    private lateinit var mockServer: MockWebServer
    private lateinit var strategy: ConnectionStrategy

    @Before
    fun setup() {
        mockServer = MockWebServer()
        mockServer.start()

        strategy = ConnectionStrategy(mockContext())
        strategy.probeConfig = ProbeConfig(
            requestTimeoutSec = 1L,
            retryCount = 3,
            retryDelayMs = 50L,
            failConfirmRounds = 2,
            recoveryConfirmCount = 2,
            monitorIntervalMs = 500L,
            monitorRetryCount = 2,
        )
    }

    @After
    fun tearDown() {
        strategy.stopMonitor()
        mockServer.shutdown()
    }

    @Test
    fun `direct probe success returns direct mode`() = runBlocking {
        repeat(3) { mockServer.enqueue(healthyResponse()) }

        val result = strategy.detectBestConnection(serverUrl())

        assertTrue(result.isConnected)
        assertTrue(result.mode is ConnectionMode.Direct)
        assertEquals(serverUrl(), (result.mode as ConnectionMode.Direct).url)
        assertEquals(result.mode, strategy.currentMode.value)
        assertFalse(strategy.isProbing.value)
    }

    @Test
    fun `direct probe failure returns disconnected mode`() = runBlocking {
        repeat(3) { mockServer.enqueue(MockResponse().setResponseCode(503)) }

        val result = strategy.detectBestConnection(serverUrl())

        assertFalse(result.isConnected)
        assertTrue(result.mode is ConnectionMode.Disconnected)
        assertTrue(strategy.currentMode.value is ConnectionMode.Disconnected)
        assertTrue(strategy.statusMessage.value.isNotBlank())
        assertFalse(strategy.isProbing.value)
    }

    @Test
    fun `direct probe retries until success`() = runBlocking {
        mockServer.enqueue(MockResponse().setResponseCode(503))
        mockServer.enqueue(MockResponse().setResponseCode(503))
        mockServer.enqueue(healthyResponse())

        val result = strategy.detectBestConnection(serverUrl())

        assertTrue(result.isConnected)
        assertTrue(result.mode is ConnectionMode.Direct)
    }

    @Test
    fun `reset clears connection state`() = runBlocking {
        repeat(3) { mockServer.enqueue(healthyResponse()) }
        strategy.detectBestConnection(serverUrl())

        strategy.reset()

        assertTrue(strategy.currentMode.value is ConnectionMode.Disconnected)
        assertEquals("", strategy.statusMessage.value)
        assertFalse(strategy.isProbing.value)
    }

    private fun serverUrl(server: MockWebServer = mockServer): String =
        server.url("/").toString().trimEnd('/')

    private fun healthyResponse(): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody("""{"status":"ok"}""")

    private fun mockContext(): Context {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val preferences = mockk<SharedPreferences>(relaxed = true)
        every { preferences.getBoolean(any(), any()) } returns false
        every { preferences.edit() } returns editor
        every { editor.putBoolean(any(), any()) } returns editor
        every { editor.apply() } returns Unit
        return mockk(relaxed = true) {
            every { getSharedPreferences(any(), any()) } returns preferences
        }
    }
}
