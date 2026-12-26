package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TransformMode
import com.example.data.TranslateStyle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotoSansBengaliFontFamily

fun containsBengaliScript(text: String): Boolean =
    text.any { it in '\u0980'..'\u09FF' }

@Composable
fun StyleSegmentedBar(
    selected: TranslateStyle,
    onSelect: (TranslateStyle) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    // Clean frosted pill track with soft clay active pill
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(999.dp),
                alpha = 0.72f,
                elevation = 4.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TranslateStyle.entries.forEach { style ->
                val isSelected = style == selected
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                    label = "style_pill_fg"
                )
                val iconRes = when (style) {
                    TranslateStyle.GEN_Z -> R.drawable.ic_ui_sparkles
                    TranslateStyle.NORMAL -> R.drawable.ic_ui_translate
                }
                val label = when (style) {
                    TranslateStyle.GEN_Z -> stringResource(R.string.style_genz)
                    TranslateStyle.NORMAL -> stringResource(R.string.style_normal)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .then(
                            if (isSelected) {
                                Modifier.claySurface(
                                    baseColor = primary,
                                    cornerRadius = 999.dp,
                                    elevation = 5.dp,
                                    highlightAlpha = 0.24f
                                )
                            } else {
                                Modifier.clip(RoundedCornerShape(999.dp))
                            }
                        )
                        .clickable { onSelect(style) }
                        .testTag("style_${style.wireValue}")
                        .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp
                            ),
                            color = fgColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModePillBadge(
    mode: TransformMode?,
    modifier: Modifier = Modifier
) {
    val containerColor = when (mode) {
        TransformMode.BN_TO_GENZ_EN -> MaterialTheme.colorScheme.primaryContainer
        TransformMode.BN_TO_NORMAL_EN -> MaterialTheme.colorScheme.secondaryContainer
        TransformMode.EN_TO_BN -> MaterialTheme.colorScheme.secondaryContainer
        null -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (mode) {
        TransformMode.BN_TO_GENZ_EN -> MaterialTheme.colorScheme.onPrimaryContainer
        TransformMode.BN_TO_NORMAL_EN -> MaterialTheme.colorScheme.onSecondaryContainer
        TransformMode.EN_TO_BN -> MaterialTheme.colorScheme.onSecondaryContainer
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = when (mode) {
        TransformMode.BN_TO_GENZ_EN -> stringResource(R.string.mode_bn_to_en)
        TransformMode.BN_TO_NORMAL_EN -> stringResource(R.string.mode_bn_to_normal_en)
        TransformMode.EN_TO_BN -> stringResource(R.string.mode_en_to_bn)
        null -> stringResource(R.string.mode_auto)
    }

    Box(
        modifier = modifier.claySurface(
            baseColor = containerColor,
            cornerRadius = 999.dp,
            elevation = 4.dp,
            highlightAlpha = 0.25f
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = if (mode == TransformMode.EN_TO_BN) NotoSansBengaliFontFamily else JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TranslationShimmer(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -320f,
        targetValue = 980f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val brush = Brush.linearGradient(
        colors = listOf(
            base.copy(alpha = 0.40f),
            accentColor.copy(alpha = 0.18f),
            base.copy(alpha = 0.40f)
        ),
        start = Offset(shift, 0f),
        end = Offset(shift + 360f, 0f)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .height(18.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(brush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(18.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(brush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(brush)
        )
    }
}

@Composable
fun JsonPayloadCard(
    rawJson: String,
    onCopyJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(18.dp),
                accentGlow = MaterialTheme.colorScheme.secondary,
                secondaryGlow = MaterialTheme.colorScheme.primary,
                alpha = 0.45f,
                elevation = 4.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ui_code),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = rawJson,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    lineHeight = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onCopyJson,
                modifier = Modifier.testTag("copy_json_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_kb_copy),
                    contentDescription = stringResource(R.string.cd_copy_json),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun VibeBrandMark(
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .glassPanel(
                shape = RoundedCornerShape(14.dp),
                alpha = 0.85f,
                elevation = 4.dp
            )
            .padding(2.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_vibekey_logo_pro_1798288483895),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(13.dp))
        )
    }
}
