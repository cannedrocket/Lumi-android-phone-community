package com.lumi.app.presentation.skin

import androidx.compose.runtime.staticCompositionLocalOf

val LocalLumiSkin = staticCompositionLocalOf {
    LumiSkin(ResolvedSkinBundle.builtIn(client = "androidTablet", deviceClass = "tablet"))
}

