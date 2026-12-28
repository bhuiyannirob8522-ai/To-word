package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ime.EXTRA_REQUEST_MIC
import com.example.ui.VibeKeyViewModel
import com.example.ui.components.claySurface
import com.example.ui.components.glassPanel
import com.example.ui.components.tactileClickable
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.KeyboardSetupScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.HapticStrength
import com.example.ui.theme.VibeKeyTheme

enum class VibeTab(
    val labelRes: Int,
    val iconRes: Int,
    val testTag: String
) {
    STUDIO(
        labelRes = R.string.nav_studio,
        iconRes = R.drawable.ic_ui_sparkles,
        testTag = "nav_studio"
    ),
    HISTORY(
        labelRes = R.string.nav_history,
        iconRes = R.drawable.ic_kb_clock,
        testTag = "nav_history"
    ),
    KEYBOARD(
        labelRes = R.string.nav_keyboard,
        iconRes = R.drawable.ic_ui_keyboard,
        testTag = "nav_keyboard"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val requestMicOnLaunch = intent?.getBooleanExtra(EXTRA_REQUEST_MIC, false) == true

        setContent {
            val viewModel: VibeKeyViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val micPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* Result handled automatically by Android permission state */ }

            LaunchedEffect(requestMicOnLaunch) {
                if (requestMicOnLaunch) {
                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            VibeKeyTheme(
                themePreference = settings.themePreference,
                themePresetId = settings.themePresetId,
                accentId = settings.accentId,
                buttonHapticsEnabled = settings.hapticStrength != HapticStrength.OFF
            ) {
                VibeKeyApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VibeKeyApp(viewModel: VibeKeyViewModel) {
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historySearch by viewModel.historySearch.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val keyboardStatus by viewModel.keyboardStatus.collectAsStateWithLifecycle()
    val lensPreviewState by viewModel.lensPreviewState.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val connectionTestState by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val keySaveStatus by viewModel.keySaveStatus.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(VibeTab.STUDIO) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    FloatingClayGlassDock(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (useRail) {
                    Row(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            VibeTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val label = stringResource(tab.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            painter = painterResource(tab.iconRes),
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(
                        targetState = currentTab,
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            VibeTab.STUDIO -> StudioScreen(
                                studioState = studioState,
                                settings = settings,
                                onInputChanged = viewModel::onInputChanged,
                                onStyleSelected = viewModel::onStyleSelected,
                                onTransformClicked = viewModel::onTransformClicked,
                                onClearInput = viewModel::onClearInput,
                                onSwapOutputToInput = viewModel::onSwapOutputToInput,
                                onStarterSelected = viewModel::onStarterSelected,
                                onToggleAutoTransform = viewModel::setAutoTransform,
                                onToggleJsonPreview = viewModel::toggleJsonPreview,
                                onDismissError = viewModel::dismissError,
                                onOpenEngineSettings = { currentTab = VibeTab.KEYBOARD }
                            )

                            VibeTab.HISTORY -> HistoryScreen(
                                items = filteredHistory,
                                totalCount = allHistory.size,
                                searchQuery = historySearch,
                                activeFilter = historyFilter,
                                onSearchChanged = viewModel::onHistorySearchChanged,
                                onFilterChanged = viewModel::onHistoryFilterChanged,
                                onLoadItem = { item ->
                                    viewModel.loadFromHistory(item)
                                    currentTab = VibeTab.STUDIO
                                },
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory,
                                onBackToStudio = { currentTab = VibeTab.STUDIO }
                            )

                            VibeTab.KEYBOARD -> KeyboardSetupScreen(
                                keyboardStatus = keyboardStatus,
                                settings = settings,
                                lensPreviewState = lensPreviewState,
                                onExplainPreviewMessage = viewModel::explainPreviewMessage,
                                onRefreshStatus = viewModel::refreshKeyboardStatus,
                                onSetDefaultStyle = viewModel::setDefaultStyle,
                                onSetAutoTransform = viewModel::setAutoTransform,
                                onSetShowJsonPreview = viewModel::setShowJsonPreview,
                                onSetDebounceMs = viewModel::setDebounceMs,
                                onSetThemePreference = viewModel::setThemePreference,
                                onSetThemePreset = viewModel::setThemePreset,
                                onSetAccentId = viewModel::setAccentId,
                                onSetHapticStrength = viewModel::setHapticStrength,
                                onSetKeySoundEnabled = viewModel::setKeySoundEnabled,
                                onSetKeyPopupEnabled = viewModel::setKeyPopupEnabled,
                                onSetDefaultBanglaMode = viewModel::setDefaultBanglaMode,
                                diagnostics = diagnostics,
                                connectionTestState = connectionTestState,
                                keySaveStatus = keySaveStatus,
                                onSaveApiKey = viewModel::savePersonalApiKey,
                                onClearApiKey = viewModel::clearPersonalApiKey,
                                onTestConnection = viewModel::testAiConnection,
                                onBackToStudio = { currentTab = VibeTab.STUDIO }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingClayGlassDock(
    currentTab: VibeTab,
    onSelectTab: (VibeTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            VibeTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val label = stringResource(tab.labelRes)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = label,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }
    }
}
