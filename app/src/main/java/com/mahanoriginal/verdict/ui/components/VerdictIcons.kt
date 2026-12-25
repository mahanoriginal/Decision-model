package com.mahanoriginal.verdict.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object VerdictIcons {

    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply(block).build()

    private fun ImageVector.Builder.linePath(strokeWidth: Float = 1.8f, block: PathBuilder.() -> Unit) {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    val VerdictMark: ImageVector by lazy {
        strokeIcon("VerdictMark") { linePath(2.6f) { moveTo(4f, 8f); lineTo(10f, 19f); lineTo(20f, 5f) } }
    }
    val Mic: ImageVector by lazy {
        strokeIcon("Mic") {
            linePath {
                moveTo(12f, 3f); horizontalLineTo(12f)
                arcToRelative(3f, 3f, 0f, false, true, 3f, 3f); verticalLineTo(11f)
                arcToRelative(3f, 3f, 0f, false, true, -6f, 0f); verticalLineTo(6f)
                arcToRelative(3f, 3f, 0f, false, true, 3f, -3f); close()
                moveTo(19f, 10f); verticalLineTo(11f)
                arcToRelative(7f, 7f, 0f, false, true, -14f, 0f); verticalLineTo(10f)
                moveTo(12f, 18f); verticalLineTo(21f); moveTo(8.5f, 21f); horizontalLineTo(15.5f)
            }
        }
    }
    val Stop: ImageVector by lazy {
        strokeIcon("Stop") { linePath { moveTo(7f, 7f); horizontalLineTo(17f); verticalLineTo(17f); horizontalLineTo(7f); close() } }
    }
    val Pause: ImageVector by lazy {
        strokeIcon("Pause") { linePath { moveTo(9f, 5f); verticalLineTo(19f); moveTo(15f, 5f); verticalLineTo(19f) } }
    }
    val Play: ImageVector by lazy {
        strokeIcon("Play") { linePath { moveTo(7f, 5f); lineTo(19f, 12f); lineTo(7f, 19f); close() } }
    }
    val History: ImageVector by lazy {
        strokeIcon("History") {
            linePath {
                moveTo(3f, 12f); arcToRelative(9f, 9f, 0f, true, false, 3f, -6.7f)
                moveTo(3f, 4f); verticalLineTo(9f); horizontalLineTo(8f)
                moveTo(12f, 7.5f); verticalLineTo(12f); lineTo(15f, 14f)
            }
        }
    }
    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            linePath {
                moveTo(4f, 6f); horizontalLineTo(20f); moveTo(4f, 12f); horizontalLineTo(20f); moveTo(4f, 18f); horizontalLineTo(20f)
                moveTo(8f, 4f); verticalLineTo(8f); moveTo(15f, 10f); verticalLineTo(14f); moveTo(10f, 16f); verticalLineTo(20f)
            }
        }
    }
    val Back: ImageVector by lazy {
        strokeIcon("Back") { linePath { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) } }
    }
    val Close: ImageVector by lazy {
        strokeIcon("Close") { linePath { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) } }
    }
    val Add: ImageVector by lazy {
        strokeIcon("Add") { linePath { moveTo(12f, 5f); verticalLineTo(19f); moveTo(5f, 12f); horizontalLineTo(19f) } }
    }
    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            linePath {
                moveTo(4f, 7f); horizontalLineTo(20f); moveTo(9f, 7f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(7f)
                moveTo(6f, 7f); lineTo(7f, 20f); horizontalLineTo(17f); lineTo(18f, 7f)
                moveTo(10f, 11f); verticalLineTo(16f); moveTo(14f, 11f); verticalLineTo(16f)
            }
        }
    }
    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            linePath {
                moveTo(9f, 9f); horizontalLineTo(19f); verticalLineTo(19f); horizontalLineTo(9f); close()
                moveTo(5f, 15f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineTo(15f)
            }
        }
    }
    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            linePath {
                moveTo(12f, 15f); verticalLineTo(4f); moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
                moveTo(5f, 13f); verticalLineTo(19f); horizontalLineTo(19f); verticalLineTo(13f)
            }
        }
    }
    val Edit: ImageVector by lazy {
        strokeIcon("Edit") { linePath { moveTo(4f, 20f); horizontalLineTo(8f); lineTo(19f, 9f); lineTo(15f, 5f); lineTo(4f, 16f); close() } }
    }
    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            linePath {
                moveTo(20f, 11f); arcToRelative(8f, 8f, 0f, true, false, -2.3f, 5.7f)
                moveTo(20f, 4f); verticalLineTo(11f); horizontalLineTo(13f)
            }
        }
    }
    val Check: ImageVector by lazy {
        strokeIcon("Check") { linePath { moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f) } }
    }
    val Warning: ImageVector by lazy {
        strokeIcon("Warning") {
            linePath {
                moveTo(12f, 4f); lineTo(21f, 19f); horizontalLineTo(3f); close()
                moveTo(12f, 10f); verticalLineTo(14f); moveTo(12f, 17f); verticalLineTo(17.2f)
            }
        }
    }
    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp") { linePath { moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f) } }
    }
    val ArrowDown: ImageVector by lazy {
        strokeIcon("ArrowDown") { linePath { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) } }
    }
    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            linePath {
                moveTo(2.5f, 12f); reflectiveCurveTo(6f, 6f, 12f, 6f); reflectiveCurveTo(21.5f, 12f, 21.5f, 12f)
                reflectiveCurveTo(18f, 18f, 12f, 18f); reflectiveCurveTo(2.5f, 12f, 2.5f, 12f); close()
                moveTo(12f, 9.5f); arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, 5f); arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, -5f)
            }
        }
    }
    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            linePath {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(9.9f, 9.9f); arcToRelative(3f, 3f, 0f, false, false, 4.2f, 4.2f)
                moveTo(6.3f, 6.8f); curveTo(4.2f, 8.2f, 2.8f, 10.3f, 2.5f, 12f); curveTo(3.5f, 14.5f, 7f, 18f, 12f, 18f)
                curveTo(13.8f, 18f, 15.5f, 17.5f, 16.9f, 16.7f)
            }
        }
    }
    val Code: ImageVector by lazy {
        strokeIcon("Code") {
            linePath {
                moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f)
                moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f); moveTo(14f, 5f); lineTo(10f, 19f)
            }
        }
    }
    val Keyboard: ImageVector by lazy {
        strokeIcon("Keyboard") {
            linePath {
                moveTo(3f, 6f); horizontalLineTo(21f); verticalLineTo(18f); horizontalLineTo(3f); close()
                moveTo(7f, 10f); horizontalLineTo(7.5f); moveTo(11.5f, 10f); horizontalLineTo(12.5f)
                moveTo(16.5f, 10f); horizontalLineTo(17f); moveTo(8f, 14f); horizontalLineTo(16f)
            }
        }
    }
    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            linePath {
                moveTo(11f, 4f); arcToRelative(7f, 7f, 0f, true, false, 0f, 14f); arcToRelative(7f, 7f, 0f, true, false, 0f, -14f)
                moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
            }
        }
    }
}
