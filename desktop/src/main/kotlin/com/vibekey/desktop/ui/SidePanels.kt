package com.vibekey.desktop.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibekey.desktop.BuildConfig
import com.vibekey.desktop.engine.EmojiCatalog
import com.vibekey.desktop.model.DesktopSettings
import com.vibekey.desktop.model.HistoryEntry
import com.vibekey.desktop.model.HistoryFilter
import com.vibekey.desktop.model.ThemeMode
import com.vibekey.desktop.model.TranslateStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmojiPickerContent(
    selectedCategory: EmojiCatalog.Category,
    recentEmojis: List<String>,
    onSelectCategory: (EmojiCatalog.Category) -> Unit,
    onEmojiClick: (String) -> Unit,
    columns: Int = 6,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val emojis = if (selectedCategory == EmojiCatalog.Category.RECENT) {
        recentEmojis
    } else {
        EmojiCatalog.byCategory[selectedCategory].orEmpty()
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EmojiCatalog.Category.entries.forEach { cat ->
                val selected = cat == selectedCategory
                Surface(
                    shape = CircleShape,
                    color = if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) colors.primary.copy(alpha = 0.5f) else colors.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelectCategory(cat) }
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = cat.label,
                            tint = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(emojis) { emoji ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEmojiClick(emoji) }
                        .pointerHoverIcon(PointerIcon.Hand),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 23.sp
                    )
                }
            }
        }
    }
}

@Composable
fun RightDockPanel(
    emojiMode: Boolean,
    selectedCategory: EmojiCatalog.Category,
    recentEmojis: List<String>,
    history: List<HistoryEntry>,
    onSwitchMode: (Boolean) -> Unit,
    onSelectCategory: (EmojiCatalog.Category) -> Unit,
    onEmojiClick: (String) -> Unit,
    onLoadHistory: (HistoryEntry) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxHeight()
            .glassPanel(20.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeChip(
                    selected = emojiMode,
                    icon = Icons.Rounded.Mood,
                    label = "Emoji",
                    onClick = { onSwitchMode(true) }
                )
                ModeChip(
                    selected = !emojiMode,
                    icon = Icons.Rounded.History,
                    label = "Recent",
                    onClick = { onSwitchMode(false) }
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hide panel",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (emojiMode) {
            EmojiPickerContent(
                selectedCategory = selectedCategory,
                recentEmojis = recentEmojis,
                onSelectCategory = onSelectCategory,
                onEmojiClick = onEmojiClick,
                columns = 6
            )
        } else {
            if (history.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No translations saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(history.take(20), key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onLoadHistory(entry) }
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = entry.input,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.output,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onCopyText(entry.output) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy",
                                            tint = colors.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (selected) colors.primary.copy(alpha = 0.5f) else colors.outlineVariant
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HistoryFullView(
    entries: List<HistoryEntry>,
    query: String,
    activeFilter: HistoryFilter,
    onQueryChange: (String) -> Unit,
    onFilterChange: (HistoryFilter) -> Unit,
    onLoadEntry: (HistoryEntry) -> Unit,
    onCopyOutput: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var confirmClear by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.ENGLISH) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("This removes all saved translations from your PC.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    }
                ) {
                    Text("Clear All", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("History", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                Text(
                    "${entries.size} saved translations stored locally",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
            }
            if (entries.isNotEmpty()) {
                OutlinedButton(
                    onClick = { confirmClear = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear All")
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Search Banglish, বাংলা, or English...") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                Surface(
                    shape = CircleShape,
                    color = if (selected) colors.primary else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onFilterChange(filter) }
                        .pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassPanel(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isBlank()) "Your translations will show up here automatically."
                    else "No matches for \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassPanel(16.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                Surface(
                                    shape = CircleShape,
                                    color = colors.primaryContainer
                                ) {
                                    Text(
                                        text = entry.mode.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = dateFmt.format(Date(entry.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = { onLoadEntry(entry) }) {
                                    Icon(Icons.Rounded.NorthWest, contentDescription = "Load into Studio", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onCopyOutput(entry.output) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output", tint = colors.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Text(
                            text = entry.input,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        Text(
                            text = entry.output,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsFullView(
    settings: DesktopSettings,
    storagePath: String,
    testingApiKey: Boolean,
    apiKeyTestState: String?,
    onToggleTheme: () -> Unit,
    onSelectDefaultStyle: (TranslateStyle) -> Unit,
    onToggleAvroDefault: (Boolean) -> Unit,
    onToggleJsonPreview: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onTestApiKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)

        // Gemini API Key card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .claySurface(20.dp, elevation = 8.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.primary)
                Text("Gemini API Key (AI Translation)", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            }
            Text(
                text = "Stored strictly on this PC under $storagePath. Avro Bangla typing, Emoji picker, and History always work offline without a key.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = { apiKeyDraft = it },
                singleLine = true,
                placeholder = { Text("Paste Gemini API key (optional env GEMINI_API_KEY also supported)") },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle key visibility"
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSaveApiKey(apiKeyDraft) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Save Key")
                }
                OutlinedButton(
                    onClick = { onTestApiKey(apiKeyDraft) },
                    enabled = !testingApiKey,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (testingApiKey) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Test Connection")
                }
                if (settings.geminiApiKey.isNotEmpty()) {
                    TextButton(onClick = {
                        apiKeyDraft = ""
                        onSaveApiKey("")
                    }) {
                        Text("Clear", color = colors.error)
                    }
                }
            }
            if (apiKeyTestState != null) {
                val isErr = apiKeyTestState.startsWith("Error:")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isErr) colors.errorContainer else colors.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = apiKeyTestState,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isErr) colors.onErrorContainer else colors.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // Preferences card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(20.dp)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Preferences", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)

            PreferenceRow(
                title = "Appearance",
                subtitle = if (settings.themeMode == ThemeMode.DARK) "Dark calm charcoal" else "Crisp paper white"
            ) {
                OutlinedButton(onClick = onToggleTheme, shape = RoundedCornerShape(12.dp)) {
                    Icon(
                        imageVector = if (settings.themeMode == ThemeMode.DARK) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (settings.themeMode == ThemeMode.DARK) "Light" else "Dark")
                }
            }

            HorizontalDivider(color = colors.outlineVariant)

            PreferenceRow(
                title = "Default Translation Style",
                subtitle = "Used when opening VibeKey Desktop"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TranslateStyle.entries.forEach { style ->
                        val selected = style == settings.defaultStyle
                        Surface(
                            shape = CircleShape,
                            color = if (selected) colors.primary else colors.surfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectDefaultStyle(style) }
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant)

            PreferenceRow(
                title = "Enable অভ্র Avro Bangla on launch",
                subtitle = "Type Banglish phonetically right away with Space/1-3 commits"
            ) {
                Switch(checked = settings.avroEnabledByDefault, onCheckedChange = onToggleAvroDefault)
            }

            HorizontalDivider(color = colors.outlineVariant)

            PreferenceRow(
                title = "Show JSON output preview",
                subtitle = "Display structured {mode, output} payload under translations"
            ) {
                Switch(checked = settings.showJsonPreview, onCheckedChange = onToggleJsonPreview)
            }
        }

        // About card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("VibeKey for Windows PC", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                    Text(
                        "Version ${BuildConfig.APP_VERSION} · Calm Clay & Glass Edition",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Text(
                    text = "Local Data: JSON",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PreferenceRow(
    title: String,
    subtitle: String,
    control: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        control()
    }
}

@Composable
fun ShortcutsDialog(onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shortcuts = listOf(
        "Ctrl + M" to "Toggle EN / অভ্র Avro Bangla typing",
        "Space / Enter" to "Commit top Bengali suggestion in Avro mode",
        "1 / 2 / 3" to "Pick alternate Avro suggestion (when typing)",
        "Ctrl + Enter" to "Translate input text",
        "Ctrl + L" to "Switch Gen-Z ↔ Normal style",
        "Ctrl + Shift + C" to "Copy translated output",
        "Ctrl + Shift + V" to "Paste clipboard into input",
        "Ctrl + E" to "Toggle Emoji drawer",
        "Ctrl + /" to "Show this shortcuts guide"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keyboard Shortcuts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.forEach { (keys, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceVariant,
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.width(120.dp)
                        ) {
                            Text(
                                text = keys,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
