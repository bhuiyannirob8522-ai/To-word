package com.vibekey.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.vibekey.desktop.model.DesktopTab
import com.vibekey.desktop.model.ThemeMode
import com.vibekey.desktop.model.TranslateStyle
import com.vibekey.desktop.state.DesktopViewModel
import com.vibekey.desktop.ui.EmojiPickerContent
import com.vibekey.desktop.ui.HistoryFullView
import com.vibekey.desktop.ui.LocalVibeTokens
import com.vibekey.desktop.ui.RightDockPanel
import com.vibekey.desktop.ui.SettingsFullView
import com.vibekey.desktop.ui.ShortcutsDialog
import com.vibekey.desktop.ui.StudioView
import com.vibekey.desktop.ui.VibeKeyDesktopTheme
import com.vibekey.desktop.ui.glassPanel
import org.jetbrains.skia.Image as SkiaImage

private fun loadLogoPainter(): androidx.compose.ui.graphics.painter.BitmapPainter? {
    return runCatching {
        val stream = object {}.javaClass.getResourceAsStream("/vibekey_logo.png") ?: return null
        val bytes = stream.use { it.readBytes() }
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap().let {
            androidx.compose.ui.graphics.painter.BitmapPainter(it)
        }
    }.getOrNull()
}

private fun loadWindowIcon() = runCatching {
    val stream = object {}.javaClass.getResourceAsStream("/vibekey_logo.png") ?: return@runCatching null
    val bytes = stream.use { it.readBytes() }
    val awtImage = javax.imageio.ImageIO.read(bytes.inputStream()) ?: return@runCatching null
    awtImage.toPainter()
}.getOrNull()

fun main() = application {
    val windowState = rememberWindowState(
        size = DpSize(1080.dp, 720.dp),
        position = WindowPosition.Aligned(Alignment.Center)
    )
    val iconPainter = remember { loadWindowIcon() }

    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "VibeKey — PC Studio",
        icon = iconPainter
    ) {
        val scope = rememberCoroutineScope()
        val viewModel = remember { DesktopViewModel(scope) }
        val settings by viewModel.settings.collectAsState()

        VibeKeyDesktopTheme(themeMode = settings.themeMode) {
            VibeKeyDesktopShell(viewModel = viewModel)
        }
    }
}

@Composable
private fun VibeKeyDesktopShell(viewModel: DesktopViewModel) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalVibeTokens.current

    val settings by viewModel.settings.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val showRightPanel by viewModel.showRightPanel.collectAsState()
    val rightPanelEmojiMode by viewModel.rightPanelEmojiMode.collectAsState()
    val showShortcutsDialog by viewModel.showShortcutsDialog.collectAsState()
    val selectedStyle by viewModel.selectedStyle.collectAsState()
    val inputField by viewModel.inputField.collectAsState()
    val avroState by viewModel.avroState.collectAsState()
    val transformState by viewModel.transformState.collectAsState()
    val filteredHistory by viewModel.filteredHistory.collectAsState()
    val allHistory by viewModel.history.collectAsState()
    val historyQuery by viewModel.historyQuery.collectAsState()
    val historyFilter by viewModel.historyFilter.collectAsState()
    val recentEmojis by viewModel.recentEmojis.collectAsState()
    val selectedEmojiCategory by viewModel.selectedEmojiCategory.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val testingApiKey by viewModel.testingApiKey.collectAsState()
    val apiKeyTestState by viewModel.apiKeyTestState.collectAsState()

    val logoPainter = remember { loadLogoPainter() }
    val inputFocusRequester = remember { FocusRequester() }

    fun handleShortcut(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false

        // Ctrl shortcuts
        if (event.isCtrlPressed) {
            when (event.key) {
                Key.M -> {
                    viewModel.toggleAvroMode()
                    return true
                }
                Key.Enter, Key.NumPadEnter -> {
                    viewModel.translateNow()
                    return true
                }
                Key.L -> {
                    viewModel.toggleStyle()
                    return true
                }
                Key.E -> {
                    if (activeTab == DesktopTab.STUDIO) {
                        viewModel.toggleRightPanel(forceEmojiMode = true)
                    } else {
                        viewModel.selectTab(DesktopTab.EMOJI)
                    }
                    return true
                }
                Key.Slash -> {
                    viewModel.setShortcutsDialogVisible(!showShortcutsDialog)
                    return true
                }
                Key.C -> if (event.isShiftPressed) {
                    viewModel.copyOutputToClipboard()
                    return true
                }
                Key.V -> if (event.isShiftPressed) {
                    viewModel.pasteIntoInput()
                    return true
                }
                else -> {}
            }
        }

        // Active Avro candidate selection keys (Enter commits top word; 1/2/3 select candidate while active)
        if (activeTab == DesktopTab.STUDIO && avroState.enabled && avroState.suggestions.isNotEmpty() && !event.isCtrlPressed) {
            when (event.key) {
                Key.One -> if (viewModel.commitAvroCandidate(0, appendSpace = true)) return true
                Key.Two -> if (viewModel.commitAvroCandidate(1, appendSpace = true)) return true
                Key.Three -> if (viewModel.commitAvroCandidate(2, appendSpace = true)) return true
                else -> {}
            }
        }

        return false
    }

    if (showShortcutsDialog) {
        ShortcutsDialog(onDismiss = { viewModel.setShortcutsDialogVisible(false) })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(tokens.ambientGlow, Color.Transparent),
                    radius = 900f
                )
            )
            .onPreviewKeyEvent(::handleShortcut)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (logoPainter != null) {
                        Image(
                            painter = logoPainter,
                            contentDescription = "VibeKey logo",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("V", color = colors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "VibeKey",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground
                    )
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Text(
                            text = "PC Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // EN / অভ্র Segmented toggle
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            TopPillSegment(
                                label = "EN",
                                selected = !avroState.enabled,
                                onClick = { if (avroState.enabled) viewModel.toggleAvroMode() }
                            )
                            TopPillSegment(
                                label = "অভ্র",
                                selected = avroState.enabled,
                                onClick = { if (!avroState.enabled) viewModel.toggleAvroMode() }
                            )
                        }
                    }

                    // Gen-Z / Normal Segmented toggle
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            TranslateStyle.entries.forEach { style ->
                                TopPillSegment(
                                    label = style.label,
                                    selected = selectedStyle == style,
                                    onClick = { viewModel.setStyle(style) }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { viewModel.setShortcutsDialogVisible(true) },
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "Keyboard shortcuts",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = viewModel::toggleTheme,
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(
                            imageVector = if (settings.themeMode == ThemeMode.DARK) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Main content body with slim left Navigation Rail + optional split Right Pane
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            ) {
                val wideEnoughForDock = maxWidth >= 900.dp

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Slim Left Navigation Rail
                    Column(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .glassPanel(20.dp)
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RailButton(
                                icon = Icons.Rounded.AutoAwesome,
                                label = "Studio",
                                selected = activeTab == DesktopTab.STUDIO,
                                onClick = { viewModel.selectTab(DesktopTab.STUDIO) }
                            )
                            RailButton(
                                icon = Icons.Rounded.History,
                                label = "History",
                                selected = activeTab == DesktopTab.HISTORY,
                                onClick = { viewModel.selectTab(DesktopTab.HISTORY) }
                            )
                            RailButton(
                                icon = Icons.Rounded.Mood,
                                label = "Emoji",
                                selected = activeTab == DesktopTab.EMOJI,
                                onClick = { viewModel.selectTab(DesktopTab.EMOJI) }
                            )
                        }

                        RailButton(
                            icon = Icons.Rounded.Settings,
                            label = "Settings",
                            selected = activeTab == DesktopTab.SETTINGS,
                            onClick = { viewModel.selectTab(DesktopTab.SETTINGS) }
                        )
                    }

                    // Active Center Screen
                    when (activeTab) {
                        DesktopTab.STUDIO -> {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StudioView(
                                    inputField = inputField,
                                    avroState = avroState,
                                    selectedStyle = selectedStyle,
                                    transformState = transformState,
                                    showJsonPreview = settings.showJsonPreview,
                                    hasApiKey = viewModel.hasEffectiveApiKey,
                                    inputFocusRequester = inputFocusRequester,
                                    onInputChanged = viewModel::onInputChanged,
                                    onCommitCandidate = { idx ->
                                        viewModel.commitAvroCandidate(idx, appendSpace = true)
                                        runCatching { inputFocusRequester.requestFocus() }
                                    },
                                    onToggleAvro = viewModel::toggleAvroMode,
                                    onPaste = viewModel::pasteIntoInput,
                                    onClear = viewModel::clearInput,
                                    onTranslate = viewModel::translateNow,
                                    onCopyOutput = viewModel::copyOutputToClipboard,
                                    onFlipOutput = viewModel::flipOutputToInput,
                                    onToggleJson = viewModel::toggleJsonPreview,
                                    onStarterClick = viewModel::applyStarterPhrase,
                                    onOpenEmoji = {
                                        if (wideEnoughForDock) {
                                            viewModel.setRightPanelEmojiMode(true)
                                        } else {
                                            viewModel.selectTab(DesktopTab.EMOJI)
                                        }
                                    },
                                    onOpenSettings = { viewModel.selectTab(DesktopTab.SETTINGS) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .glassPanel(20.dp)
                                )

                                if (wideEnoughForDock && showRightPanel) {
                                    RightDockPanel(
                                        emojiMode = rightPanelEmojiMode,
                                        selectedCategory = selectedEmojiCategory,
                                        recentEmojis = recentEmojis,
                                        history = allHistory,
                                        onSwitchMode = viewModel::setRightPanelEmojiMode,
                                        onSelectCategory = viewModel::selectEmojiCategory,
                                        onEmojiClick = { emoji ->
                                            viewModel.insertEmoji(emoji)
                                            runCatching { inputFocusRequester.requestFocus() }
                                        },
                                        onLoadHistory = viewModel::loadHistoryEntryIntoStudio,
                                        onCopyText = { viewModel.copyText(it, "Copied from history") },
                                        onClose = { viewModel.toggleRightPanel() },
                                        modifier = Modifier.width(308.dp)
                                    )
                                }
                            }
                        }

                        DesktopTab.HISTORY -> {
                            HistoryFullView(
                                entries = filteredHistory,
                                query = historyQuery,
                                activeFilter = historyFilter,
                                onQueryChange = viewModel::updateHistoryQuery,
                                onFilterChange = viewModel::updateHistoryFilter,
                                onLoadEntry = viewModel::loadHistoryEntryIntoStudio,
                                onCopyOutput = { viewModel.copyText(it, "Copied translation") },
                                onDeleteEntry = viewModel::deleteHistoryEntry,
                                onClearAll = viewModel::clearAllHistory,
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPanel(20.dp)
                            )
                        }

                        DesktopTab.EMOJI -> {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .glassPanel(20.dp)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Emoji Picker",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.onBackground
                                )
                                Text(
                                    text = "Click any emoji to insert directly into your Studio input and copy to clipboard.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                EmojiPickerContent(
                                    selectedCategory = selectedEmojiCategory,
                                    recentEmojis = recentEmojis,
                                    onSelectCategory = viewModel::selectEmojiCategory,
                                    onEmojiClick = { emoji ->
                                        viewModel.insertEmoji(emoji)
                                        viewModel.copyText(emoji, "Inserted & copied $emoji")
                                    },
                                    columns = if (wideEnoughForDock) 12 else 8
                                )
                            }
                        }

                        DesktopTab.SETTINGS -> {
                            SettingsFullView(
                                settings = settings,
                                storagePath = viewModel.storagePath,
                                testingApiKey = testingApiKey,
                                apiKeyTestState = apiKeyTestState,
                                onToggleTheme = viewModel::toggleTheme,
                                onSelectDefaultStyle = viewModel::setDefaultStyle,
                                onToggleAvroDefault = viewModel::setAvroEnabledByDefault,
                                onToggleJsonPreview = viewModel::setShowJsonPreview,
                                onSaveApiKey = viewModel::saveApiKey,
                                onTestApiKey = viewModel::testApiKey,
                                modifier = Modifier
                                    .weight(1f)
                                    .glassPanel(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Subtle floating toast pill
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHighest,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 6.dp
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun TopPillSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primaryContainer else Color.Transparent,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun RailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(vertical = 9.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
        )
    }
}
