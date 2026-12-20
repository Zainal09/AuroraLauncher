package id.aurora.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

/** Menggambar ikon dari data path SVG (kotak 24x24), diwarnai [tint]. */
@Composable
fun IconGlyph(pathData: String, tint: Color, iconSize: Dp, modifier: Modifier = Modifier) {
    val path = remember(pathData) { PathParser().parsePathString(pathData).toPath() }
    Canvas(modifier.size(iconSize)) {
        scale(scale = this.size.minDimension / 24f, pivot = Offset.Zero) {
            drawPath(path, tint)
        }
    }
}
