package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean, understated frosted glass surface with subtle monochrome specular rim
 * and gentle depth — calm and minimal with zero rainbow/neon glare.
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(28.dp),
    accentGlow: Color = MaterialTheme.colorScheme.outline,
    secondaryGlow: Color = MaterialTheme.colorScheme.outline,
    borderWidth: Dp = 1.dp,
    alpha: Float = 0.78f,
    elevation: Dp = 6.dp
): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminanceApprox() < 0.5f
    val baseSurface = if (isDark) Color(0xFF191D26) else Color.White
    val rimColorTop = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.95f)
    val rimColorBottom = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFFCBD2DF).copy(alpha = 0.65f)

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (isDark) Color.Black.copy(alpha = 0.38f) else Color.Black.copy(alpha = 0.06f),
            spotColor = if (isDark) Color.Black.copy(alpha = 0.32f) else Color.Black.copy(alpha = 0.06f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    baseSurface.copy(alpha = (alpha + 0.08f).coerceAtMost(0.96f)),
                    baseSurface.copy(alpha = alpha)
                )
            )
        )
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(rimColorTop, rimColorBottom)
            ),
            shape = shape
        )
}

/**
 * Soft minimal Claymorphic surface with gentle convex gradient and subtle inner highlight.
 */
@Composable
fun Modifier.claySurface(
    baseColor: Color,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
    highlightAlpha: Float = 0.24f
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val topLight = blendWithWhite(baseColor, 0.12f)
    val bottomDeep = blendWithBlack(baseColor, 0.12f)

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.18f),
            spotColor = Color.Black.copy(alpha = 0.16f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(topLight, baseColor, bottomDeep)
            )
        )
        .drawWithContent {
            drawContent()
            val radiusPx = cornerRadius.toPx()
            val strokePx = 1.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = highlightAlpha),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.4f
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx)
            )
        }
}

private fun blendWithWhite(color: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = color.red + (1f - color.red) * t,
        green = color.green + (1f - color.green) * t,
        blue = color.blue + (1f - color.blue) * t,
        alpha = color.alpha
    )
}

private fun blendWithBlack(color: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = color.red * (1f - t),
        green = color.green * (1f - t),
        blue = color.blue * (1f - t),
        alpha = color.alpha
    )
}

private fun Color.luminanceApprox(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
