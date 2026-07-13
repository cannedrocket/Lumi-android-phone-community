package com.lumi.app.presentation.common

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object ResponsiveGrid {

    val posterColumns: GridCells
        @Composable get() = GridCells.Adaptive(minSize = 110.dp)

    val collectionColumns: GridCells
        @Composable get() = GridCells.Adaptive(minSize = 160.dp)

    val channelColumns: GridCells
        @Composable get() = GridCells.Adaptive(minSize = 120.dp)

    val posterWallColumns: GridCells
        @Composable get() = GridCells.Adaptive(minSize = 100.dp)

    val screenWidthDp: Int
        @Composable get() = LocalConfiguration.current.screenWidthDp

    val isCompactWidth: Boolean
        @Composable get() = screenWidthDp < 600

    val isMediumWidth: Boolean
        @Composable get() = screenWidthDp in 600..839

    val isExpandedWidth: Boolean
        @Composable get() = screenWidthDp >= 840

    val horizontalPadding: Dp
        @Composable get() = when {
            isCompactWidth -> 16.dp
            isMediumWidth -> 24.dp
            else -> 36.dp
        }
}
