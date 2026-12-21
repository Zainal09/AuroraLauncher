package id.aurora.launcher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Permukaan kaca: isi bergradasi, tepi bercahaya, bayangan lembut (opsional). */
fun Modifier.glass(p: Palette, radius: Dp, elevation: Dp = 0.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, ambientColor = p.shadow, spotColor = p.shadow) else Modifier)
        .clip(shape)
        .background(p.glassBrush)
        .border(1.dp, p.rim, shape)
}

/** Mengecil sedikit saat ditekan, lalu membal kembali. */
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.90f): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (down) pressed else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/** Latar Aurora: gradasi dasar dengan tiga bercak cahaya yang melayang pelan. */
@Composable
fun AuroraBackground(p: Palette, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "aurora")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0f, infiniteRepeatable(tween(34000, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val strength = if (p.dark) 1f else 0.8f
    Box(
        modifier
            .background(p.background)
            .drawBehind {
                fun blob(cx: Float, cy: Float, r: Float, c: Color) {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(cx, cy), radius = r),
                        radius = r,
                        center = Offset(cx, cy),
                    )
                }
                val w = size.width
                val h = size.height
                blob(w * (0.15f + 0.6f * a), h * (0.16f + 0.12f * b), w * 0.95f, p.accent.copy(alpha = 0.42f * strength))
                blob(w * (0.95f - 0.6f * b), h * (0.52f + 0.14f * a), w * 0.9f, Color(0xFFB85CFF).copy(alpha = 0.34f * strength))
                blob(w * (0.25f + 0.45f * a), h * (0.95f - 0.2f * b), w * 0.85f, Color(0xFF30D5C8).copy(alpha = 0.28f * strength))
            },
    )
}
