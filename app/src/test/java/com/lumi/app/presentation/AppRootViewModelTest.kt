package com.lumi.app.presentation

import com.lumi.app.core.network.ApiConfig
import com.lumi.app.core.network.AuthInterceptor
import com.lumi.app.core.network.ConnectionMode
import com.lumi.app.core.network.ConnectionStrategy
import com.lumi.app.core.network.TrpcException
import com.lumi.app.core.storage.UserPreferences
import com.lumi.app.data.repository.AuthRepository
import com.lumi.app.data.repository.MediaLibraryRepository
import com.lumi.app.presentation.navigation.Screen
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppRootViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `expired saved session returns to login without running connection detection`() = runTest(dispatcher) {
        val userPreferences = mockk<UserPreferences>(relaxed = true)
        coEvery { userPreferences.getServerUrl() } returns "http://192.0.2.10:8080"
        every { userPreferences.isLoggedIn } returns flowOf(true)

        val apiConfig = mockk<ApiConfig>(relaxed = true)
        val authInterceptor = mockk<AuthInterceptor>(relaxed = true)
        every { authInterceptor.sessionExpiredEvent } returns MutableSharedFlow()
        every { authInterceptor.tokenRefresher = any() } returns Unit

        val authRepository = mockk<AuthRepository>(relaxed = true)
        every { authRepository.createTokenRefresher() } returns mockk(relaxed = true)
        coEvery { authRepository.getCurrentUser() } throws TrpcException(
            path = "user.me",
            code = "UNAUTHORIZED",
            message = "Unauthorized",
            httpStatus = 401,
        )

        val connectionStrategy = mockk<ConnectionStrategy>(relaxed = true)
        every { connectionStrategy.currentMode } returns MutableStateFlow<ConnectionMode>(ConnectionMode.Disconnected)
        every { connectionStrategy.statusMessage } returns MutableStateFlow("")
        every { connectionStrategy.isProbing } returns MutableStateFlow(false)
        justRun { connectionStrategy.stopMonitor() }
        justRun { connectionStrategy.reset() }

        val viewModel = AppRootViewModel(
            userPreferences = userPreferences,
            apiConfig = apiConfig,
            authInterceptor = authInterceptor,
            authRepository = authRepository,
            mediaLibraryRepository = mockk<MediaLibraryRepository>(relaxed = true),
            connectionStrategy = connectionStrategy,
        )

        advanceUntilIdle()

        assertEquals(Screen.Login.route, viewModel.startDestination.value)
        coVerify(exactly = 1) { authRepository.getCurrentUser() }
        coVerify(exactly = 1) { userPreferences.clearAuth() }
        verify(exactly = 1) { connectionStrategy.stopMonitor() }
        verify(exactly = 1) { connectionStrategy.reset() }
        coVerify(exactly = 0) { connectionStrategy.detectBestConnection(any()) }
    }
}
