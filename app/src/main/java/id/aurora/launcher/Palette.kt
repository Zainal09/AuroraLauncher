package id.aurora.launcher

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

class Palette(val dark: Boolean, accent: Long, glassAlpha: Float) {
    val accent = Color(accent)
    val text = if (dark) Color.White else Color(0xFF111418)
    val subtext = text.copy(alpha = 0.7f)
    val glass = Color.White.copy(alpha = glassAlpha)
    val border = text.copy(alpha = 0.18f)
    /** Panel overlay hampir pekat: tanpa blur nyata, konten di belakang tidak boleh tembus. */
    val panel = if (dark) Color(0xF21C1C2E) else Color(0xF5FFFFFF)
    val scrim = Color.Black.copy(alpha = if (dark) 0.45f else 0.25f)
    val background: Brush = Brush.verticalGradient(
        if (dark) listOf(Color(0xFF1B1F3B), Color(0xFF3A2C5E), Color(0xFF0F3D4C))
        else listOf(Color(0xFFDCE8FF), Color(0xFFF3E4FF), Color(0xFFD8F3F0)),
    )
}
