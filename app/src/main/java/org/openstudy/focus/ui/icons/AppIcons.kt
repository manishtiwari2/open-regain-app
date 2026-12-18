package org.openstudy.focus.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Original, project-owned vector icons.
 *
 * OpenStudy Focus deliberately avoids the huge `material-icons-extended`
 * artifact: these small hand-drawn 24×24 icons keep the APK lean while
 * covering everything the UI needs. All of them are tinted automatically by
 * Material's `Icon` composable.
 */
object AppIcons {

    /** Stopwatch-style timer (focus sessions). */
    val Timer: ImageVector by lazy {
        build("Timer") {
            // Top button/stem.
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 2.5f)
                lineTo(12f, 5.5f)
            }
            // Clock face.
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 6.5f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 20.5f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 6.5f)
            }
            // Hands.
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 13.5f)
                lineTo(12f, 9.5f)
                moveTo(12f, 13.5f)
                lineTo(15.5f, 15.5f)
            }
        }
    }

    /** 2×2 grid of squares (app picker tab). */
    val Widgets: ImageVector by lazy {
        build("Widgets") {
            path(fill = SolidColor(Color.Black)) {
                square(3f, 3f, 7f)
                square(14f, 3f, 7f)
                square(3f, 14f, 7f)
                square(14f, 14f, 7f)
            }
        }
    }

    /** Three rising bars (statistics tab). */
    val BarChart: ImageVector by lazy {
        build("BarChart") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 20f)
                lineTo(4f, 10f)
                lineTo(8f, 10f)
                lineTo(8f, 20f)
                close()
                moveTo(10f, 20f)
                lineTo(10f, 4f)
                lineTo(14f, 4f)
                lineTo(14f, 20f)
                close()
                moveTo(16f, 20f)
                lineTo(16f, 13f)
                lineTo(20f, 13f)
                lineTo(20f, 20f)
                close()
            }
        }
    }

    /** Shield (accessibility/blocking status). */
    val Shield: ImageVector by lazy {
        build("Shield") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.5f)
                lineTo(19.5f, 5.5f)
                lineTo(19.5f, 11.5f)
                curveTo(19.5f, 16.8f, 16.2f, 20.9f, 12f, 21.8f)
                curveTo(7.8f, 20.9f, 4.5f, 16.8f, 4.5f, 11.5f)
                lineTo(4.5f, 5.5f)
                close()
            }
        }
    }

    /** Two vertical bars (pause). */
    val Pause: ImageVector by lazy {
        build("Pause") {
            path(fill = SolidColor(Color.Black)) {
                square(6.5f, 5f, 4f)
                square(13.5f, 5f, 4f)
            }
        }
    }

    /** Solid square (stop). */
    val Stop: ImageVector by lazy {
        build("Stop") {
            path(fill = SolidColor(Color.Black)) {
                square(6f, 6f, 12f)
            }
        }
    }

    /** Circle with a diagonal slash (blocked app screen). */
    val Block: ImageVector by lazy {
        build("Block") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 4f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 20f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 4f)
                moveTo(6.3f, 6.3f)
                lineTo(17.7f, 17.7f)
            }
        }
    }

    private fun build(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun PathBuilder.square(x: Float, y: Float, size: Float) {
        moveTo(x, y)
        lineTo(x + size, y)
        lineTo(x + size, y + size)
        lineTo(x, y + size)
        close()
    }
}
