package com.lumi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.lumi.app.core.network.TrpcClient
import com.lumi.app.core.config.AppiumTestOverrides
import com.lumi.app.presentation.LumiAppRoot
import com.lumi.app.presentation.skin.LocalLumiSkin
import com.lumi.app.presentation.skin.LumiSkin
import com.lumi.app.presentation.skin.SkinBundleStore
import com.lumi.app.presentation.theme.LumiTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var trpcClient: TrpcClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppiumTestOverrides.updateFromIntent(intent)
        requestNotificationPermissionIfNeeded()
        enableEdgeToEdge()
        setContent {
            val skinStore = remember { SkinBundleStore(applicationContext) }
            val skinBundle by produceState(initialValue = skinStore.loadOrDefault()) {
                value = skinStore.refreshOrDefault(trpcClient, BuildConfig.APP_VERSION)
            }

            CompositionLocalProvider(LocalLumiSkin provides LumiSkin(skinBundle)) {
                LumiTheme(tokens = skinBundle.tokens) {
                    LumiAppRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AppiumTestOverrides.updateFromIntent(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) return
        ActivityCompat.requestPermissions(this, arrayOf(permission), NOTIFICATION_PERMISSION_REQUEST_CODE)
    }

    private companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 42
    }
}
