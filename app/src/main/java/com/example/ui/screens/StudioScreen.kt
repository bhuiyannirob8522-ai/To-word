package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppSettings
import com.example.data.DEFAULT_STARTER_PHRASES
import com.example.data.StarterPhrase
import com.example.data.TransformMode
import com.example.data.TransformUiState
import com.example.data.TranslateStyle
import com.example.ui.StudioState
import com.example.ui.components.JsonPayloadCard
import com.example.ui.components.ModePillBadge
import com.example.ui.components.StyleSegmentedBar
import com.example.ui.components.TranslationShimmer
import com.example.ui.components.VibeBrandMark
import com.example.ui.components.containsBengaliScript
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay

@Composable
fun StudioScreen(
    studioState: StudioState,
    settings: AppSettings,
    onInputChanged: (String) -> Unit,
    onStyleSelected: (TranslateStyle) -> Unit,
    onTransformClicked: () -> Unit,
    onClearInput: () -> Unit,
    onSwapOutputToInput: () -> Unit,
    onStarterSelected: (String) -> Unit,
    onToggleAutoTransform: (Boolean) -> Unit,
    onToggleJsonPreview: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }

    var copiedOutput by remember { mutableStateOf(false) }
    LaunchedEffect(copiedOutput) {
        if (copiedOutput) {
            delay(1800L)
            copiedOutput = false
        }
    }

    val showJson = studioState.jsonExpandedOverride ?: settings.showJsonPreview
    val isLoading = studioState.transformState is TransformUiState.Loading
    val inputHasBengali = remember(studioState.inputText) {
        containsBengaliScript(studioState.inputText)
    }

    val lime = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val magenta = MaterialTheme.colorScheme.tertiary

    val styleAccent by animateColorAsState(
        targetValue = if (studioState.selectedStyle == TranslateStyle.GEN_Z) lime else cyan,
        animationSpec = tween(durationMillis = 380),
        label = "ambient_accent"
    )
    val styleSecondaryAccent by animateColorAsState(
        targetValue = if (studioState.selectedStyle == TranslateStyle.GEN_Z) cyan else lime,
        animationSpec = tween(durationMillis = 380),
        label = "ambient_secondary"
    )
    val styleOnAccent by animateColorAsState(
        targetValue = if (studioState.selectedStyle == TranslateStyle.GEN_Z) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondary
        },
        animationSpec = tween(durationMillis = 360),
        label = "on_ambient_accent"
    )

    // Subtle breathing aura motion behind the studio
    val auraTransition = rememberInfiniteTransition(label = "aura")
    val orbDrift by auraTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Primary breathing light orb
                val orb1Center = Offset(
                    x = size.width * (0.24f + 0.14f * orbDrift),
                    y = size.height * (0.06f + 0.04f * orbDrift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(styleAccent.copy(alpha = 0.15f), Color.Transparent),
                        center = orb1Center,
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = orb1Center
                )
                // Secondary atmospheric orb
                val orb2Center = Offset(
                    x = size.width * (0.86f - 0.12f * orbDrift),
                    y = size.height * (0.22f - 0.05f * orbDrift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(styleSecondaryAccent.copy(alpha = 0.10f), Color.Transparent),
                        center = orb2Center,
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = orb2Center
                )
                // Whisper magenta glow at bottom edge
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(magenta.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.92f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.5f, size.height * 0.92f)
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Flagship luminous header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VibeBrandMark(accentColor = styleAccent)
                        Column {
                            Text(
                                text = stringResource(R.string.studio_title),
                                style = TextStyle(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 23.sp,
                                    letterSpacing = (-0.6).sp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.onBackground,
                                            styleAccent
                                        )
                                    )
                                )
                            )
                            Text(
                                text = stringResource(R.string.studio_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.3.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (settings.autoTransform) {
                                styleAccent.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (settings.autoTransform) {
                                    styleAccent.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onToggleAutoTransform(!settings.autoTransform) }
                                .testTag("toggle_live_mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (settings.autoTransform) styleAccent
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                )
                                Text(
                                    text = stringResource(
                                        if (settings.autoTransform) R.string.live_indicator else R.string.manual_indicator
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (settings.autoTransform) {
                                        styleAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = onToggleJsonPreview,
                            modifier = Modifier.testTag("toggle_json_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DataObject,
                                contentDescription = stringResource(R.string.cd_toggle_json),
                                tint = if (showJson) cyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Sculpted 2-option Pill Toggle: Gen-Z | Normal English
                StyleSegmentedBar(
                    selected = studioState.selectedStyle,
                    onSelect = onStyleSelected
                )

                // Iridescent-Border Glass Input Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.98f)
                                )
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    styleAccent.copy(alpha = if (studioState.inputText.isNotBlank()) 0.55f else 0.28f),
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    styleSecondaryAccent.copy(alpha = 0.22f)
                                )
                            ),
                            shape = RoundedCornerShape(30.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.input_label),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                                color = styleAccent.copy(alpha = 0.8f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val clipText = clipboard?.primaryClip
                                            ?.getItemAt(0)
                                            ?.coerceToText(context)
                                            ?.toString()
                                        if (!clipText.isNullOrBlank()) {
                                            onInputChanged(clipText)
                                        }
                                    },
                                    modifier = Modifier.testTag("paste_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = stringResource(R.string.cd_paste_input),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (studioState.inputText.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearInput,
                                        modifier = Modifier.testTag("clear_input_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_input),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 114.dp)
                                .padding(end = 8.dp, top = 6.dp, bottom = 14.dp)
                        ) {
                            if (studioState.inputText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.input_placeholder),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontSize = 20.sp,
                                        lineHeight = 29.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                )
                            }
                            BasicTextField(
                                value = studioState.inputText,
                                onValueChange = onInputChanged,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = if (inputHasBengali) {
                                        NotoSansBengaliFontFamily
                                    } else {
                                        PlusJakartaSansFontFamily
                                    },
                                    fontSize = 21.sp,
                                    lineHeight = 30.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(styleAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 106.dp)
                                    .testTag("studio_input_field")
                            )
                        }

                        // Sculpted Luminous Gradient Translate Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            styleAccent,
                                            if (studioState.selectedStyle == TranslateStyle.GEN_Z) {
                                                styleAccent.copy(alpha = 0.88f)
                                            } else {
                                                styleAccent.copy(alpha = 0.9f)
                                            }
                                        )
                                    )
                                )
                                .clickable(enabled = !isLoading, onClick = onTransformClicked)
                                .testTag("transform_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 15.dp)
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.2.dp,
                                        color = styleOnAccent
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (studioState.selectedStyle == TranslateStyle.GEN_Z) {
                                            Icons.Rounded.AutoAwesome
                                        } else {
                                            Icons.Rounded.Translate
                                        },
                                        contentDescription = null,
                                        tint = styleOnAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (isLoading) R.string.action_transforming else R.string.action_transform
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.3.sp
                                    ),
                                    color = styleOnAccent
                                )
                            }
                        }
                    }
                }

                // Editorial Result Area
                AnimatedContent(
                    targetState = studioState.transformState,
                    transitionSpec = {
                        (fadeIn(tween(240)) + expandVertically(tween(240))) togetherWith
                            (fadeOut(tween(150)) + shrinkVertically(tween(150)))
                    },
                    label = "result_card_anim"
                ) { state ->
                    when (state) {
                        TransformUiState.Idle -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.starter_phrases_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(DEFAULT_STARTER_PHRASES, key = { it.id }) { phrase ->
                                        MinimalStarterPill(
                                            phrase = phrase,
                                            onClick = { onStarterSelected(phrase.text) }
                                        )
                                    }
                                }
                            }
                        }

                        TransformUiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(30.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .border(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                styleAccent.copy(alpha = 0.4f),
                                                styleSecondaryAccent.copy(alpha = 0.25f)
                                            )
                                        ),
                                        RoundedCornerShape(30.dp)
                                    )
                                    .padding(24.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text(
                                        text = stringResource(R.string.action_transforming),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = styleAccent
                                    )
                                    TranslationShimmer(accentColor = styleAccent)
                                }
                            }
                        }

                        is TransformUiState.Error -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = onDismissError,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.cancel),
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                        TextButton(
                                            onClick = onTransformClicked,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("retry_transform_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.retry),
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is TransformUiState.Success -> {
                            val isBangla = state.result.mode == TransformMode.EN_TO_BN ||
                                containsBengaliScript(state.result.output)
                            val cardAccent = when (state.result.mode) {
                                TransformMode.BN_TO_GENZ_EN -> lime
                                TransformMode.BN_TO_NORMAL_EN -> cyan
                                TransformMode.EN_TO_BN -> cyan
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(30.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    cardAccent.copy(alpha = 0.09f),
                                                    MaterialTheme.colorScheme.surfaceContainerLow
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.2.dp,
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    cardAccent.copy(alpha = 0.52f),
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                    magenta.copy(alpha = 0.2f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(30.dp)
                                        )
                                        .padding(24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            ModePillBadge(mode = state.result.mode)
                                            Text(
                                                text = if (state.result.latencyMs == 0L) "instant" else "${state.result.latencyMs} ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cardAccent.copy(alpha = 0.85f)
                                            )
                                        }

                                        Text(
                                            text = state.result.output,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = if (isBangla) {
                                                    NotoSansBengaliFontFamily
                                                } else {
                                                    PlusJakartaSansFontFamily
                                                },
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = if (isBangla) 24.sp else 23.sp,
                                                lineHeight = if (isBangla) 35.sp else 31.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("transformed_output_text")
                                        )

                                        AnimatedVisibility(
                                            visible = showJson,
                                            enter = fadeIn() + expandVertically(),
                                            exit = fadeOut() + shrinkVertically()
                                        ) {
                                            JsonPayloadCard(
                                                rawJson = state.result.rawJson,
                                                onCopyJson = {
                                                    clipboard?.setPrimaryClip(
                                                        ClipData.newPlainText(
                                                            "VibeKey JSON",
                                                            state.result.rawJson
                                                        )
                                                    )
                                                }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (copiedOutput) {
                                                    cardAccent.copy(alpha = 0.22f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (copiedOutput) cardAccent.copy(alpha = 0.5f) else Color.Transparent
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable {
                                                        clipboard?.setPrimaryClip(
                                                            ClipData.newPlainText(
                                                                "VibeKey Output",
                                                                state.result.output
                                                            )
                                                        )
                                                        copiedOutput = true
                                                    }
                                                    .testTag("copy_output_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (copiedOutput) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                        contentDescription = stringResource(R.string.cd_copy_output),
                                                        tint = if (copiedOutput) cardAccent else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = stringResource(
                                                            if (copiedOutput) R.string.action_copied else R.string.action_copy
                                                        ),
                                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                                        color = if (copiedOutput) cardAccent else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = onSwapOutputToInput,
                                                    modifier = Modifier.testTag("swap_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SwapVert,
                                                        contentDescription = stringResource(R.string.cd_swap_to_input),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_TEXT, state.result.output)
                                                        }
                                                        context.startActivity(
                                                            Intent.createChooser(sendIntent, "Share via")
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("share_output_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Share,
                                                        contentDescription = stringResource(R.string.cd_share_output),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(DEFAULT_STARTER_PHRASES, key = { it.id }) { phrase ->
                                        MinimalStarterPill(
                                            phrase = phrase,
                                            onClick = { onStarterSelected(phrase.text) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun MinimalStarterPill(
    phrase: StarterPhrase,
    onClick: () -> Unit
) {
    val isBengali = containsBengaliScript(phrase.text)
    val dotColor = if (!phrase.isEnglishInput) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    Surface(
        modifier = Modifier
            .widthIn(max = 250.dp)
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("starter_${phrase.id}"),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = phrase.text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (isBengali) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily,
                    fontSize = 13.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
