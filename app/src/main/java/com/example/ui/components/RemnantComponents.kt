package com.example.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RemnantItem
import com.example.data.RemnantType
import com.example.data.VerificationPrompt
import com.example.data.formatFileSize
import com.example.data.formatTimestamp
import com.example.shizuku.ShizukuStatus
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OnWarningContainerDark
import com.example.ui.theme.OnWarningContainerLight
import com.example.ui.theme.WarningContainerDark
import com.example.ui.theme.WarningContainerLight

@Composable
fun AppBrandHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_clean_brush_art)
    } else {
        null
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = R.drawable.ic_clean_brush_art,
            contentDescription = stringResource(R.string.cd_app_logo),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ShizukuStatusBanner(
    status: ShizukuStatus,
    uidLabel: String?,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (containerColor, contentColor, icon, statusText, actionLabel) = when (status) {
        ShizukuStatus.CONNECTED -> ShizukuVisual(
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.Bolt,
            text = stringResource(R.string.shizuku_status_connected, uidLabel ?: "ADB"),
            action = null,
        )
        ShizukuStatus.PERMISSION_REQUIRED -> ShizukuVisual(
            bg = warningContainerColor(),
            fg = onWarningContainerColor(),
            icon = Icons.Rounded.Security,
            text = stringResource(R.string.shizuku_status_permission),
            action = stringResource(R.string.shizuku_btn_authorize),
        )
        ShizukuStatus.NOT_RUNNING -> ShizukuVisual(
            bg = MaterialTheme.colorScheme.secondaryContainer,
            fg = MaterialTheme.colorScheme.onSecondaryContainer,
            icon = Icons.Rounded.Security,
            text = stringResource(R.string.shizuku_status_not_running),
            action = stringResource(R.string.shizuku_btn_open),
        )
        ShizukuStatus.NOT_INSTALLED -> ShizukuVisual(
            bg = MaterialTheme.colorScheme.surfaceContainerHigh,
            fg = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Rounded.Security,
            text = stringResource(R.string.shizuku_status_not_installed),
            action = stringResource(R.string.shizuku_btn_refresh),
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("shizuku_status_banner"),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.cd_shizuku_status),
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shizuku_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("shizuku_action_button"),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text(
                        text = actionLabel,
                        maxLines = 1,
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

private data class ShizukuVisual(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val text: String,
    val action: String?,
)

@Composable
fun UninstallVerificationDialog(
    prompt: VerificationPrompt,
    onConfirmWorked: () -> Unit,
    onConfirmFailed: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CleaningServices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.verify_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.verify_dialog_body, prompt.appLabel, prompt.packageName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!prompt.lastCommandOutput.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = prompt.lastCommandOutput,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.verify_dialog_no_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmWorked,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("verify_yes_button"),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.verify_dialog_yes))
            }
        },
        dismissButton = {
            FilledTonalButton(
                onClick = onConfirmFailed,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("verify_no_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.verify_dialog_no))
            }
        },
    )
}

@Composable
fun AppIconBadge(
    type: RemnantType,
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(drawable) {
        drawable?.let {
            try {
                it.toBitmap(width = 96, height = 96).asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    val containerColor = when (type) {
        RemnantType.KEPT_DATA_PACKAGE -> MaterialTheme.colorScheme.errorContainer
        RemnantType.LEFTOVER_APK -> MaterialTheme.colorScheme.primaryContainer
        RemnantType.ORPHAN_FOLDER -> MaterialTheme.colorScheme.secondaryContainer
    }
    val iconTint = when (type) {
        RemnantType.KEPT_DATA_PACKAGE -> MaterialTheme.colorScheme.onErrorContainer
        RemnantType.LEFTOVER_APK -> MaterialTheme.colorScheme.onPrimaryContainer
        RemnantType.ORPHAN_FOLDER -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Box(
        modifier = modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (bitmap != null) MaterialTheme.colorScheme.surfaceContainer else containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Fit,
            )
        } else {
            Icon(
                imageVector = when (type) {
                    RemnantType.KEPT_DATA_PACKAGE -> Icons.Rounded.CleaningServices
                    RemnantType.LEFTOVER_APK -> Icons.Rounded.Android
                    RemnantType.ORPHAN_FOLDER -> Icons.Rounded.FolderDelete
                },
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun warningContainerColor(): Color {
    return if (isSystemInDarkTheme()) WarningContainerDark else WarningContainerLight
}

@Composable
fun onWarningContainerColor(): Color {
    return if (isSystemInDarkTheme()) OnWarningContainerDark else OnWarningContainerLight
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemnantListCard(
    item: RemnantItem,
    isIgnored: Boolean,
    loadIcon: (String) -> Drawable?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconDrawable = remember(item.packageName, item.type) {
        if (item.type == RemnantType.KEPT_DATA_PACKAGE && item.packageName != null) {
            loadIcon(item.packageName)
        } else {
            null
        }
    }

    val badgeText = when {
        isIgnored -> stringResource(R.string.badge_ignored)
        item.type == RemnantType.KEPT_DATA_PACKAGE -> stringResource(R.string.badge_high_conflict)
        else -> stringResource(R.string.badge_medium_conflict)
    }
    val badgeBg = when {
        isIgnored -> MaterialTheme.colorScheme.surfaceContainerHighest
        item.type == RemnantType.KEPT_DATA_PACKAGE -> MaterialTheme.colorScheme.errorContainer
        else -> warningContainerColor()
    }
    val badgeFg = when {
        isIgnored -> MaterialTheme.colorScheme.onSurfaceVariant
        item.type == RemnantType.KEPT_DATA_PACKAGE -> MaterialTheme.colorScheme.onErrorContainer
        else -> onWarningContainerColor()
    }

    val typeLabel = when (item.type) {
        RemnantType.KEPT_DATA_PACKAGE -> stringResource(R.string.type_kept_data)
        RemnantType.LEFTOVER_APK -> stringResource(R.string.type_leftover_apk)
        RemnantType.ORPHAN_FOLDER -> stringResource(R.string.type_orphan_folder)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("remnant_item_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconBadge(
                type = item.type,
                drawable = iconDrawable,
                contentDescription = stringResource(R.string.cd_app_icon, item.displayName),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.packageName ?: item.detailNote ?: typeLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (item.packageName != null) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatusPill(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
                    if (item.detectedViaShizuku) {
                        StatusPill(
                            text = stringResource(R.string.badge_shizuku),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (item.isSystemApp) {
                        StatusPill(
                            text = stringResource(R.string.badge_system),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    if (item.sizeBytes != null && item.sizeBytes > 0L) {
                        StatusPill(
                            text = formatFileSize(item.sizeBytes),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun CommandCopyBox(
    label: String?,
    command: String,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = command,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = { onCopy(command) },
                modifier = Modifier.testTag("copy_adb_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_command),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RemnantDetailSheet(
    item: RemnantItem,
    isIgnored: Boolean,
    shizukuConnected: Boolean,
    loadIcon: (String) -> Drawable?,
    onDismiss: () -> Unit,
    onUninstallPackage: (packageName: String, displayName: String) -> Unit,
    onIntenseCleanup: (packageName: String, displayName: String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onDeleteFile: (RemnantItem) -> Unit,
    onCopyAdb: (String) -> Unit,
    onToggleIgnore: (RemnantItem) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val iconDrawable = remember(item.packageName, item.type) {
        if (item.type == RemnantType.KEPT_DATA_PACKAGE && item.packageName != null) {
            loadIcon(item.packageName)
        } else {
            null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconBadge(
                    type = item.type,
                    drawable = iconDrawable,
                    contentDescription = stringResource(R.string.cd_app_icon, item.displayName),
                    modifier = Modifier.size(54.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val typeText = when (item.type) {
                        RemnantType.KEPT_DATA_PACKAGE -> stringResource(R.string.type_kept_data)
                        RemnantType.LEFTOVER_APK -> stringResource(R.string.type_leftover_apk)
                        RemnantType.ORPHAN_FOLDER -> stringResource(R.string.type_orphan_folder)
                    }
                    Text(
                        text = typeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.packageName != null) {
                    DetailChip(label = stringResource(R.string.sheet_pkg_label), value = item.packageName, mono = true)
                }
                if (item.versionLabel != null) {
                    DetailChip(label = stringResource(R.string.sheet_version_label), value = item.versionLabel)
                }
                if (item.sizeBytes != null && item.sizeBytes > 0L) {
                    DetailChip(label = stringResource(R.string.sheet_size_label), value = formatFileSize(item.sizeBytes))
                }
                if (item.signatureShort != null) {
                    DetailChip(label = "SHA-256", value = item.signatureShort, mono = true)
                }
                if (item.lastModifiedMs != null && item.lastModifiedMs > 0L) {
                    DetailChip(label = "Fecha", value = formatTimestamp(item.lastModifiedMs))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sheet_why_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val explanation = when (item.type) {
                RemnantType.KEPT_DATA_PACKAGE -> stringResource(R.string.sheet_why_kept_data)
                RemnantType.LEFTOVER_APK -> stringResource(R.string.sheet_why_apk)
                RemnantType.ORPHAN_FOLDER -> stringResource(R.string.sheet_why_folder)
            }
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            item.adbUninstallCommand?.let { adbCmd ->
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.sheet_adb_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                CommandCopyBox(
                    label = null,
                    command = adbCmd,
                    onCopy = onCopyAdb,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            when (item.type) {
                RemnantType.KEPT_DATA_PACKAGE -> {
                    val pkg = item.packageName.orEmpty()
                    Button(
                        onClick = { onUninstallPackage(pkg, item.displayName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sheet_uninstall_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (shizukuConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            contentColor = if (shizukuConnected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(
                            imageVector = if (shizukuConnected) Icons.Rounded.Bolt else Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (shizukuConnected) R.string.shizuku_uninstall_cta else R.string.sheet_action_uninstall
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { onIntenseCleanup(pkg, item.displayName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sheet_intense_button"),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sheet_action_intense))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onOpenSettings(pkg) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sheet_settings_button"),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sheet_action_settings),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleIgnore(item) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sheet_ignore_button"),
                        ) {
                            Icon(
                                imageVector = if (isIgnored) Icons.Rounded.Restore else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isIgnored) R.string.sheet_action_restore else R.string.sheet_action_ignore
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                RemnantType.LEFTOVER_APK, RemnantType.ORPHAN_FOLDER -> {
                    Button(
                        onClick = { onDeleteFile(item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sheet_delete_file_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sheet_action_delete_file))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (item.packageName != null) {
                            FilledTonalButton(
                                onClick = { onOpenSettings(item.packageName) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.sheet_action_settings), maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { onToggleIgnore(item) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sheet_ignore_button"),
                        ) {
                            Icon(
                                imageVector = if (isIgnored) Icons.Rounded.Restore else Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isIgnored) R.string.sheet_action_restore else R.string.sheet_action_ignore
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailChip(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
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
