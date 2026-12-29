package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemSecurityUpdateWarning
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AppBrandHeader
import com.example.ui.components.CommandCopyBox
import com.example.viewmodel.MainUiState

@Composable
fun GuideScreen(
    uiState: MainUiState,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleIncludeSystem: (Boolean) -> Unit,
    onResetIgnored: () -> Unit,
    onCopyAdb: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val ignoredCount = uiState.preferences.ignoredIds.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            AppBrandHeader(
                title = stringResource(R.string.guide_title),
                subtitle = stringResource(R.string.guide_subtitle),
            )
        }

        item(key = "settings_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.guide_settings_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingToggleRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.guide_pref_dynamic),
                        description = stringResource(R.string.guide_pref_dynamic_desc),
                        checked = uiState.preferences.dynamicColorEnabled && dynamicSupported,
                        enabled = dynamicSupported,
                        onCheckedChange = onToggleDynamicColor,
                        testTag = "toggle_dynamic_color",
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingToggleRow(
                        icon = Icons.Rounded.SystemSecurityUpdateWarning,
                        title = stringResource(R.string.guide_pref_system),
                        description = stringResource(R.string.guide_pref_system_desc),
                        checked = uiState.preferences.includeSystemPackages,
                        enabled = true,
                        onCheckedChange = onToggleIncludeSystem,
                        testTag = "toggle_include_system",
                    )

                    if (ignoredCount > 0) {
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onResetIgnored,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_ignored_button"),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.guide_pref_reset_ignored, ignoredCount))
                        }
                    }
                }
            }
        }

        item(key = "faq_shizuku") {
            ExpandableGuideCard(
                icon = Icons.Rounded.Bolt,
                title = stringResource(R.string.guide_faq_shizuku_title),
                body = stringResource(R.string.guide_faq_shizuku_body),
                initiallyExpanded = true,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "faq_1") {
            ExpandableGuideCard(
                icon = Icons.Rounded.HelpOutline,
                title = stringResource(R.string.guide_faq_1_title),
                body = stringResource(R.string.guide_faq_1_body),
                initiallyExpanded = false,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "faq_2") {
            ExpandableGuideCard(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.guide_faq_2_title),
                body = stringResource(R.string.guide_faq_2_body),
                initiallyExpanded = false,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "faq_3") {
            ExpandableGuideCard(
                icon = Icons.Rounded.Terminal,
                title = stringResource(R.string.guide_faq_3_title),
                body = stringResource(R.string.guide_faq_3_body),
                initiallyExpanded = true,
                modifier = Modifier.padding(horizontal = 16.dp),
                extraContent = {
                    Spacer(modifier = Modifier.height(12.dp))
                    CommandCopyBox(
                        label = stringResource(R.string.guide_cmd_list_label),
                        command = "adb shell pm list packages -u",
                        onCopy = onCopyAdb,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CommandCopyBox(
                        label = stringResource(R.string.guide_cmd_remove_label),
                        command = "adb shell pm uninstall com.camerasideas.instashot",
                        onCopy = onCopyAdb,
                    )
                },
            )
        }

        item(key = "faq_4") {
            ExpandableGuideCard(
                icon = Icons.Rounded.Shield,
                title = stringResource(R.string.guide_faq_4_title),
                body = stringResource(R.string.guide_faq_4_body),
                initiallyExpanded = false,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun ExpandableGuideCard(
    icon: ImageVector,
    title: String,
    body: String,
    initiallyExpanded: Boolean,
    modifier: Modifier = Modifier,
    extraContent: (@Composable () -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    extraContent?.invoke()
                }
            }
        }
    }
}
