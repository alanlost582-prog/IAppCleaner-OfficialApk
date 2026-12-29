package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Troubleshoot
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.RemnantDetailSheet
import com.example.ui.screens.ConflictScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.IAppCleanTheme
import com.example.viewmodel.IAppCleanViewModel

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    SCAN(
        labelRes = R.string.nav_scan,
        selectedIcon = Icons.Rounded.CleaningServices,
        unselectedIcon = Icons.Outlined.CleaningServices,
        testTag = "nav_tab_scan",
    ),
    CONFLICTS(
        labelRes = R.string.nav_conflicts,
        selectedIcon = Icons.Rounded.Troubleshoot,
        unselectedIcon = Icons.Outlined.Troubleshoot,
        testTag = "nav_tab_conflicts",
    ),
    GUIDE(
        labelRes = R.string.nav_guide,
        selectedIcon = Icons.Rounded.Help,
        unselectedIcon = Icons.Outlined.HelpOutline,
        testTag = "nav_tab_guide",
    ),
}

class MainActivity : ComponentActivity() {
    private val viewModel: IAppCleanViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            IAppCleanTheme(dynamicColor = uiState.preferences.dynamicColorEnabled) {
                IAppCleanApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun IAppCleanApp(viewModel: IAppCleanViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.SCAN) }

    // Return to Scan tab on back press from secondary tabs
    BackHandler(enabled = currentTab != AppTab.SCAN) {
        currentTab = AppTab.SCAN
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.scanSelectedFolder(uri)
        }
    }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            currentTab = AppTab.CONFLICTS
            viewModel.diagnoseApk(uri)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("IAppClean ADB", text))
        viewModel.showMessage(context.getString(R.string.msg_adb_copied))
    }

    val launchUninstall: (String) -> Unit = { pkg ->
        try {
            val intent = viewModel.scannerRepository.createUninstallIntent(pkg)
            context.startActivity(intent)
            viewModel.showMessage(context.getString(R.string.msg_uninstall_launched))
        } catch (_: Exception) {
            viewModel.showMessage(context.getString(R.string.msg_settings_error))
        }
    }

    val launchAppSettings: (String) -> Unit = { pkg ->
        try {
            val intent = viewModel.scannerRepository.createAppDetailsIntent(pkg)
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage(context.getString(R.string.msg_settings_error))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)

                    when (currentTab) {
                        AppTab.SCAN -> ScanScreen(
                            uiState = uiState,
                            loadIcon = viewModel.scannerRepository::loadAppIconDrawable,
                            onStartScan = { viewModel.runDeviceScan(showDelay = true) },
                            onPickFolder = { folderPickerLauncher.launch(null) },
                            onPickApk = {
                                apkPickerLauncher.launch(
                                    arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream",
                                    )
                                )
                            },
                            onSelectFilter = viewModel::setFilter,
                            onSelectItem = viewModel::selectItem,
                            onOpenConflictTab = { currentTab = AppTab.CONFLICTS },
                            modifier = contentModifier,
                        )

                        AppTab.CONFLICTS -> ConflictScreen(
                            uiState = uiState,
                            onQueryChange = viewModel::updateSearchQuery,
                            onRunQuery = viewModel::diagnoseCurrentQuery,
                            onQuickQuery = viewModel::diagnoseQuickQuery,
                            onClearQuery = viewModel::clearDiagnostics,
                            onPickApk = {
                                apkPickerLauncher.launch(
                                    arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream",
                                    )
                                )
                            },
                            onUninstallPackage = launchUninstall,
                            onOpenSettings = launchAppSettings,
                            onCopyAdb = copyToClipboard,
                            modifier = contentModifier,
                        )

                        AppTab.GUIDE -> GuideScreen(
                            uiState = uiState,
                            onToggleDynamicColor = viewModel::setDynamicColor,
                            onToggleIncludeSystem = viewModel::setIncludeSystem,
                            onResetIgnored = viewModel::resetIgnored,
                            onCopyAdb = copyToClipboard,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    uiState.selectedItem?.let { item ->
        RemnantDetailSheet(
            item = item,
            isIgnored = uiState.preferences.ignoredIds.contains(item.id),
            loadIcon = viewModel.scannerRepository::loadAppIconDrawable,
            onDismiss = viewModel::dismissSelectedItem,
            onUninstallPackage = { pkg ->
                viewModel.dismissSelectedItem()
                launchUninstall(pkg)
            },
            onOpenSettings = { pkg ->
                viewModel.dismissSelectedItem()
                launchAppSettings(pkg)
            },
            onDeleteFile = viewModel::deleteResidualFile,
            onCopyAdb = copyToClipboard,
            onToggleIgnore = viewModel::toggleIgnore,
        )
    }
}
