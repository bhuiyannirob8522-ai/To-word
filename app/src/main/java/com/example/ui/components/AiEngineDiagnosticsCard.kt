package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AiDiagnosticsSnapshot
import com.example.data.AppSettings
import com.example.data.ConnectionTestState
import kotlinx.coroutines.delay

@Composable
fun AiEngineDiagnosticsCard(
    settings: AppSettings,
    diagnostics: AiDiagnosticsSnapshot,
    connectionTestState: ConnectionTestState,
    keySaveStatus: String?,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }

    var keyDraft by remember { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    var diagnosticsExpanded by remember {
        mutableStateOf(diagnostics.lastErrorSummary.isNotBlank() && !settings.hasPersonalApiKey)
    }
    var copiedSha by remember { mutableStateOf(false) }

    LaunchedEffect(copiedSha) {
        if (copiedSha) {
            delay(1800L)
            copiedSha = false
        }
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

    val activeAccent = if (settings.hasPersonalApiKey) secondaryGlow else primaryGlow

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(
                shape = RoundedCornerShape(28.dp),
                accentGlow = activeAccent,
                secondaryGlow = secondaryGlow,
                alpha = 0.64f,
                elevation = 12.dp
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row with active engine badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .claySurface(
                            baseColor = activeAccent.copy(alpha = 0.22f),
                            cornerRadius = 14.dp,
                            elevation = 6.dp,
                            highlightAlpha = 0.35f
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.engine_card_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (settings.hasPersonalApiKey) R.string.engine_mode_personal
                            else R.string.engine_mode_firebase
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = activeAccent
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.engine_card_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (settings.hasPersonalApiKey) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(secondaryGlow.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = secondaryGlow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.engine_key_saved_label, settings.personalApiKeyMask),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        OutlinedTextField(
            value = keyDraft,
            onValueChange = { keyDraft = it },
            singleLine = true,
            label = { Text(stringResource(R.string.engine_key_label)) },
            placeholder = { Text(stringResource(R.string.engine_key_placeholder)) },
            visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(
                    onClick = { showKeyText = !showKeyText },
                    modifier = Modifier.testTag("toggle_api_key_visibility")
                ) {
                    Text(
                        text = if (showKeyText) "Hide" else "Show",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = activeAccent
                    )
                }
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("personal_api_key_input")
        )

        Text(
            text = stringResource(R.string.engine_key_privacy_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )

        // Primary action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .claySurface(
                        baseColor = activeAccent,
                        cornerRadius = 16.dp,
                        elevation = 8.dp,
                        highlightAlpha = 0.4f
                    )
                    .clickable {
                        onSaveApiKey(keyDraft)
                        if (keyDraft.isNotBlank()) {
                            keyDraft = ""
                            showKeyText = false
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("save_api_key_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.engine_key_save_btn),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .glassPanel(
                        shape = RoundedCornerShape(16.dp),
                        accentGlow = secondaryGlow,
                        alpha = 0.65f,
                        elevation = 4.dp
                    )
                    .clickable(enabled = connectionTestState !is ConnectionTestState.Testing) {
                        onTestConnection(keyDraft.trim().takeIf { it.isNotEmpty() })
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("test_ai_connection_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (connectionTestState is ConnectionTestState.Testing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = secondaryGlow
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = secondaryGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (connectionTestState is ConnectionTestState.Testing) R.string.engine_testing_label
                            else R.string.engine_test_btn
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        if (settings.hasPersonalApiKey) {
            TextButton(
                onClick = onClearApiKey,
                modifier = Modifier
                    .align(Alignment.End)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("clear_api_key_button")
            ) {
                Text(
                    text = stringResource(R.string.engine_key_clear_btn),
                    color = errorColor
                )
            }
        }

        AnimatedVisibility(visible = !keySaveStatus.isNullOrBlank()) {
            Text(
                text = keySaveStatus.orEmpty(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = secondaryGlow
            )
        }

        // Connection test result banner
        AnimatedVisibility(
            visible = connectionTestState is ConnectionTestState.Success ||
                connectionTestState is ConnectionTestState.Failure,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            when (connectionTestState) {
                is ConnectionTestState.Success -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(primaryGlow.copy(alpha = 0.14f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = primaryGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.engine_test_success,
                                connectionTestState.engineLabel,
                                connectionTestState.latencyMs,
                                connectionTestState.sampleOutput
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                is ConnectionTestState.Failure -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(errorColor.copy(alpha = 0.12f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_ui_error),
                                contentDescription = null,
                                tint = errorColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = connectionTestState.message,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = errorColor
                            )
                        }
                        if (connectionTestState.hint.isNotBlank()) {
                            Text(
                                text = connectionTestState.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> Unit
            }
        }

        // Expandable App Check & Signing Diagnostics panel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { diagnosticsExpanded = !diagnosticsExpanded }
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .testTag("toggle_appcheck_diagnostics"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.engine_diagnostics_toggle),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (diagnosticsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = diagnosticsExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagnosticRow(
                    label = stringResource(R.string.engine_diag_build),
                    value = if (diagnostics.isReleaseBuild) "Release" else "Debug",
                    valueColor = if (diagnostics.isReleaseBuild) secondaryGlow else tertiaryGlow
                )
                DiagnosticRow(
                    label = stringResource(R.string.engine_diag_firebase),
                    value = if (diagnostics.firebaseInitialized) "Ready" else "Missing",
                    valueColor = if (diagnostics.firebaseInitialized) primaryGlow else errorColor
                )
                DiagnosticRow(
                    label = stringResource(R.string.engine_diag_provider),
                    value = diagnostics.appCheckProvider,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                DiagnosticRow(
                    label = stringResource(R.string.engine_diag_site_key),
                    value = if (diagnostics.recaptchaKeyResolved) "Found" else "Not found / Debug",
                    valueColor = if (diagnostics.recaptchaKeyResolved) primaryGlow else MaterialTheme.colorScheme.onSurfaceVariant
                )
                DiagnosticRow(
                    label = stringResource(R.string.engine_diag_status),
                    value = diagnostics.appCheckStatus,
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (diagnostics.lastEngineUsed.isNotBlank()) {
                    DiagnosticRow(
                        label = stringResource(R.string.engine_diag_last_engine),
                        value = if (diagnostics.lastLatencyMs > 0L) {
                            "${diagnostics.lastEngineUsed} (${diagnostics.lastLatencyMs} ms)"
                        } else {
                            diagnostics.lastEngineUsed
                        },
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (diagnostics.lastErrorSummary.isNotBlank()) {
                    DiagnosticRow(
                        label = stringResource(R.string.engine_diag_last_error),
                        value = diagnostics.lastErrorSummary,
                        valueColor = errorColor
                    )
                }
                if (diagnostics.signingSha256.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.engine_diag_sha256),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("TransKey SHA-256", diagnostics.signingSha256)
                                    )
                                    copiedSha = true
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("copy_sha256_button")
                            ) {
                                if (copiedSha) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.cd_copy_sha256),
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_kb_copy),
                                        contentDescription = stringResource(R.string.cd_copy_sha256),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(
                                        if (copiedSha) R.string.engine_diag_copied_sha
                                        else R.string.engine_diag_copy_sha
                                    )
                                )
                            }
                        }
                        Text(
                            text = diagnostics.signingSha256,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor
        )
    }
}
