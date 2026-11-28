package com.rangelreale.tlptclock.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val RAYS = 8
private const val RAY_START = 7.5f
private const val RAY_END = 10f

/** A sun, a disc with eight rays, for the keep-the-screen-on button. The core icon set has none. */
val SunIcon: ImageVector by lazy {
    ImageVector.Builder("Sun", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 7.5f)
            arcToRelative(4.5f, 4.5f, 0f, true, true, 0f, 9f)
            arcToRelative(4.5f, 4.5f, 0f, true, true, 0f, -9f)
            close()
        }
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            for (i in 0 until RAYS) {
                val angle = i * 2 * PI / RAYS
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                moveTo(12f + dx * RAY_START, 12f + dy * RAY_START)
                lineTo(12f + dx * RAY_END, 12f + dy * RAY_END)
            }
        }
    }.build()
}
