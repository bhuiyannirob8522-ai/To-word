package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.VibeKeyViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.KeyboardSetupScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.VibeKeyTheme

enum class VibeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STUDIO(
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_studio"
    ),
    HISTORY(
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    KEYBOARD(
        labelRes = R.string.nav_keyboard,
        selectedIcon = Icons.Rounded.Keyboard,
        unselectedIcon = Icons.Outlined.Keyboard,
        testTag = "nav_keyboard"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: VibeKeyViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            VibeKeyTheme(themePreference = settings.themePreference) {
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

    var currentTab by rememberSaveable { mutableStateOf(VibeTab.STUDIO) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp
                        ) {
                            VibeTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val label = stringResource(tab.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        VibeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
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
                                onDismissError = viewModel::dismissError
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
                                onBackToStudio = { currentTab = VibeTab.STUDIO }
                            )
                        }
                    }
                }
            }
        }
    }
}
