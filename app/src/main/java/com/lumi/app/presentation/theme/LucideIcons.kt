package com.lumi.app.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object LucideIcons {

    // =========================================================================
    // =========================================================================

    private inline fun lucideIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = "Lucide.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private inline fun ImageVector.Builder.lucidePath(
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ) = path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
    )

    // =========================================================================
    // =========================================================================

    val Home: ImageVector by lazy {
        lucideIcon("Home") {
            lucidePath {
                moveTo(3f, 9f)
                lineToRelative(9f, -7f)
                lineToRelative(9f, 7f)
                verticalLineToRelative(11f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, -2f, 2f)
                horizontalLineTo(5f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, -2f, -2f)
                close()
                moveTo(9f, 22f)
                lineTo(9f, 12f)
                lineTo(15f, 12f)
                lineTo(15f, 22f)
            }
        }
    }

    val Film: ImageVector by lazy {
        lucideIcon("Film") {
            lucidePath {
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 3f)
                close()
                moveTo(7f, 3f); verticalLineTo(21f)
                moveTo(17f, 3f); verticalLineTo(21f)
                moveTo(3f, 7.5f); horizontalLineTo(7f)
                moveTo(3f, 12f); horizontalLineTo(21f)
                moveTo(3f, 16.5f); horizontalLineTo(7f)
                moveTo(17f, 7.5f); horizontalLineTo(21f)
                moveTo(17f, 16.5f); horizontalLineTo(21f)
            }
        }
    }

    val Tv: ImageVector by lazy {
        lucideIcon("Tv") {
            lucidePath {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 22f, 9f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 22f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2f, 20f)
                verticalLineTo(9f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 7f)
                close()
                moveTo(17f, 2f)
                lineTo(12f, 7f)
                lineTo(7f, 2f)
            }
        }
    }

    val Radio: ImageVector by lazy {
        lucideIcon("Radio") {
            lucidePath {
                moveTo(4.9f, 19.1f)
                curveTo(1f, 15.2f, 1f, 8.8f, 4.9f, 4.9f)
                moveTo(7.8f, 16.2f)
                curveToRelative(-2.3f, -2.3f, -2.3f, -6.1f, 0f, -8.5f)
                moveTo(10f, 12f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = false, 4f, 0f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = false, -4f, 0f)
                close()
                moveTo(16.2f, 7.8f)
                curveToRelative(2.3f, 2.3f, 2.3f, 6.1f, 0f, 8.5f)
                moveTo(19.1f, 4.9f)
                curveTo(23f, 8.8f, 23f, 15.1f, 19.1f, 19f)
            }
        }
    }

    val LayoutGrid: ImageVector by lazy {
        lucideIcon("LayoutGrid") {
            lucidePath {
                roundedRect(3f, 3f, 7f, 7f, 1f)
                roundedRect(14f, 3f, 7f, 7f, 1f)
                roundedRect(14f, 14f, 7f, 7f, 1f)
                roundedRect(3f, 14f, 7f, 7f, 1f)
            }
        }
    }

    val Compass: ImageVector by lazy {
        lucideIcon("Compass") {
            lucidePath {
                circle(12f, 12f, 10f)
                moveTo(16.24f, 7.76f)
                lineTo(14.12f, 14.12f)
                lineTo(7.76f, 16.24f)
                lineTo(9.88f, 9.88f)
                lineTo(16.24f, 7.76f)
                close()
            }
        }
    }

    val Heart: ImageVector by lazy {
        lucideIcon("Heart") {
            lucidePath {
                moveTo(19f, 14f)
                curveToRelative(1.49f, -1.46f, 3f, -3.21f, 3f, -5.5f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16.5f, 3f)
                curveToRelative(-1.76f, 0f, -3f, 0.5f, -4.5f, 2f)
                curveToRelative(-1.5f, -1.5f, -2.74f, -2f, -4.5f, -2f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 2f, 8.5f)
                curveToRelative(0f, 2.3f, 1.5f, 4.05f, 3f, 5.5f)
                lineToRelative(7f, 7f)
                close()
            }
        }
    }

    val Calendar: ImageVector by lazy {
        lucideIcon("Calendar") {
            lucidePath {
                moveTo(8f, 2f); verticalLineTo(6f)
                moveTo(16f, 2f); verticalLineTo(6f)
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 4f)
                close()
                moveTo(3f, 10f); horizontalLineTo(21f)
            }
        }
    }

    val CircleDot: ImageVector by lazy {
        lucideIcon("CircleDot") {
            lucidePath {
                circle(12f, 12f, 10f)
                circle(12f, 12f, 1f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        lucideIcon("Bookmark") {
            lucidePath {
                moveTo(19f, 21f)
                lineToRelative(-7f, -4f)
                lineToRelative(-7f, 4f)
                verticalLineTo(5f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2f, -2f)
                horizontalLineToRelative(10f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2f, 2f)
                verticalLineToRelative(16f)
                close()
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        lucideIcon("Sparkles") {
            lucidePath {
                moveTo(12f, 3f)
                lineToRelative(-1.912f, 5.813f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, -1.275f, 1.275f)
                lineTo(3f, 12f)
                lineToRelative(5.813f, 1.912f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 1.275f, 1.275f)
                lineTo(12f, 21f)
                lineToRelative(1.912f, -5.813f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 1.275f, -1.275f)
                lineTo(21f, 12f)
                lineToRelative(-5.813f, -1.912f)
                arcToRelative(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, -1.275f, -1.275f)
                lineTo(12f, 3f)
                close()
                moveTo(5f, 3f)
                verticalLineToRelative(4f)
                moveTo(3f, 5f)
                horizontalLineToRelative(4f)
                moveTo(19f, 17f)
                verticalLineToRelative(4f)
                moveTo(17f, 19f)
                horizontalLineToRelative(4f)
            }
        }
    }

    // =========================================================================
    // =========================================================================

    private fun androidx.compose.ui.graphics.vector.PathBuilder.circle(
        cx: Float,
        cy: Float,
        r: Float,
    ) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, r * 2f, 0f)
        arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, -(r * 2f), 0f)
        close()
    }

    private fun androidx.compose.ui.graphics.vector.PathBuilder.roundedRect(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        rx: Float,
    ) {
        moveTo(x + rx, y)
        horizontalLineTo(x + w - rx)
        arcTo(rx, rx, 0f, isMoreThanHalf = false, isPositiveArc = true, x + w, y + rx)
        verticalLineTo(y + h - rx)
        arcTo(rx, rx, 0f, isMoreThanHalf = false, isPositiveArc = true, x + w - rx, y + h)
        horizontalLineTo(x + rx)
        arcTo(rx, rx, 0f, isMoreThanHalf = false, isPositiveArc = true, x, y + h - rx)
        verticalLineTo(y + rx)
        arcTo(rx, rx, 0f, isMoreThanHalf = false, isPositiveArc = true, x + rx, y)
        close()
    }
}
