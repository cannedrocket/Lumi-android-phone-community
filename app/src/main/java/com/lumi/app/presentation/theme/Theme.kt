package com.lumi.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.lumi.app.presentation.skin.LocalLumiSkin
import com.lumi.app.presentation.skin.SkinTokenMapper
import com.lumi.app.presentation.skin.SkinTokens

@Composable
fun LumiTheme(
    tokens: SkinTokens = LocalLumiSkin.current.tokens,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SkinTokenMapper.colorScheme(tokens),
        typography = LumiTypography,
        shapes = SkinTokenMapper.shapes(tokens),
        content = content,
    )
}
