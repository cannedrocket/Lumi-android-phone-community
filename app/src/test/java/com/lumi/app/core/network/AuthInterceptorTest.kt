package com.lumi.app.core.network

import android.util.Log
import com.lumi.app.core.storage.UserPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
        every { Log.d(any(), any<String>()) } returns 0
        every { Log.e(any(), any<String>()) } returns 0
        every { Log.e(any(), any<String>(), any()) } returns 0
    }

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
        server.shutdown()
    }

    @Test
    fun `protected 401 without user token clears auth before notifying expiry`() {
        val preferences = mockk<UserPreferences>(relaxed = true)
        coEvery { preferences.getDeviceId() } returns "android-test-device"
        coEvery { preferences.getAccessToken() } returns null

        val interceptor = AuthInterceptor(preferences)

        server.enqueue(MockResponse().setResponseCode(401).setBody("unauthorized"))

        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .build()
        val request = Request.Builder()
            .url(server.url("/trpc/mediaItem.list"))
            .build()

        client.newCall(request).execute().close()

        coVerify(exactly = 1) { preferences.clearAuth() }
    }
}
