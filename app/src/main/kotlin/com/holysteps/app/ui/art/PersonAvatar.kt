package com.holysteps.app.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Head-and-shoulders portrait of a [FigureStyle] — the same person as their
 * full-body figure, sized for member lists and avatars.
 */
@Composable
fun PersonAvatar(style: FigureStyle, size: Dp = 40.dp, background: Color = Color(0xFFEDE9FE), modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, w)) }
        clipPath(circle) {
            drawRect(background)
            val cx = w / 2f
            // Shoulders
            drawRoundRect(style.top, Offset(w * 0.14f, w * 0.70f), Size(w * 0.72f, w * 0.5f), CornerRadius(w * 0.24f, w * 0.24f))
            // Neck
            drawRect(style.skin, Offset(cx - w * 0.07f, w * 0.56f), Size(w * 0.14f, w * 0.16f))
            val headR = w * 0.19f
            val headC = Offset(cx, w * 0.42f)
            // Hair behind the head (bob / ponytail / bun volume)
            when (style.hairStyle) {
                HairStyle.BOB -> drawRoundRect(style.hair, Offset(cx - headR * 1.18f, headC.y - headR * 1.12f), Size(headR * 2.36f, headR * 2.25f), CornerRadius(headR, headR))
                HairStyle.PONYTAIL -> drawOval(style.hair, Offset(cx + headR * 0.55f, headC.y - headR * 0.2f), Size(headR * 0.75f, headR * 1.5f))
                HairStyle.BUN -> drawCircle(style.hair, headR * 0.55f, Offset(cx, headC.y - headR * 1.15f))
                else -> Unit
            }
            drawCircle(style.skin, headR, headC)
            // Hair cap
            drawArc(
                style.hair, 180f, 180f, true,
                Offset(cx - headR * 1.06f, headC.y - headR * 1.12f), Size(headR * 2.12f, headR * 1.7f)
            )
        }
    }
}
