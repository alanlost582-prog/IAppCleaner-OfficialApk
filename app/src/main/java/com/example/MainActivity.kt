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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Troubleshoot
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.shizuku.ShizukuStatus
import com.example.ui.components.RemnantDetailSheet
import com.example.ui.components.UninstallVerificationDialog
import com.example.ui.screens.CleanupResultScreen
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.SCAN) }

    // Refresh Shizuku state and show post-uninstall verification dialog when returning to app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeReport = uiState.cleanupReport

    BackHandler(enabled = activeReport != null && !activeReport.isRunning) {
        viewModel.dismissCleanupReport()
    }
    BackHandler(enabled = activeReport == null && currentTab != AppTab.SCAN) {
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
        clipboard.setPrimaryClip(ClipData.newPlainText("IAppCleanS ADB", text))
        viewModel.showMessage(context.getString(R.string.msg_adb_copied))
    }

    val handleShizukuAction: () -> Unit = {
        when (uiState.shizukuStatus) {
            ShizukuStatus.PERMISSION_REQUIRED -> viewModel.requestShizukuPermission()
            ShizukuStatus.NOT_RUNNING -> {
                val intent = viewModel.shizukuManager.createOpenShizukuIntent()
                if (intent != null) {
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        viewModel.showMessage(context.getString(R.string.msg_shizuku_open_error))
                    }
                } else {
                    viewModel.showMessage(context.getString(R.string.msg_shizuku_not_installed))
                }
            }
            ShizukuStatus.NOT_INSTALLED -> {
                viewModel.refreshShizukuStatus()
                viewModel.showMessage(context.getString(R.string.msg_shizuku_not_installed))
            }
            ShizukuStatus.CONNECTED -> viewModel.refreshShizukuStatus()
        }
    }

    val launchSmartUninstall: (packageName: String, displayName: String) -> Unit = { pkg, label ->
        if (uiState.shizukuStatus == ShizukuStatus.CONNECTED) {
            viewModel.uninstallViaShizukuAndPrompt(pkg, label)
        } else {
            try {
                viewModel.markPendingSystemUninstall(pkg, label)
                val intent = viewModel.scannerRepository.createUninstallIntent(pkg)
                context.startActivity(intent)
                viewModel.showMessage(context.getString(R.string.msg_uninstall_launched))
            } catch (_: Exception) {
                viewModel.showMessage(context.getString(R.string.msg_settings_error))
            }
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
        val useNavigationRail = maxWidth >= 600.dp && activeReport == null

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && activeReport == null) {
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

                    if (activeReport != null) {
                        CleanupResultScreen(
                            report = activeReport,
                            shizukuStatus = uiState.shizukuStatus,
                            onCopyAdb = copyToClipboard,
                            onShizukuAction = handleShizukuAction,
                            onRetryIntense = {
                                viewModel.startIntenseCleanup(activeReport.packageName, activeReport.appLabel)
                            },
                            onRescanAndClose = viewModel::dismissCleanupReportAndRescan,
                            onCloseHome = {
                                viewModel.dismissCleanupReport()
                                currentTab = AppTab.SCAN
                            },
                            modifier = contentModifier,
                        )
                    } else {
                        when (currentTab) {
                            AppTab.SCAN -> ScanScreen(
                                uiState = uiState,
                                loadIcon = viewModel.scannerRepository::loadAppIconDrawable,
                                onStartScan = { viewModel.runDeviceScan(showDelay = true) },
                                onShizukuAction = handleShizukuAction,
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
                                onUninstallPackage = launchSmartUninstall,
                                onIntenseCleanup = viewModel::startIntenseCleanup,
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
    }

    if (uiState.isUninstallingViaShizuku) {
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.shizuku_running_uninstall),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    uiState.verificationPrompt?.let { prompt ->
        UninstallVerificationDialog(
            prompt = prompt,
            onConfirmWorked = viewModel::confirmUninstallWorked,
            onConfirmFailed = viewModel::confirmUninstallFailedStartIntense,
            onDismiss = viewModel::dismissVerificationPrompt,
        )
    }

    uiState.selectedItem?.let { item ->
        RemnantDetailSheet(
            item = item,
            isIgnored = uiState.preferences.ignoredIds.contains(item.id),
            shizukuConnected = uiState.shizukuStatus == ShizukuStatus.CONNECTED,
            loadIcon = viewModel.scannerRepository::loadAppIconDrawable,
            onDismiss = viewModel::dismissSelectedItem,
            onUninstallPackage = { pkg, label ->
                viewModel.dismissSelectedItem()
                launchSmartUninstall(pkg, label)
            },
            onIntenseCleanup = { pkg, label ->
                viewModel.dismissSelectedItem()
                viewModel.startIntenseCleanup(pkg, label)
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
