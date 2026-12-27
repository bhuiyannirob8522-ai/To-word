package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AiDiagnosticsSnapshot
import com.example.data.AppSettings
import com.example.data.ConnectionTestState
import com.example.data.ExplainUiState
import com.example.data.TranslateStyle
import com.example.ime.VibeKeyLensAccessibilityService
import com.example.ui.KeyboardStatus
import com.example.ui.components.AiEngineDiagnosticsCard
import com.example.ui.components.StyleSegmentedBar
import com.example.ui.components.TranslationShimmer
import com.example.ui.components.claySurface
import com.example.ui.components.glassPanel
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.ThemePreference
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val SAMPLE_DM_MESSAGES = listOf(
    "Ngl you lowkey cooked with that fit fr 🔥",
    "Wyd tonight? Let's pull up to Dhanmondi around 8."
)

@Composable
fun KeyboardSetupScreen(
    keyboardStatus: KeyboardStatus,
    settings: AppSettings,
    lensPreviewState: ExplainUiState,
    onExplainPreviewMessage: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onSetDefaultStyle: (TranslateStyle) -> Unit,
    onSetAutoTransform: (Boolean) -> Unit,
    onSetShowJsonPreview: (Boolean) -> Unit,
    onSetDebounceMs: (Long) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
    diagnostics: AiDiagnosticsSnapshot,
    connectionTestState: ConnectionTestState,
    keySaveStatus: String?,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: (String?) -> Unit,
    onBackToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToStudio)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOverlayShowing by VibeKeyLensAccessibilityService.isOverlayVisible.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_keyboard_hero_pro_1798288483634)
    } else {
        null
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.setup_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.setup_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .glassPanel(
                                shape = CircleShape,
                                accentGlow = secondaryGlow,
                                secondaryGlow = primaryGlow,
                                alpha = 0.6f,
                                elevation = 6.dp
                            )
                            .clickable(onClick = onRefreshStatus)
                            .testTag("refresh_keyboard_status_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_status),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Hero Artwork inside Frosted Glass Bezel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(
                            shape = RoundedCornerShape(30.dp),
                            accentGlow = primaryGlow,
                            secondaryGlow = secondaryGlow,
                            borderWidth = 1.4.dp,
                            alpha = 0.55f,
                            elevation = 16.dp
                        )
                        .padding(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_keyboard_hero_pro_1798288483634),
                            contentDescription = stringResource(R.string.setup_hero_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xBB090A0F))
                                    )
                                )
                        )
                        // Frosted glass bottom status pill
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(12.dp)
                                .glassPanel(
                                    shape = RoundedCornerShape(18.dp),
                                    accentGlow = when {
                                        keyboardStatus.isSelected -> primaryGlow
                                        keyboardStatus.isEnabled -> secondaryGlow
                                        else -> tertiaryGlow
                                    },
                                    alpha = 0.58f,
                                    elevation = 8.dp
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .claySurface(
                                            baseColor = when {
                                                keyboardStatus.isSelected -> primaryGlow
                                                keyboardStatus.isEnabled -> secondaryGlow
                                                else -> tertiaryGlow
                                            },
                                            cornerRadius = 999.dp,
                                            elevation = 4.dp,
                                            highlightAlpha = 0.5f
                                        )
                                )
                                Text(
                                    text = when {
                                        keyboardStatus.isSelected -> stringResource(R.string.setup_status_active)
                                        keyboardStatus.isEnabled -> stringResource(R.string.setup_status_enabled)
                                        else -> stringResource(R.string.setup_status_off)
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            if (keyboardStatus.isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = primaryGlow
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ui_keyboard),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // Draggable Bangla Screen Lens Card
                ScreenLensCard(
                    isLensEnabled = keyboardStatus.isLensEnabled,
                    isOverlayShowing = isOverlayShowing,
                    previewState = lensPreviewState,
                    onEnableLens = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK
                            )
                        )
                    },
                    onToggleFloatingLens = {
                        VibeKeyLensAccessibilityService.toggleOverlayIfConnected()
                    },
                    onExplainSample = onExplainPreviewMessage
                )

                // Keyboard Activation Steps (Glass Card + Clay CTAs)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(
                            shape = RoundedCornerShape(28.dp),
                            accentGlow = primaryGlow,
                            secondaryGlow = secondaryGlow,
                            alpha = 0.62f,
                            elevation = 12.dp
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setup_step_1_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.setup_step_1_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (keyboardStatus.isEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.setup_status_enabled),
                                tint = primaryGlow,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }

                    // Puffy Clay CTA 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .claySurface(
                                baseColor = primaryGlow,
                                cornerRadius = 18.dp,
                                elevation = 12.dp,
                                highlightAlpha = 0.45f
                            )
                            .clickable {
                                context.startActivity(
                                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(
                                        Intent.FLAG_ACTIVITY_NEW_TASK
                                    )
                                )
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .testTag("open_ime_settings_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ui_open_in_new),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.setup_step_1_btn),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.setup_step_2_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.setup_step_2_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Clay/Glass Secondary CTA 2
                    val pickEnabled = keyboardStatus.isEnabled
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .then(
                                if (pickEnabled) {
                                    Modifier.claySurface(
                                        baseColor = secondaryGlow.copy(alpha = 0.28f),
                                        cornerRadius = 18.dp,
                                        elevation = 8.dp,
                                        highlightAlpha = 0.34f
                                    )
                                } else {
                                    Modifier.glassPanel(
                                        shape = RoundedCornerShape(18.dp),
                                        accentGlow = secondaryGlow,
                                        alpha = 0.35f,
                                        elevation = 2.dp
                                    )
                                }
                            )
                            .clickable(enabled = pickEnabled) {
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showInputMethodPicker()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .testTag("pick_keyboard_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_ui_keyboard),
                            contentDescription = null,
                            tint = if (pickEnabled) secondaryGlow else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.setup_step_2_btn),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (pickEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                }

                // AI Engine, Optional Gemini API Key & App Check Diagnostics Card
                AiEngineDiagnosticsCard(
                    settings = settings,
                    diagnostics = diagnostics,
                    connectionTestState = connectionTestState,
                    keySaveStatus = keySaveStatus,
                    onSaveApiKey = onSaveApiKey,
                    onClearApiKey = onClearApiKey,
                    onTestConnection = onTestConnection
                )

                // Preferences Glass Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(
                            shape = RoundedCornerShape(28.dp),
                            accentGlow = secondaryGlow,
                            secondaryGlow = tertiaryGlow,
                            alpha = 0.62f,
                            elevation = 12.dp
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .claySurface(
                                    baseColor = primaryGlow.copy(alpha = 0.22f),
                                    cornerRadius = 14.dp,
                                    elevation = 6.dp,
                                    highlightAlpha = 0.35f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ui_tune),
                                contentDescription = null,
                                tint = primaryGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.prefs_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.pref_auto_transform),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.pref_auto_transform_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoTransform,
                            onCheckedChange = onSetAutoTransform,
                            modifier = Modifier.testTag("pref_auto_transform_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.pref_json_preview),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.pref_json_preview_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.showJsonPreview,
                            onCheckedChange = onSetShowJsonPreview,
                            modifier = Modifier.testTag("pref_json_preview_switch")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.pref_default_intensity),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StyleSegmentedBar(
                            selected = settings.defaultStyle,
                            onSelect = onSetDefaultStyle,
                            compact = true
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pref_debounce_label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.pref_debounce_value, settings.debounceMs),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryGlow
                            )
                        }
                        Slider(
                            value = settings.debounceMs.toFloat(),
                            onValueChange = { onSetDebounceMs((it / 50f).roundToLong() * 50L) },
                            valueRange = 300f..1500f,
                            steps = 23,
                            modifier = Modifier.testTag("pref_debounce_slider")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.pref_theme_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemePreference.entries.forEach { pref ->
                                val selected = settings.themePreference == pref
                                val label = when (pref) {
                                    ThemePreference.SYSTEM -> stringResource(R.string.pref_theme_system)
                                    ThemePreference.DARK -> stringResource(R.string.pref_theme_dark)
                                    ThemePreference.LIGHT -> stringResource(R.string.pref_theme_light)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .defaultMinSize(minHeight = 44.dp)
                                        .then(
                                            if (selected) {
                                                Modifier.claySurface(
                                                    baseColor = primaryGlow,
                                                    cornerRadius = 999.dp,
                                                    elevation = 8.dp,
                                                    highlightAlpha = 0.42f
                                                )
                                            } else {
                                                Modifier.glassPanel(
                                                    shape = RoundedCornerShape(999.dp),
                                                    accentGlow = secondaryGlow,
                                                    alpha = 0.5f,
                                                    elevation = 3.dp
                                                )
                                            }
                                        )
                                        .clickable { onSetThemePreference(pref) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                        .testTag("theme_${pref.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ScreenLensCard(
    isLensEnabled: Boolean,
    isOverlayShowing: Boolean,
    previewState: ExplainUiState,
    onEnableLens: () -> Unit,
    onToggleFloatingLens: () -> Unit,
    onExplainSample: (String) -> Unit
) {
    val density = LocalDensity.current
    val lensSizePx = with(density) { 52.dp.toPx() }
    var arenaWidthPx by remember { mutableFloatStateOf(320f) }
    var arenaHeightPx by remember { mutableFloatStateOf(160f) }
    var lensX by remember { mutableFloatStateOf(16f) }
    var lensY by remember { mutableFloatStateOf(14f) }
    var activeMsgIndex by remember { mutableIntStateOf(-1) }
    var initializedOffset by remember { mutableStateOf(false) }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(28.dp),
                accentGlow = secondaryGlow,
                secondaryGlow = primaryGlow,
                borderWidth = 1.2.dp,
                alpha = 0.64f,
                elevation = 14.dp
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .claySurface(
                        baseColor = secondaryGlow.copy(alpha = 0.25f),
                        cornerRadius = 999.dp,
                        elevation = 8.dp,
                        highlightAlpha = 0.44f
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = secondaryGlow,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lens_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        if (isLensEnabled) R.string.lens_status_active else R.string.lens_status_off
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLensEnabled) primaryGlow else tertiaryGlow
                )
            }
        }

        Text(
            text = stringResource(R.string.lens_section_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Calm Soft Clay Primary Lens CTA
        val ctaBase = if (isLensEnabled && isOverlayShowing) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            primaryGlow
        }
        val ctaText = if (isLensEnabled && isOverlayShowing) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimary
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .claySurface(
                    baseColor = ctaBase,
                    cornerRadius = 18.dp,
                    elevation = 12.dp,
                    highlightAlpha = 0.45f
                )
                .clickable(onClick = if (isLensEnabled) onToggleFloatingLens else onEnableLens)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("lens_action_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = ctaText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    when {
                        !isLensEnabled -> R.string.lens_enable_btn
                        isOverlayShowing -> R.string.lens_hide_btn
                        else -> R.string.lens_launch_btn
                    }
                ),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ctaText
            )
        }

        // Interactive Drag-to-Translate Preview Area
        Text(
            text = stringResource(R.string.lens_preview_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 152.dp)
                .glassPanel(
                    shape = RoundedCornerShape(22.dp),
                    accentGlow = secondaryGlow,
                    secondaryGlow = tertiaryGlow,
                    alpha = 0.44f,
                    elevation = 6.dp
                )
                .onGloballyPositioned { coords ->
                    arenaWidthPx = coords.size.width.toFloat().coerceAtLeast(100f)
                    arenaHeightPx = coords.size.height.toFloat().coerceAtLeast(100f)
                    if (!initializedOffset) {
                        initializedOffset = true
                        lensX = (arenaWidthPx - lensSizePx - 20f).coerceAtLeast(0f)
                        lensY = 18f
                    }
                }
                .padding(12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                SAMPLE_DM_MESSAGES.forEachIndexed { idx, msg ->
                    val highlighted = activeMsgIndex == idx
                    Box(
                        modifier = Modifier
                            .then(
                                if (highlighted) {
                                    Modifier.claySurface(
                                        baseColor = secondaryGlow.copy(alpha = 0.30f),
                                        cornerRadius = 16.dp,
                                        elevation = 8.dp,
                                        highlightAlpha = 0.35f
                                    )
                                } else {
                                    Modifier.glassPanel(
                                        shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                        accentGlow = secondaryGlow,
                                        alpha = 0.52f,
                                        elevation = 3.dp
                                    )
                                }
                            )
                            .clickable {
                                activeMsgIndex = idx
                                onExplainSample(msg)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("sample_dm_$idx")
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Liquid-Glass + Clay Draggable Magnifying Glass Bubble
            Box(
                modifier = Modifier
                    .offset { IntOffset(lensX.roundToInt(), lensY.roundToInt()) }
                    .size(52.dp)
                    .glassPanel(
                        shape = CircleShape,
                        accentGlow = primaryGlow,
                        secondaryGlow = secondaryGlow,
                        borderWidth = 1.8.dp,
                        alpha = 0.52f,
                        elevation = 14.dp
                    )
                    .drawWithContent {
                        drawContent()
                        // Glossy crescent specular reflection on top-left of lens glass
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                                center = Offset(size.width * 0.32f, size.height * 0.28f),
                                radius = size.minDimension * 0.34f
                            ),
                            center = Offset(size.width * 0.32f, size.height * 0.28f),
                            radius = size.minDimension * 0.34f
                        )
                    }
                    .pointerInput(arenaWidthPx, arenaHeightPx) {
                        detectDragGestures(
                            onDragEnd = {
                                val centerY = lensY + lensSizePx / 2f
                                val targetIdx = if (centerY < arenaHeightPx * 0.5f) 0 else 1
                                activeMsgIndex = targetIdx
                                onExplainSample(SAMPLE_DM_MESSAGES[targetIdx])
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            lensX = (lensX + dragAmount.x).coerceIn(
                                0f,
                                (arenaWidthPx - lensSizePx - 16f).coerceAtLeast(0f)
                            )
                            lensY = (lensY + dragAmount.y).coerceIn(
                                0f,
                                (arenaHeightPx - lensSizePx - 16f).coerceAtLeast(0f)
                            )
                            val centerY = lensY + lensSizePx / 2f
                            activeMsgIndex = if (centerY < arenaHeightPx * 0.5f) 0 else 1
                        }
                    }
                    .testTag("draggable_preview_lens"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.lens_section_title),
                    tint = primaryGlow,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Live Bangla Translation + Simple Meaning output inside frosted glass card
        AnimatedVisibility(
            visible = previewState !is ExplainUiState.Idle,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(
                        shape = RoundedCornerShape(20.dp),
                        accentGlow = primaryGlow,
                        secondaryGlow = secondaryGlow,
                        alpha = 0.70f,
                        elevation = 10.dp
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (previewState) {
                    ExplainUiState.Idle -> Unit
                    ExplainUiState.Loading -> {
                        TranslationShimmer(accentColor = secondaryGlow)
                    }
                    is ExplainUiState.Error -> {
                        Text(
                            text = previewState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    is ExplainUiState.Success -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.lens_translation_label),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = NotoSansBengaliFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = primaryGlow
                            )
                            Text(
                                text = if (previewState.result.latencyMs == 0L) "instant" else "${previewState.result.latencyMs} ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = previewState.result.translationBn,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = NotoSansBengaliFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                lineHeight = 25.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (previewState.result.explanationBn.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.lens_meaning_label)}: ${previewState.result.explanationBn}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = NotoSansBengaliFontFamily,
                                    lineHeight = 19.sp
                                ),
                                color = secondaryGlow
                            )
                        }
                    }
                }
            }
        }
    }
}
