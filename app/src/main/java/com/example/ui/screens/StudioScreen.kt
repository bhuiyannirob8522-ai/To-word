package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppDiagnostics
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
import com.example.ui.components.claySurface
import com.example.ui.components.containsBengaliScript
import com.example.ui.components.glassPanel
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
    onOpenEngineSettings: () -> Unit = {},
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

    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    val startVoiceCapture: () -> Unit = {
        if (speechRecognizer == null) {
            voiceStatus = context.getString(R.string.voice_unavailable)
        } else {
            speechRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceStatus = context.getString(R.string.voice_listening)
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    isListening = false
                }
                override fun onError(error: Int) {
                    isListening = false
                    voiceStatus = null
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    voiceStatus = null
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        val merged = if (studioState.inputText.isBlank()) {
                            spoken
                        } else {
                            "${studioState.inputText.trimEnd()} $spoken"
                        }
                        onInputChanged(merged)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        voiceStatus = "“$partial”"
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            try {
                speechRecognizer.startListening(intent)
            } catch (_: Exception) {
                isListening = false
                voiceStatus = context.getString(R.string.voice_unavailable)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            voiceStatus = context.getString(R.string.voice_permission_needed)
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

    val styleAccent = lime
    val styleSecondaryAccent = cyan
    val styleOnAccent = MaterialTheme.colorScheme.onPrimary

    // Subtle calm ambient backdrop (no loud neon orbs)
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(styleAccent.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.5f, size.height * 0.08f)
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
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header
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
                                    letterSpacing = (-0.4).sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            )
                            Text(
                                text = stringResource(R.string.studio_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.3.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Frosted Glass Live pill
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .then(
                                    if (settings.autoTransform) {
                                        Modifier.claySurface(
                                            baseColor = styleAccent.copy(alpha = 0.25f),
                                            cornerRadius = 999.dp,
                                            elevation = 6.dp,
                                            highlightAlpha = 0.3f
                                        )
                                    } else {
                                        Modifier.glassPanel(
                                            shape = RoundedCornerShape(999.dp),
                                            accentGlow = styleAccent,
                                            alpha = 0.52f,
                                            elevation = 4.dp
                                        )
                                    }
                                )
                                .clickable { onToggleAutoTransform(!settings.autoTransform) }
                                .testTag("toggle_live_mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (settings.autoTransform) styleAccent
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                        )
                                )
                                Text(
                                    text = stringResource(
                                        if (settings.autoTransform) R.string.live_indicator else R.string.manual_indicator
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (settings.autoTransform) styleAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Frosted Glass JSON toggle circle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .glassPanel(
                                    shape = CircleShape,
                                    accentGlow = if (showJson) cyan else MaterialTheme.colorScheme.outlineVariant,
                                    alpha = 0.52f,
                                    elevation = 4.dp
                                )
                                .clickable(onClick = onToggleJsonPreview)
                                .testTag("toggle_json_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ui_code),
                                contentDescription = stringResource(R.string.cd_toggle_json),
                                tint = if (showJson) cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Glass Track + Puffy 3D Clay Knob Style Switch
                StyleSegmentedBar(
                    selected = studioState.selectedStyle,
                    onSelect = onStyleSelected
                )

                // Hero Frosted Glass Input Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(
                            shape = RoundedCornerShape(32.dp),
                            accentGlow = styleAccent,
                            secondaryGlow = styleSecondaryAccent,
                            borderWidth = 1.2.dp,
                            alpha = 0.60f,
                            elevation = 16.dp
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = voiceStatus ?: stringResource(R.string.input_label),
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                                color = if (isListening) magenta else styleAccent.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Voice Typing Mic Button
                                IconButton(
                                    onClick = {
                                        if (isListening) {
                                            try {
                                                speechRecognizer?.stopListening()
                                            } catch (_: Exception) {
                                            }
                                            isListening = false
                                            voiceStatus = null
                                        } else {
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPerm) {
                                                startVoiceCapture()
                                            } else {
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("studio_mic_button")
                                ) {
                                    Icon(
                                        painter = painterResource(if (isListening) R.drawable.ic_ui_stop else R.drawable.ic_kb_mic),
                                        contentDescription = stringResource(R.string.cd_voice_typing),
                                        tint = if (isListening) magenta else styleAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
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
                                        painter = painterResource(R.drawable.ic_kb_paste),
                                        contentDescription = stringResource(R.string.cd_paste_input),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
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
                                .padding(end = 8.dp, top = 6.dp, bottom = 16.dp)
                        ) {
                            if (studioState.inputText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.input_placeholder),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontSize = 20.sp,
                                        lineHeight = 29.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                )
                            }
                            BasicTextField(
                                value = studioState.inputText,
                                onValueChange = onInputChanged,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = if (inputHasBengali) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily,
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

                        // Puffy 3D Clay Translate Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .defaultMinSize(minHeight = 56.dp)
                                .claySurface(
                                    baseColor = styleAccent,
                                    cornerRadius = 22.dp,
                                    elevation = 12.dp,
                                    highlightAlpha = 0.52f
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
                                        painter = painterResource(
                                            if (studioState.selectedStyle == TranslateStyle.GEN_Z) {
                                                R.drawable.ic_ui_sparkles
                                            } else {
                                                R.drawable.ic_ui_translate
                                            }
                                        ),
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

                // Result Frosted Glass Area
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(DEFAULT_STARTER_PHRASES, key = { it.id }) { phrase ->
                                        ClayGlassStarterPill(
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
                                    .glassPanel(
                                        shape = RoundedCornerShape(30.dp),
                                        accentGlow = styleAccent,
                                        secondaryGlow = styleSecondaryAccent,
                                        alpha = 0.54f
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassPanel(
                                        shape = RoundedCornerShape(26.dp),
                                        accentGlow = MaterialTheme.colorScheme.error,
                                        secondaryGlow = MaterialTheme.colorScheme.tertiary,
                                        alpha = 0.65f
                                    )
                                    .padding(18.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_ui_error),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    val isEngineOrAppCheckError = remember(state.message) {
                                        AppDiagnostics.isAppCheckErrorMessage(state.message) ||
                                            state.message.contains("config missing", ignoreCase = true) ||
                                            state.message.contains("google_services_json", ignoreCase = true)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isEngineOrAppCheckError) {
                                            TextButton(
                                                onClick = onOpenEngineSettings,
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("fix_in_settings_button")
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.engine_fix_in_settings),
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                        TextButton(
                                            onClick = onDismissError,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(stringResource(R.string.cancel))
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
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.retry))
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
                                        .glassPanel(
                                            shape = RoundedCornerShape(32.dp),
                                            accentGlow = cardAccent,
                                            secondaryGlow = magenta,
                                            borderWidth = 1.2.dp,
                                            alpha = 0.62f,
                                            elevation = 16.dp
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
                                                color = cardAccent
                                            )
                                        }

                                        Text(
                                            text = state.result.output,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = if (isBangla) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily,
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
                                            // Puffy Clay Copy Pill
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .claySurface(
                                                        baseColor = if (copiedOutput) cardAccent else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        cornerRadius = 999.dp,
                                                        elevation = 6.dp,
                                                        highlightAlpha = if (copiedOutput) 0.45f else 0.2f
                                                    )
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
                                                val copyFg = if (copiedOutput) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (copiedOutput) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = stringResource(R.string.cd_copy_output),
                                                            tint = copyFg,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    } else {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_kb_copy),
                                                            contentDescription = stringResource(R.string.cd_copy_output),
                                                            tint = copyFg,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = stringResource(
                                                            if (copiedOutput) R.string.action_copied else R.string.action_copy
                                                        ),
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = copyFg
                                                    )
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(44.dp)
                                                        .glassPanel(
                                                            shape = CircleShape,
                                                            accentGlow = cardAccent,
                                                            alpha = 0.55f,
                                                            elevation = 4.dp
                                                        )
                                                        .clickable(onClick = onSwapOutputToInput)
                                                        .testTag("swap_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_ui_swap),
                                                        contentDescription = stringResource(R.string.cd_swap_to_input),
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(44.dp)
                                                        .glassPanel(
                                                            shape = CircleShape,
                                                            accentGlow = cyan,
                                                            alpha = 0.55f,
                                                            elevation = 4.dp
                                                        )
                                                        .clickable {
                                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "text/plain"
                                                                putExtra(Intent.EXTRA_TEXT, state.result.output)
                                                            }
                                                            context.startActivity(
                                                                Intent.createChooser(sendIntent, "Share via")
                                                            )
                                                        }
                                                        .testTag("share_output_button"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Share,
                                                        contentDescription = stringResource(R.string.cd_share_output),
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(DEFAULT_STARTER_PHRASES, key = { it.id }) { phrase ->
                                        ClayGlassStarterPill(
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
private fun ClayGlassStarterPill(
    phrase: StarterPhrase,
    onClick: () -> Unit
) {
    val isBengali = containsBengaliScript(phrase.text)
    val dotColor = if (!phrase.isEnglishInput) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    Box(
        modifier = Modifier
            .widthIn(max = 250.dp)
            .defaultMinSize(minHeight = 48.dp)
            .glassPanel(
                shape = RoundedCornerShape(999.dp),
                accentGlow = dotColor,
                alpha = 0.52f,
                elevation = 4.dp
            )
            .clickable(onClick = onClick)
            .testTag("starter_${phrase.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .claySurface(
                        baseColor = dotColor,
                        cornerRadius = 999.dp,
                        elevation = 2.dp,
                        highlightAlpha = 0.5f
                    )
            )
            Text(
                text = phrase.text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (isBengali) NotoSansBengaliFontFamily else PlusJakartaSansFontFamily,
                    fontSize = 13.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
