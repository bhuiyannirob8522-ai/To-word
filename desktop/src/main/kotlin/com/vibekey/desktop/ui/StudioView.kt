package com.vibekey.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibekey.desktop.model.AvroComposerState
import com.vibekey.desktop.model.DESKTOP_STARTER_PHRASES
import com.vibekey.desktop.model.TransformUiState
import com.vibekey.desktop.model.TranslateStyle

@Composable
fun StudioView(
    inputField: TextFieldValue,
    avroState: AvroComposerState,
    selectedStyle: TranslateStyle,
    transformState: TransformUiState,
    showJsonPreview: Boolean,
    hasApiKey: Boolean,
    inputFocusRequester: FocusRequester,
    onInputChanged: (TextFieldValue) -> Unit,
    onCommitCandidate: (Int) -> Unit,
    onToggleAvro: () -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onTranslate: () -> Unit,
    onCopyOutput: () -> Unit,
    onFlipOutput: () -> Unit,
    onToggleJson: () -> Unit,
    onStarterClick: (String) -> Unit,
    onOpenEmoji: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Optional subtle banner when no Gemini API key is configured yet
        if (!hasApiKey) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Avro Bangla typing, Emoji & History work offline right now. Add a Gemini API key in Settings for AI translation.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text("Open Settings")
                    }
                }
            }
        }

        // INPUT · Glass Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(20.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "INPUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (avroState.enabled) colors.primaryContainer else colors.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (avroState.enabled) colors.primary.copy(alpha = 0.4f) else colors.outline
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onToggleAvro)
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Keyboard,
                                contentDescription = null,
                                tint = if (avroState.enabled) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (avroState.enabled) "অভ্র Avro ON" else "EN Direct",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (avroState.enabled) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "${inputField.text.length} chars",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 126.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.background.copy(alpha = 0.52f))
                    .padding(14.dp)
            ) {
                if (inputField.text.isEmpty()) {
                    Text(
                        text = if (avroState.enabled) {
                            "Type Banglish like \"ami valo achi\" and hit Space for বাংলা — or type English to translate..."
                        } else {
                            "Type Banglish, বাংলা, or English here (Ctrl+M for live Avro)..."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
                BasicTextField(
                    value = inputField,
                    onValueChange = onInputChanged,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 98.dp)
                        .focusRequester(inputFocusRequester)
                )
            }

            // Live Avro candidate bar
            AnimatedVisibility(
                visible = avroState.enabled && avroState.suggestions.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant.copy(alpha = 0.85f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${avroState.activeWord} →",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    avroState.suggestions.forEachIndexed { idx, candidate ->
                        val isPrimary = idx == avroState.selectedIndex
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPrimary) colors.primaryContainer else colors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isPrimary) colors.primary.copy(alpha = 0.6f) else colors.outline
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onCommitCandidate(idx) }
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPrimary) colors.primary else colors.onSurfaceVariant
                                )
                                Text(
                                    text = candidate,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (isPrimary) colors.onPrimaryContainer else colors.onSurface
                                )
                            }
                        }
                    }
                    Text(
                        text = "Space = commit",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactActionChip(
                        icon = Icons.Rounded.ContentPaste,
                        label = "Paste",
                        onClick = onPaste
                    )
                    CompactActionChip(
                        icon = Icons.Rounded.Mood,
                        label = "Emoji",
                        onClick = onOpenEmoji
                    )
                    if (inputField.text.isNotEmpty()) {
                        CompactActionChip(
                            icon = Icons.Rounded.Clear,
                            label = "Clear",
                            onClick = onClear
                        )
                    }
                }

                Button(
                    onClick = onTranslate,
                    enabled = transformState !is TransformUiState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    if (transformState is TransformUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Translating...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Translate (${selectedStyle.label})  Ctrl+↵")
                    }
                }
            }
        }

        // OUTPUT · Clay Surface
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .claySurface(cornerRadius = 20.dp, elevation = 10.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "OUTPUT",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    if (transformState is TransformUiState.Success) {
                        Surface(
                            shape = CircleShape,
                            color = colors.primaryContainer,
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = transformState.result.mode.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (transformState is TransformUiState.Success) {
                    val latency = if (transformState.result.latencyMs == 0L) "cached"
                    else "${transformState.result.latencyMs}ms"
                    Text(
                        text = latency,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            when (transformState) {
                TransformUiState.Idle -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Your ready-to-send translation will appear here. Press Ctrl+Enter to translate or pick a starter phrase below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                TransformUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.Start
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape),
                            color = colors.primary,
                            trackColor = colors.surfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Crafting natural ${selectedStyle.label} output...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                is TransformUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.errorContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = transformState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (transformState.missingApiKey) {
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Settings")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onTranslate,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                is TransformUiState.Success -> {
                    Text(
                        text = transformState.result.output,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 18.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCopyOutput,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy  Ctrl+Shift+C")
                        }
                        CompactActionChip(
                            icon = Icons.Rounded.SwapVert,
                            label = "Flip",
                            onClick = onFlipOutput
                        )
                        CompactActionChip(
                            icon = Icons.Rounded.Code,
                            label = if (showJsonPreview) "Hide JSON" else "JSON",
                            onClick = onToggleJson
                        )
                    }

                    AnimatedVisibility(visible = showJsonPreview) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.background.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = transformState.result.rawJson,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                ),
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Starter Phrases
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK STARTERS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DESKTOP_STARTER_PHRASES.forEach { starter ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .width(230.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onStarterClick(starter.text) }
                            .pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = starter.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary
                            )
                            Text(
                                text = starter.text,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompactActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface
            )
        }
    }
}
