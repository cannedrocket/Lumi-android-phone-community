package com.lumi.app.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lumi.app.presentation.theme.LumiOnSurfaceVariant
import com.lumi.app.presentation.theme.LumiSurfaceContainer

enum class LumiImagePlaceholderKind {
    POSTER,
    BACKDROP,
    AVATAR,
    COLLECTION,
    PLAYLIST,
    TV,
    VIDEO,
    MUSIC,
    LOGO,
    THUMBNAIL,
}

@Composable
fun LumiImage(
    model: Any?,
    contentDescription: String?,
    placeholderKind: LumiImagePlaceholderKind,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    backgroundColor: Color = LumiSurfaceContainer,
    iconTint: Color = LumiOnSurfaceVariant.copy(alpha = 0.72f),
    iconSize: Dp = 42.dp,
) {
    Box(
        modifier = modifier.background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = placeholderIcon(placeholderKind),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
        if (model != null && (model !is String || model.isNotBlank())) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )
        }
    }
}

private fun placeholderIcon(kind: LumiImagePlaceholderKind): ImageVector {
    return when (kind) {
        LumiImagePlaceholderKind.AVATAR -> Icons.Default.Person
        LumiImagePlaceholderKind.COLLECTION -> Icons.Default.Collections
        LumiImagePlaceholderKind.PLAYLIST -> Icons.AutoMirrored.Filled.PlaylistPlay
        LumiImagePlaceholderKind.TV,
        LumiImagePlaceholderKind.LOGO -> Icons.Default.LiveTv
        LumiImagePlaceholderKind.MUSIC -> Icons.Default.MusicNote
        LumiImagePlaceholderKind.THUMBNAIL -> Icons.Default.PlayCircle
        LumiImagePlaceholderKind.POSTER,
        LumiImagePlaceholderKind.BACKDROP,
        LumiImagePlaceholderKind.VIDEO -> Icons.Default.Movie
    }
}
