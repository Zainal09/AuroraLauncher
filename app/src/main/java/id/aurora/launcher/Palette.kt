package id.aurora.launcher

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

class Palette(val dark: Boolean, accent: Long, val glassAlpha: Float, panelAlpha: Float) {
    val accent = Color(accent)
    val text = if (dark) Color.White else Color(0xFF111418)
    val subtext = text.copy(alpha = 0.7f)
    val glass = Color.White.copy(alpha = glassAlpha)
    val border = text.copy(alpha = 0.18f)
    /** Tepi kaca: terang di sudut kiri-atas, memudar ke kanan-bawah (efek cahaya jatuh dari atas). */
    val rim: Brush = Brush.linearGradient(
        if (dark) listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f))
        else listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.70f)),
    )
    val glassBrush: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = (glassAlpha * 1.4f).coerceAtMost(0.95f)), Color.White.copy(alpha = glassAlpha * 0.8f)),
    )
    val shadow = Color.Black.copy(alpha = if (dark) 0.55f else 0.28f)
    /** Panel overlay. Bening bila latar sungguh buram (Android 12+), hampir pekat bila tidak. */
    val panel = (if (dark) Color(0xFF1C1C2E) else Color.White).copy(alpha = panelAlpha)
    val scrim = Color.Black.copy(alpha = if (dark) 0.45f else 0.25f)
    val background: Brush = Brush.verticalGradient(
        if (dark) listOf(Color(0xFF1B1F3B), Color(0xFF3A2C5E), Color(0xFF0F3D4C))
        else listOf(Color(0xFFDCE8FF), Color(0xFFF3E4FF), Color(0xFFD8F3F0)),
    )
}
