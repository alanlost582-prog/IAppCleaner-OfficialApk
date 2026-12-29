package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ConflictVerdict
import com.example.data.DiagnosticResult
import com.example.shizuku.ShizukuStatus
import com.example.ui.components.AppBrandHeader
import com.example.ui.components.CommandCopyBox
import com.example.ui.components.onWarningContainerColor
import com.example.ui.components.warningContainerColor
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.MainUiState

@Composable
fun ConflictScreen(
    uiState: MainUiState,
    onQueryChange: (String) -> Unit,
    onRunQuery: () -> Unit,
    onQuickQuery: (String) -> Unit,
    onClearQuery: () -> Unit,
    onPickApk: () -> Unit,
    onUninstallPackage: (packageName: String, displayName: String) -> Unit,
    onIntenseCleanup: (packageName: String, displayName: String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onCopyAdb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shizukuConnected = uiState.shizukuStatus == ShizukuStatus.CONNECTED
    val focusManager = LocalFocusManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            AppBrandHeader(
                title = stringResource(R.string.conflict_title),
                subtitle = stringResource(R.string.conflict_subtitle),
            )
        }

        item(key = "search_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.conflict_search_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.conflict_search_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conflict_package_input"),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.conflict_search_placeholder),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        onClearQuery()
                                    },
                                    modifier = Modifier.testTag("conflict_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onRunQuery()
                            }
                        ),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.conflict_quick_examples),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AssistChip(
                            onClick = {
                                focusManager.clearFocus()
                                onQuickQuery("com.camerasideas.instashot")
                            },
                            label = { Text("InShot") },
                            modifier = Modifier.testTag("quick_inshot_chip"),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onRunQuery()
                        },
                        enabled = uiState.searchQuery.isNotBlank() && !uiState.isDiagnosing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("conflict_verify_button"),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        if (uiState.isDiagnosing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.conflict_btn_check))
                    }
                }
            }
        }

        item(key = "apk_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.conflict_apk_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.conflict_apk_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onPickApk,
                            enabled = !uiState.isDiagnosing,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("conflict_pick_apk_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.conflict_btn_pick_apk))
                        }
                    }
                }
            }
        }

        items(uiState.diagnosticResults, key = { it.id }) { result ->
            DiagnosticResultCard(
                result = result,
                shizukuConnected = shizukuConnected,
                onUninstallPackage = onUninstallPackage,
                onIntenseCleanup = onIntenseCleanup,
                onOpenSettings = onOpenSettings,
                onCopyAdb = onCopyAdb,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticResultCard(
    result: DiagnosticResult,
    shizukuConnected: Boolean,
    onUninstallPackage: (packageName: String, displayName: String) -> Unit,
    onIntenseCleanup: (packageName: String, displayName: String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onCopyAdb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (containerColor, contentColor, icon) = when (result.verdict) {
        ConflictVerdict.GHOST_KEPT_DATA, ConflictVerdict.SIGNATURE_MISMATCH -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.ErrorOutline,
        )
        ConflictVerdict.VERSION_DOWNGRADE -> Triple(
            warningContainerColor(),
            onWarningContainerColor(),
            Icons.Rounded.Warning,
        )
        ConflictVerdict.INSTALLED_SAME_SIGNATURE, ConflictVerdict.CLEAN -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CheckCircle,
        )
        ConflictVerdict.INSTALLED_INFO -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.Info,
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = result.headline,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = result.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (result.packageName != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = result.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = result.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (result.installedVersion != null || result.candidateVersion != null ||
                result.installedSignatureShort != null || result.candidateSignatureShort != null
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    result.installedVersion?.let {
                        MiniInfoBadge(label = "Sistema", value = it)
                    }
                    result.candidateVersion?.let {
                        MiniInfoBadge(label = "APK", value = it)
                    }
                    result.installedSignatureShort?.let {
                        MiniInfoBadge(label = "Firma sist.", value = it, mono = true)
                    }
                    result.candidateSignatureShort?.let {
                        MiniInfoBadge(label = "Firma APK", value = it, mono = true)
                    }
                }
            }

            result.adbCommand?.let { cmd ->
                Spacer(modifier = Modifier.height(14.dp))
                CommandCopyBox(
                    label = "Comando ADB",
                    command = cmd,
                    onCopy = onCopyAdb,
                )
            }

            if (result.canOpenSystemActions && result.packageName != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (result.verdict == ConflictVerdict.GHOST_KEPT_DATA ||
                        result.verdict == ConflictVerdict.SIGNATURE_MISMATCH ||
                        result.verdict == ConflictVerdict.VERSION_DOWNGRADE
                    ) {
                        Button(
                            onClick = { onUninstallPackage(result.packageName, result.title) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (shizukuConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                contentColor = if (shizukuConnected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                            ),
                        ) {
                            Icon(
                                imageVector = if (shizukuConnected) Icons.Rounded.Bolt else Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (shizukuConnected) R.string.shizuku_uninstall_cta else R.string.sheet_action_uninstall
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenSettings(result.packageName) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.sheet_action_settings), maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = { onIntenseCleanup(result.packageName, result.title) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("conflict_intense_cleanup_button"),
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sheet_action_intense))
                }
            }
        }
    }
}

@Composable
private fun MiniInfoBadge(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = if (mono) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
