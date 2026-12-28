package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVibeVisualConfig

/**
 * Clean, flat matte card surface styled like the Ridmik Keyboard app,
 * harmonized with the active Theme Studio preset.
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(14.dp),
    accentGlow: Color = MaterialTheme.colorScheme.outline,
    secondaryGlow: Color = MaterialTheme.colorScheme.outline,
    borderWidth: Dp = 1.dp,
    alpha: Float = 1f,
    elevation: Dp = 0.dp
): Modifier {
    val visual = LocalVibeVisualConfig.current
    val baseSurface = visual.preset.surface
    val hairlineColor = visual.preset.border

    return this
        .clip(shape)
        .background(baseSurface)
        .border(
            width = borderWidth.coerceAtMost(1.dp),
            color = hairlineColor,
            shape = shape
        )
}

/**
 * Clean flat tactile button/chip surface (no heavy bevel or glow) matching Ridmik simplicity.
 */
@Composable
fun Modifier.claySurface(
    baseColor: Color,
    cornerRadius: Dp = 12.dp,
    elevation: Dp = 0.dp,
    highlightAlpha: Float = 0.0f
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(baseColor)
}

/**
 * Tactile press-scale + haptic tap feedback modifier for VibeKey buttons & pills.
 */
fun Modifier.tactileClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val hapticsOn = LocalVibeVisualConfig.current.buttonHapticsEnabled
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 550f),
        label = "tactile_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onClick = {
                if (hapticsOn) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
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
