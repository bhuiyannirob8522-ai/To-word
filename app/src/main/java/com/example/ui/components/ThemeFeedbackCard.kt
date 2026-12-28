package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppSettings
import com.example.ime.PersonalDictionaryStore
import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.ThemePreference
import com.example.ui.theme.VibeThemeCatalog

/**
 * Clean pure-black Ridmik Keyboard Settings Card:
 * - Locked pure-black preview (all multi-theme, accent & brightness pickers removed)
 * - Strictly Probhat OR Jatiyo selector (yielding 3 boards: EN · অভ্র · Probhat/Jatiyo)
 * - Tap feedback (Haptics, Sound, Popup)
 * - Local Smart Prediction & Learned Words counter with one-tap Clear
 */
@Composable
fun ThemeFeedbackCard(
    settings: AppSettings,
    onSelectPreset: (String) -> Unit,
    onSelectAccent: (String) -> Unit,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onSelectBanglaMode: (DefaultBanglaMode) -> Unit,
    onSelectHapticStrength: (HapticStrength) -> Unit,
    onToggleKeySound: (Boolean) -> Unit,
    onToggleKeyPopup: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val primaryCyan = MaterialTheme.colorScheme.primary
    val preset = VibeThemeCatalog.ridmikBlack

    LaunchedEffect(Unit) {
        PersonalDictionaryStore.ensureLoaded(context)
    }
    val learnedCount by PersonalDictionaryStore.learnedWordCount.collectAsStateWithLifecycle()
    var clearedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(shape = RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .claySurface(
                        baseColor = primaryCyan.copy(alpha = 0.16f),
                        cornerRadius = 10.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ui_tune),
                    contentDescription = null,
                    tint = primaryCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.theme_studio_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.theme_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Pure-Black Ridmik Keyboard Preview
        MiniKeyboardPreview(banglaMode = settings.defaultBanglaMode)

        // Bangla Fixed Layout Selector (Probhat OR Jatiyo -> Keyboard has strictly 3 boards: EN, অভ্র, Probhat/Jatiyo)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.theme_default_bangla_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Keyboard boards: EN · অভ্র · ${settings.defaultBanglaMode.shortLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BanglaModeOptionPill(
                    title = stringResource(R.string.theme_bangla_probhat_label),
                    subtitle = stringResource(R.string.theme_bangla_probhat_desc),
                    selected = settings.defaultBanglaMode == DefaultBanglaMode.PROBHAT,
                    onClick = { onSelectBanglaMode(DefaultBanglaMode.PROBHAT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bangla_mode_probhat")
                )
                BanglaModeOptionPill(
                    title = stringResource(R.string.theme_bangla_jatiyo_label),
                    subtitle = stringResource(R.string.theme_bangla_jatiyo_desc),
                    selected = settings.defaultBanglaMode == DefaultBanglaMode.JATIYO,
                    onClick = { onSelectBanglaMode(DefaultBanglaMode.JATIYO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bangla_mode_jatiyo")
                )
            }
        }

        // Smart Prediction & Local Learning Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(preset.elevated)
                .border(1.dp, preset.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.smart_dict_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.smart_dict_count, learnedCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        PersonalDictionaryStore.clearAll(context)
                        clearedBanner = true
                    },
                    enabled = learnedCount > 0,
                    modifier = Modifier.testTag("clear_learned_words_btn")
                ) {
                    Text(
                        text = stringResource(R.string.smart_dict_clear),
                        color = if (learnedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (clearedBanner && learnedCount == 0) {
                Text(
                    text = stringResource(R.string.smart_dict_cleared),
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryCyan
                )
            } else {
                Text(
                    text = stringResource(R.string.smart_dict_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Tap Feedback Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(preset.elevated)
                .border(1.dp, preset.border, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_tap_feedback_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.theme_haptic_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HapticStrength.entries.forEach { strength ->
                        val selected = settings.hapticStrength == strength
                        SegmentedChoicePill(
                            label = strength.label,
                            selected = selected,
                            onClick = {
                                onSelectHapticStrength(strength)
                                when (strength) {
                                    HapticStrength.OFF -> Unit
                                    HapticStrength.LIGHT -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    HapticStrength.STRONG -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("haptic_${strength.wireValue}")
                        )
                    }
                }
            }

            FeedbackToggleRow(
                title = stringResource(R.string.theme_key_sound_label),
                subtitle = stringResource(R.string.theme_key_sound_desc),
                checked = settings.keySoundEnabled,
                onCheckedChange = onToggleKeySound,
                testTag = "pref_key_sound_switch"
            )

            FeedbackToggleRow(
                title = stringResource(R.string.theme_key_popup_label),
                subtitle = stringResource(R.string.theme_key_popup_desc),
                checked = settings.keyPopupEnabled,
                onCheckedChange = onToggleKeyPopup,
                testTag = "pref_key_popup_switch"
            )
        }
    }
}

@Composable
private fun MiniKeyboardPreview(banglaMode: DefaultBanglaMode) {
    val preset = VibeThemeCatalog.ridmikBlack
    val accent = VibeThemeCatalog.ridmikCyan
    val keysRow = when (banglaMode) {
        DefaultBanglaMode.PROBHAT -> listOf("দ", "ূ", "ী", "র", "ট", "এ", "ু")
        DefaultBanglaMode.JATIYO -> listOf("ৌ", "ৈ", "া", "ী", "ূ", "ব", "হ")
    }
    val spaceLabel = "◄  ${banglaMode.shortLabel}  ►"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(preset.canvas)
            .border(1.dp, preset.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Gen-Z AI  |  Normal AI  |  Lens",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = preset.inkMuted
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.darkColor)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Black",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent.onDarkColor
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            keysRow.forEach { glyph ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(androidx.compose.ui.graphics.Color(0xFF222222)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = glyph,
                        fontFamily = NotoSansBengaliFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = preset.ink
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(androidx.compose.ui.graphics.Color(0xFF151515)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "123",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = preset.ink
                )
            }
            Box(
                modifier = Modifier
                    .weight(3.1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(androidx.compose.ui.graphics.Color(0xFF222222)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = spaceLabel,
                    fontFamily = NotoSansBengaliFontFamily,
                    fontSize = 11.sp,
                    color = preset.ink,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.darkColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "↵",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent.onDarkColor
                )
            }
        }
    }
}

@Composable
private fun SegmentedChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) primary else VibeThemeCatalog.ridmikBlack.high)
            .tactileClickable(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BanglaModeOptionPill(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) primary else VibeThemeCatalog.ridmikBlack.elevated)
            .then(
                if (!selected) Modifier.border(1.dp, VibeThemeCatalog.ridmikBlack.border, RoundedCornerShape(12.dp))
                else Modifier
            )
            .tactileClickable(pressedScale = 0.96f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            fontFamily = NotoSansBengaliFontFamily,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = subtitle,
            fontFamily = NotoSansBengaliFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun FeedbackToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
