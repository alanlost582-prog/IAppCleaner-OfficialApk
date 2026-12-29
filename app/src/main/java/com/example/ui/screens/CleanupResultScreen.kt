package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CleanupMode
import com.example.data.CleanupReport
import com.example.data.CleanupStepResult
import com.example.data.CleanupStepStatus
import com.example.shizuku.ShizukuStatus
import com.example.ui.components.CommandCopyBox
import com.example.ui.components.StatusPill
import com.example.ui.components.onWarningContainerColor
import com.example.ui.components.warningContainerColor
import com.example.ui.theme.JetBrainsMono

@Composable
fun CleanupResultScreen(
    report: CleanupReport,
    shizukuStatus: ShizukuStatus,
    onCopyAdb: (String) -> Unit,
    onShizukuAction: () -> Unit,
    onRetryIntense: () -> Unit,
    onRescanAndClose: () -> Unit,
    onCloseHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = report.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 280),
        label = "intense_progress",
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cleanup_result_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            ResultHeroCard(
                report = report,
                animatedProgress = animatedProgress,
            )
        }

        if (!report.isRunning) {
            item(key = "stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.result_stat_ok),
                        value = "${report.completedCount}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.result_stat_clean),
                        value = "${report.cleanAlreadyCount}",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.result_stat_pending),
                        value = "${report.pendingOrFailedCount}",
                        containerColor = if (report.pendingOrFailedCount > 0) {
                            warningContainerColor()
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (report.pendingOrFailedCount > 0) {
                            onWarningContainerColor()
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "log_title") {
            Text(
                text = stringResource(R.string.result_log_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }

        itemsIndexed(report.steps, key = { _, step -> step.id }) { index, step ->
            CleanupStepCard(index = index + 1, step = step)
        }

        if (!report.isRunning && report.fallbackAdbScript != null && report.needsShizukuOrAdb) {
            item(key = "adb_script") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.result_script_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CommandCopyBox(
                            label = null,
                            command = report.fallbackAdbScript,
                            onCopy = onCopyAdb,
                        )

                        if (shizukuStatus != ShizukuStatus.CONNECTED) {
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = onShizukuAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("result_shizuku_action_button"),
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (shizukuStatus) {
                                        ShizukuStatus.PERMISSION_REQUIRED -> stringResource(R.string.shizuku_btn_authorize)
                                        ShizukuStatus.NOT_RUNNING -> stringResource(R.string.shizuku_btn_open)
                                        ShizukuStatus.NOT_INSTALLED -> stringResource(R.string.shizuku_btn_refresh)
                                        ShizukuStatus.CONNECTED -> stringResource(R.string.badge_shizuku)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!report.isRunning) {
            item(key = "actions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!report.overallSuccess) {
                        FilledTonalButton(
                            onClick = onRetryIntense,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("result_retry_intense_button"),
                            shape = RoundedCornerShape(25.dp),
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.result_btn_retry_intense))
                        }
                    }

                    Button(
                        onClick = onRescanAndClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("result_rescan_button"),
                        shape = RoundedCornerShape(26.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.result_btn_rescan))
                    }

                    OutlinedButton(
                        onClick = onCloseHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("result_home_button"),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.result_btn_home))
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultHeroCard(
    report: CleanupReport,
    animatedProgress: Float,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "intense_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "intense_angle",
    )

    val (gradientTop, accentColor, heroIcon) = when {
        report.isRunning -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.CleaningServices,
        )
        report.overallSuccess -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.CheckCircle,
        )
        report.needsShizukuOrAdb -> Triple(
            warningContainerColor(),
            onWarningContainerColor(),
            Icons.Rounded.Warning,
        )
        else -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.error,
            Icons.Rounded.ErrorOutline,
        )
    }

    val title = when {
        report.isRunning -> stringResource(R.string.intense_title)
        report.overallSuccess -> stringResource(R.string.result_title_success)
        report.needsShizukuOrAdb -> stringResource(R.string.result_title_needs_shizuku)
        else -> stringResource(R.string.result_title_partial)
    }

    val subtitle = when {
        report.isRunning -> stringResource(R.string.intense_subtitle, report.appLabel)
        report.mode == CleanupMode.STANDARD_CONFIRMED -> stringResource(R.string.result_subtitle_confirmed)
        report.overallSuccess -> stringResource(R.string.result_subtitle_intense_ok)
        report.needsShizukuOrAdb -> stringResource(R.string.result_subtitle_no_shizuku)
        else -> stringResource(R.string.result_subtitle_intense_partial)
    }

    val modeLabel = when (report.mode) {
        CleanupMode.STANDARD_CONFIRMED -> stringResource(R.string.result_mode_standard)
        CleanupMode.SHIZUKU_STANDARD -> stringResource(R.string.result_mode_shizuku_std)
        CleanupMode.INTENSE_SHIZUKU -> stringResource(R.string.result_mode_intense_shizuku)
        CleanupMode.INTENSE_LOCAL -> stringResource(R.string.result_mode_intense_local)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(gradientTop.copy(alpha = 0.78f), MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                )
                .padding(horizontal = 22.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = accentColor.copy(alpha = 0.2f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        if (report.isRunning) {
                            drawArc(
                                color = accentColor,
                                startAngle = spinAngle,
                                sweepAngle = 115f,
                                useCenter = false,
                                style = stroke,
                            )
                        } else {
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                    }
                    Icon(
                        imageVector = heroIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(40.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                StatusPill(
                    text = modeLabel,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = report.packageName,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (report.isRunning) {
                    val finished = report.steps.count {
                        it.status != CleanupStepStatus.PENDING && it.status != CleanupStepStatus.RUNNING
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.intense_step_counter,
                            (finished + 1).coerceAtMost(report.steps.size),
                            report.steps.size,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CleanupStepCard(
    index: Int,
    step: CleanupStepResult,
) {
    val (badgeText, badgeBg, badgeFg) = when (step.status) {
        CleanupStepStatus.PENDING -> Triple(
            stringResource(R.string.step_status_pending),
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CleanupStepStatus.RUNNING -> Triple(
            stringResource(R.string.step_status_running),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        CleanupStepStatus.SUCCESS -> Triple(
            stringResource(R.string.step_status_ok),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        CleanupStepStatus.ALREADY_CLEAN -> Triple(
            stringResource(R.string.step_status_clean),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        CleanupStepStatus.SKIPPED_NO_SHIZUKU -> Triple(
            stringResource(R.string.step_status_skipped),
            warningContainerColor(),
            onWarningContainerColor(),
        )
        CleanupStepStatus.FAILED -> Triple(
            stringResource(R.string.step_status_failed),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                when (step.status) {
                    CleanupStepStatus.RUNNING -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = badgeFg,
                    )
                    CleanupStepStatus.SUCCESS -> Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp),
                    )
                    CleanupStepStatus.ALREADY_CLEAN -> Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp),
                    )
                    CleanupStepStatus.SKIPPED_NO_SHIZUKU -> Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp),
                    )
                    CleanupStepStatus.FAILED -> Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp),
                    )
                    CleanupStepStatus.PENDING -> Text(
                        text = "$index",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = badgeText,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = step.commandOrAction,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (step.outputDetail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = step.outputDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
