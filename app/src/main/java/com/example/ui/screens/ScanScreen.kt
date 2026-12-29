package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RemnantItem
import com.example.data.ScanFilter
import com.example.data.formatTimestamp
import com.example.ui.components.AppBrandHeader
import com.example.ui.components.RemnantListCard
import com.example.ui.components.ShizukuStatusBanner
import com.example.ui.theme.CleanIllustrationBgLight
import com.example.viewmodel.MainUiState

@Composable
fun ScanScreen(
    uiState: MainUiState,
    loadIcon: (String) -> Drawable?,
    onStartScan: () -> Unit,
    onShizukuAction: () -> Unit,
    onPickFolder: () -> Unit,
    onPickApk: () -> Unit,
    onSelectFilter: (ScanFilter) -> Unit,
    onSelectItem: (RemnantItem) -> Unit,
    onOpenConflictTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            AppBrandHeader(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.scan_subtitle),
            )
        }

        item(key = "shizuku_banner") {
            ShizukuStatusBanner(
                status = uiState.shizukuStatus,
                uidLabel = uiState.shizukuUidLabel,
                onActionClick = onShizukuAction,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "hero_card") {
            ScanHeroCard(
                uiState = uiState,
                onStartScan = onStartScan,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onPickFolder,
                    enabled = !uiState.isFolderScanning,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("pick_folder_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (uiState.isFolderScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scan_action_folder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalButton(
                    onClick = onPickApk,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("pick_apk_quick_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scan_action_apk),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        item(key = "filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val filterSpecs = listOf(
                    Triple(ScanFilter.ALL, stringResource(R.string.filter_all), uiState.activeItems.size),
                    Triple(ScanFilter.KEPT_DATA, stringResource(R.string.filter_kept_data), uiState.keptDataCount),
                    Triple(ScanFilter.FILES, stringResource(R.string.filter_residual_files), uiState.residualFileCount),
                    Triple(ScanFilter.IGNORED, stringResource(R.string.filter_ignored), uiState.ignoredItems.size),
                )
                filterSpecs.forEach { (filter, label, count) ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = "$label ($count)",
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        val itemsToShow = uiState.filteredItems
        if (itemsToShow.isEmpty() && !uiState.isScanning) {
            item(key = "empty_state") {
                CleanOrEmptyCard(
                    isCleanAllState = uiState.selectedFilter == ScanFilter.ALL && uiState.activeItems.isEmpty(),
                    onOpenConflictTab = onOpenConflictTab,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        } else {
            items(itemsToShow, key = { it.id }) { item ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(150)),
                ) {
                    RemnantListCard(
                        item = item,
                        isIgnored = uiState.preferences.ignoredIds.contains(item.id),
                        loadIcon = loadIcon,
                        onClick = { onSelectItem(item) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanHeroCard(
    uiState: MainUiState,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCount = uiState.activeItems.size
    val hasIssues = activeCount > 0

    val infiniteTransition = rememberInfiniteTransition(label = "scan_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scan_angle",
    )

    val gradientStart = when {
        uiState.isScanning -> MaterialTheme.colorScheme.primaryContainer
        hasIssues -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val gradientEnd = MaterialTheme.colorScheme.surfaceContainerLow

    val contentColor = when {
        uiState.isScanning -> MaterialTheme.colorScheme.onPrimaryContainer
        hasIssues -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val ringActiveColor = when {
        hasIssues && !uiState.isScanning -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val ringTrackColor = ringActiveColor.copy(alpha = 0.2f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(gradientStart.copy(alpha = 0.72f), gradientEnd)
                    )
                )
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = ringTrackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        if (uiState.isScanning) {
                            drawArc(
                                color = ringActiveColor,
                                startAngle = sweepAngle,
                                sweepAngle = 110f,
                                useCenter = false,
                                style = stroke,
                            )
                        } else if (uiState.hasCompletedScan) {
                            drawArc(
                                color = ringActiveColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (uiState.isScanning) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(34.dp),
                            )
                        } else if (!uiState.hasCompletedScan) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(34.dp),
                            )
                        } else if (hasIssues) {
                            Text(
                                text = "$activeCount",
                                style = MaterialTheme.typography.displaySmall,
                                color = contentColor,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ringActiveColor,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val statusTitle = when {
                    uiState.isScanning -> stringResource(R.string.scan_status_scanning)
                    !uiState.hasCompletedScan -> stringResource(R.string.scan_status_idle)
                    hasIssues -> stringResource(R.string.scan_status_found, activeCount)
                    else -> stringResource(R.string.scan_status_clean)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (hasIssues && !uiState.isScanning) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = ringActiveColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }

                if (uiState.preferences.lastScanTimeMs > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.scan_last_check,
                            formatTimestamp(uiState.preferences.lastScanTimeMs),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onStartScan,
                    enabled = !uiState.isScanning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_scan_button"),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.hasCompletedScan) Icons.Rounded.Refresh else Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            uiState.isScanning -> stringResource(R.string.scan_btn_scanning)
                            uiState.hasCompletedScan -> stringResource(R.string.scan_btn_rescan)
                            else -> stringResource(R.string.scan_btn_start)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanOrEmptyCard(
    isCleanAllState: Boolean,
    onOpenConflictTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_clean_state)
    } else {
        null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isCleanAllState) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CleanIllustrationBgLight),
                ) {
                    AsyncImage(
                        model = R.drawable.img_clean_state,
                        contentDescription = stringResource(R.string.cd_clean_illustration),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text(
                text = stringResource(
                    if (isCleanAllState) R.string.empty_clean_title else R.string.empty_filter_title
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (isCleanAllState) R.string.empty_clean_desc else R.string.empty_filter_desc
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (isCleanAllState) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_folder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onOpenConflictTab,
                    modifier = Modifier.testTag("empty_open_conflicts_button"),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.conflict_title))
                }
            }
        }
    }
}
