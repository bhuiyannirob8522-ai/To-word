package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
    val lime = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        if (selected == TranslateStyle.GEN_Z) lime.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.colorScheme.outlineVariant,
                        if (selected == TranslateStyle.NORMAL) cyan.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                    )
                ),
                shape = RoundedCornerShape(999.dp)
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
                val activeBrush = when (style) {
                    TranslateStyle.GEN_Z -> Brush.horizontalGradient(
                        listOf(lime, lime.copy(alpha = 0.84f))
                    )
                    TranslateStyle.NORMAL -> Brush.horizontalGradient(
                        listOf(cyan, cyan.copy(alpha = 0.84f))
                    )
                }
                val activeTextColor = when (style) {
                    TranslateStyle.GEN_Z -> MaterialTheme.colorScheme.onPrimary
                    TranslateStyle.NORMAL -> MaterialTheme.colorScheme.onSecondary
                }
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
                    label = "style_pill_fg"
                )
                val icon: ImageVector = when (style) {
                    TranslateStyle.GEN_Z -> Icons.Rounded.AutoAwesome
                    TranslateStyle.NORMAL -> Icons.Rounded.Translate
                }
                val label = when (style) {
                    TranslateStyle.GEN_Z -> stringResource(R.string.style_genz)
                    TranslateStyle.NORMAL -> stringResource(R.string.style_normal)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .then(
                            if (isSelected) Modifier.background(activeBrush)
                            else Modifier.background(Color.Transparent)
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
                            imageVector = icon,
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
        TransformMode.BN_TO_GENZ_EN -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        TransformMode.BN_TO_NORMAL_EN -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        TransformMode.EN_TO_BN -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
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

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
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
            base.copy(alpha = 0.35f),
            accentColor.copy(alpha = 0.32f),
            secondaryAccent.copy(alpha = 0.28f),
            base.copy(alpha = 0.35f)
        ),
        start = Offset(shift, 0f),
        end = Offset(shift + 380f, 0f)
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.DataObject,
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
                    imageVector = Icons.Rounded.ContentCopy,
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
    val secondary = MaterialTheme.colorScheme.secondary
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_vibekey_logo_pro_1798288483895)
    } else {
        null
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(accentColor.copy(alpha = 0.7f), secondary.copy(alpha = 0.7f))
                )
            )
            .padding(1.5.dp)
    ) {
        AsyncImage(
            model = R.drawable.ic_vibekey_logo_pro_1798288483895,
            contentDescription = stringResource(R.string.app_name),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.5.dp))
        )
    }
}
