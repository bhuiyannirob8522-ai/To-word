package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TransformHistoryEntity
import com.example.data.TransformMode
import com.example.data.TranslateStyle
import com.example.ui.HistoryFilter
import com.example.ui.components.ModePillBadge
import com.example.ui.components.claySurface
import com.example.ui.components.containsBengaliScript
import com.example.ui.components.glassPanel
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun HistoryScreen(
    items: List<TransformHistoryEntity>,
    totalCount: Int,
    searchQuery: String,
    activeFilter: HistoryFilter,
    onSearchChanged: (String) -> Unit,
    onFilterChanged: (HistoryFilter) -> Unit,
    onLoadItem: (TransformHistoryEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onBackToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToStudio)

    val context = LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    var showClearDialog by remember { mutableStateOf(false) }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.history_clear_dialog_title)) },
            text = { Text(stringResource(R.string.history_clear_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(
                        text = stringResource(R.string.confirm_clear),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.history_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (totalCount > 0) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .glassPanel(
                                shape = CircleShape,
                                accentGlow = tertiaryGlow,
                                secondaryGlow = secondaryGlow,
                                alpha = 0.6f,
                                elevation = 6.dp
                            )
                            .clickable { showClearDialog = true }
                            .testTag("clear_all_history_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ui_delete_sweep),
                            contentDescription = stringResource(R.string.history_clear_all),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Frosted Glass Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .glassPanel(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = secondaryGlow,
                        secondaryGlow = primaryGlow,
                        alpha = 0.66f,
                        elevation = 8.dp
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.history_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChanged,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                            .testTag("history_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChanged("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_input),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Clay + Glass Filter Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    ClayGlassFilterPill(
                        label = stringResource(R.string.history_filter_all),
                        selected = activeFilter == HistoryFilter.ALL,
                        activeColor = MaterialTheme.colorScheme.primary,
                        activeTextColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onFilterChanged(HistoryFilter.ALL) },
                        testTag = "filter_all"
                    )
                }
                item {
                    ClayGlassFilterPill(
                        label = stringResource(R.string.mode_bn_to_en),
                        selected = activeFilter == HistoryFilter.BN_TO_GENZ_EN,
                        activeColor = MaterialTheme.colorScheme.primary,
                        activeTextColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onFilterChanged(HistoryFilter.BN_TO_GENZ_EN) },
                        testTag = "filter_bn_to_en"
                    )
                }
                item {
                    ClayGlassFilterPill(
                        label = stringResource(R.string.mode_bn_to_normal_en),
                        selected = activeFilter == HistoryFilter.BN_TO_NORMAL_EN,
                        activeColor = MaterialTheme.colorScheme.primary,
                        activeTextColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onFilterChanged(HistoryFilter.BN_TO_NORMAL_EN) },
                        testTag = "filter_bn_to_normal_en"
                    )
                }
                item {
                    ClayGlassFilterPill(
                        label = stringResource(R.string.mode_en_to_bn),
                        selected = activeFilter == HistoryFilter.EN_TO_BN,
                        activeColor = MaterialTheme.colorScheme.primary,
                        activeTextColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { onFilterChanged(HistoryFilter.EN_TO_BN) },
                        testTag = "filter_en_to_bn"
                    )
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassPanel(
                                shape = RoundedCornerShape(30.dp),
                                accentGlow = primaryGlow,
                                secondaryGlow = secondaryGlow,
                                alpha = 0.56f,
                                elevation = 12.dp
                            )
                            .padding(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .claySurface(
                                    baseColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    cornerRadius = 22.dp,
                                    elevation = 10.dp,
                                    highlightAlpha = 0.30f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_kb_clock),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = if (totalCount == 0) {
                                stringResource(R.string.history_empty_title)
                            } else {
                                stringResource(R.string.history_no_results)
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (totalCount == 0) {
                            Text(
                                text = stringResource(R.string.history_empty_tip),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        HistoryItemCard(
                            item = item,
                            onLoad = { onLoadItem(item) },
                            onCopy = {
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("VibeKey Output", item.outputText)
                                )
                            },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClayGlassFilterPill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val pillModifier = if (selected) {
        Modifier.claySurface(
            baseColor = activeColor,
            cornerRadius = 999.dp,
            elevation = 8.dp,
            highlightAlpha = 0.42f
        )
    } else {
        Modifier.glassPanel(
            shape = RoundedCornerShape(999.dp),
            accentGlow = activeColor,
            secondaryGlow = MaterialTheme.colorScheme.secondary,
            alpha = 0.54f,
            elevation = 4.dp
        )
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 40.dp)
            .then(pillModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun HistoryItemCard(
    item: TransformHistoryEntity,
    onLoad: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val mode = TransformMode.fromWire(item.modeWire)
    val style = TranslateStyle.fromWire(item.intensityWire)
    val inputIsBangla = containsBengaliScript(item.inputText)
    val outputIsBangla = mode == TransformMode.EN_TO_BN || containsBengaliScript(item.outputText)
    val relativeTime = remember(item.createdAt) {
        DateUtils.getRelativeTimeSpanString(
            item.createdAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }
    val accent = when (style) {
        TranslateStyle.GEN_Z -> MaterialTheme.colorScheme.primary
        TranslateStyle.NORMAL -> MaterialTheme.colorScheme.secondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(26.dp),
                accentGlow = accent,
                secondaryGlow = MaterialTheme.colorScheme.tertiary,
                alpha = 0.62f,
                elevation = 10.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                ModePillBadge(mode = mode)
                Text(
                    text = style.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
            Text(
                text = relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = item.inputText,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (inputIsBangla) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = item.outputText,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = if (outputIsBangla) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                lineHeight = if (outputIsBangla) 26.sp else 22.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 38.dp)
                    .claySurface(
                        baseColor = accent.copy(alpha = 0.18f),
                        cornerRadius = 999.dp,
                        elevation = 4.dp,
                        highlightAlpha = 0.25f
                    )
                    .clickable(onClick = onLoad)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("history_load_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ui_north_west),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.history_load_in_studio),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .glassPanel(
                            shape = CircleShape,
                            accentGlow = accent,
                            alpha = 0.45f,
                            elevation = 3.dp
                        )
                        .clickable(onClick = onCopy)
                        .testTag("history_copy_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_kb_copy),
                        contentDescription = stringResource(R.string.cd_history_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .glassPanel(
                            shape = CircleShape,
                            accentGlow = MaterialTheme.colorScheme.error,
                            alpha = 0.45f,
                            elevation = 3.dp
                        )
                        .clickable(onClick = onDelete)
                        .testTag("history_delete_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_ui_delete),
                        contentDescription = stringResource(R.string.history_delete_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
