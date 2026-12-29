package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CleanupMode
import com.example.data.CleanupReport
import com.example.data.CleanupStepResult
import com.example.data.CleanupStepStatus
import com.example.data.DiagnosticResult
import com.example.data.PackageScannerRepository
import com.example.data.PreferencesRepository
import com.example.data.RemnantItem
import com.example.data.RemnantType
import com.example.data.ScanFilter
import com.example.data.UserPreferences
import com.example.data.VerificationPrompt
import com.example.shizuku.ShizukuManager
import com.example.shizuku.ShizukuStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val isScanning: Boolean = false,
    val isFolderScanning: Boolean = false,
    val isDiagnosing: Boolean = false,
    val isUninstallingViaShizuku: Boolean = false,
    val hasCompletedScan: Boolean = false,
    val packageRemnants: List<RemnantItem> = emptyList(),
    val folderRemnants: List<RemnantItem> = emptyList(),
    val lastFolderName: String? = null,
    val selectedFilter: ScanFilter = ScanFilter.ALL,
    val selectedItem: RemnantItem? = null,
    val searchQuery: String = "",
    val diagnosticResults: List<DiagnosticResult> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val shizukuUidLabel: String? = null,
    val verificationPrompt: VerificationPrompt? = null,
    val cleanupReport: CleanupReport? = null,
    val snackbarMessage: String? = null,
) {
    val allItems: List<RemnantItem>
        get() = packageRemnants + folderRemnants

    val activeItems: List<RemnantItem>
        get() = allItems.filterNot { preferences.ignoredIds.contains(it.id) }

    val ignoredItems: List<RemnantItem>
        get() = allItems.filter { preferences.ignoredIds.contains(it.id) }

    val filteredItems: List<RemnantItem>
        get() = when (selectedFilter) {
            ScanFilter.ALL -> activeItems
            ScanFilter.KEPT_DATA -> activeItems.filter { it.type == RemnantType.KEPT_DATA_PACKAGE }
            ScanFilter.FILES -> activeItems.filter {
                it.type == RemnantType.LEFTOVER_APK || it.type == RemnantType.ORPHAN_FOLDER
            }
            ScanFilter.IGNORED -> ignoredItems
        }

    val keptDataCount: Int
        get() = activeItems.count { it.type == RemnantType.KEPT_DATA_PACKAGE }

    val residualFileCount: Int
        get() = activeItems.count {
            it.type == RemnantType.LEFTOVER_APK || it.type == RemnantType.ORPHAN_FOLDER
        }
}

class IAppCleanViewModel(application: Application) : AndroidViewModel(application) {

    val scannerRepository = PackageScannerRepository(application.applicationContext)
    val shizukuManager = ShizukuManager(application.applicationContext)
    private val preferencesRepository = PreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var pendingSystemUninstall: Pair<String, String>? = null

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                val previousIncludeSystem = _uiState.value.preferences.includeSystemPackages
                val hadScan = _uiState.value.hasCompletedScan
                _uiState.update { it.copy(preferences = prefs) }
                if (hadScan && previousIncludeSystem != prefs.includeSystemPackages) {
                    runDeviceScan(showDelay = false)
                }
            }
        }
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            shizukuManager.privilegedUidLabel.collect { uidLabel ->
                _uiState.update { it.copy(shizukuUidLabel = uidLabel) }
            }
        }
        runDeviceScan(showDelay = false)
    }

    override fun onCleared() {
        super.onCleared()
        shizukuManager.release()
    }

    fun onAppResumed() {
        shizukuManager.refreshStatus()
        // If user just returned from system uninstall dialog, ask if deleting worked!
        val pending = pendingSystemUninstall
        if (pending != null) {
            pendingSystemUninstall = null
            _uiState.update {
                it.copy(
                    verificationPrompt = VerificationPrompt(
                        appLabel = pending.second,
                        packageName = pending.first,
                        usedShizuku = false,
                    )
                )
            }
        }
    }

    fun refreshShizukuStatus() {
        shizukuManager.refreshStatus()
        if (_uiState.value.shizukuStatus == ShizukuStatus.CONNECTED) {
            runDeviceScan(showDelay = false)
        }
    }

    fun requestShizukuPermission() {
        shizukuManager.requestPermission()
    }

    fun runDeviceScan(showDelay: Boolean = true) {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val startTime = System.currentTimeMillis()
            val includeSystem = _uiState.value.preferences.includeSystemPackages
            val pmResults = scannerRepository.scanUninstalledWithData(includeSystem)

            // When Shizuku is connected, also run `pm list packages -u` to expose OEM-hidden ghost packages
            val merged = if (shizukuManager.refreshStatus() == ShizukuStatus.CONNECTED) {
                val shizukuGhosts = shizukuManager.listGhostPackageNamesViaShizuku()
                val existingPkgs = pmResults.mapNotNull { it.packageName }.toSet()
                val taggedPm = pmResults.map { item ->
                    if (item.packageName != null && shizukuGhosts.contains(item.packageName)) {
                        item.copy(detectedViaShizuku = true)
                    } else {
                        item
                    }
                }
                val extraFromShizuku = shizukuGhosts
                    .filterNot { existingPkgs.contains(it) || it == getApplication<Application>().packageName }
                    .filter { includeSystem || (!it.startsWith("com.android.") && !it.startsWith("android.")) }
                    .map { pkg ->
                        RemnantItem(
                            id = "ghost:$pkg",
                            type = RemnantType.KEPT_DATA_PACKAGE,
                            displayName = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                            packageName = pkg,
                            detectedViaShizuku = true,
                            detailNote = "Detectado en registro oculto por Shizuku",
                        )
                    }
                (taggedPm + extraFromShizuku).sortedWith(
                    compareBy<RemnantItem> { it.isSystemApp }.thenBy { it.displayName.lowercase() }
                )
            } else {
                pmResults
            }

            if (showDelay) {
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed < 600L) delay(600L - elapsed)
            }
            preferencesRepository.updateLastScanTime(System.currentTimeMillis())
            _uiState.update {
                it.copy(
                    isScanning = false,
                    hasCompletedScan = true,
                    packageRemnants = merged,
                )
            }
        }
    }

    /**
     * Marks a package as awaiting verification after launching system ACTION_DELETE intent.
     */
    fun markPendingSystemUninstall(packageName: String, displayName: String) {
        pendingSystemUninstall = packageName to displayName
    }

    /**
     * Runs real Shizuku uninstall and immediately asks the user "¿Funcionó borrarlo?".
     */
    fun uninstallViaShizukuAndPrompt(packageName: String, displayName: String) {
        val cleanPkg = packageName.trim()
        if (!ShizukuManager.isValidPackageName(cleanPkg)) {
            showMessage("Nombre de paquete inválido")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUninstallingViaShizuku = true, selectedItem = null) }
            val result = shizukuManager.uninstallPackageViaShizuku(cleanPkg)
            _uiState.update {
                it.copy(
                    isUninstallingViaShizuku = false,
                    verificationPrompt = VerificationPrompt(
                        appLabel = displayName,
                        packageName = cleanPkg,
                        usedShizuku = true,
                        lastCommandOutput = result.output.ifBlank {
                            if (result.isSuccess) "Success" else "Exit code ${result.exitCode}"
                        },
                    ),
                )
            }
        }
    }

    fun dismissVerificationPrompt() {
        _uiState.update { it.copy(verificationPrompt = null) }
    }

    /**
     * User tapped "Sí, funcionó" — show clean final confirmation report screen.
     */
    fun confirmUninstallWorked() {
        val prompt = _uiState.value.verificationPrompt ?: return
        val steps = listOf(
            CleanupStepResult(
                id = "confirm_action",
                title = if (prompt.usedShizuku) "Desinstalación con Shizuku" else "Desinstalación del sistema",
                commandOrAction = "pm uninstall ${prompt.packageName}",
                status = CleanupStepStatus.SUCCESS,
                outputDetail = prompt.lastCommandOutput ?: "Confirmado por el usuario.",
            ),
            CleanupStepResult(
                id = "confirm_check",
                title = "Confirmación del usuario",
                commandOrAction = "Verificación completada",
                status = CleanupStepStatus.SUCCESS,
                outputDetail = "Confirmaste que los restos de ${prompt.appLabel} fueron eliminados.",
            ),
        )
        _uiState.update {
            it.copy(
                verificationPrompt = null,
                packageRemnants = it.packageRemnants.filterNot { rem -> rem.packageName == prompt.packageName },
                cleanupReport = CleanupReport(
                    appLabel = prompt.appLabel,
                    packageName = prompt.packageName,
                    mode = if (prompt.usedShizuku) CleanupMode.SHIZUKU_STANDARD else CleanupMode.STANDARD_CONFIRMED,
                    isRunning = false,
                    overallSuccess = true,
                    needsShizukuOrAdb = false,
                    steps = steps,
                ),
            )
        }
    }

    /**
     * User tapped "No, no sirvió" — automatically triggers intense deep cleanup and results screen!
     */
    fun confirmUninstallFailedStartIntense() {
        val prompt = _uiState.value.verificationPrompt ?: return
        _uiState.update { it.copy(verificationPrompt = null) }
        startIntenseCleanup(prompt.packageName, prompt.appLabel)
    }

    fun startIntenseCleanup(packageName: String, displayName: String) {
        val pkg = packageName.trim()
        if (!ShizukuManager.isValidPackageName(pkg)) {
            showMessage("Nombre de paquete inválido para limpieza intensa")
            return
        }

        val shizukuReady = shizukuManager.refreshStatus() == ShizukuStatus.CONNECTED
        val fallbackScript = buildString {
            appendLine("adb shell am force-stop $pkg")
            appendLine("adb shell pm clear --user 0 $pkg")
            appendLine("adb shell pm uninstall --user 0 $pkg")
            appendLine("adb shell pm uninstall $pkg")
            appendLine("adb shell rm -rf /sdcard/Android/data/$pkg /sdcard/Android/obb/$pkg /sdcard/Android/media/$pkg")
        }.trim()

        val initialSteps = listOf(
            CleanupStepResult("stop", "Detener procesos y limpiar caché", "am force-stop $pkg && pm clear --user 0 $pkg", CleanupStepStatus.PENDING),
            CleanupStepResult("user0", "Purgar paquete para el usuario actual", "pm uninstall --user 0 $pkg", CleanupStepStatus.PENDING),
            CleanupStepResult("global", "Purgar registro global del sistema", "pm uninstall $pkg", CleanupStepStatus.PENDING),
            CleanupStepResult("dirs", "Limpiar carpetas residuales externas", "rm -rf /sdcard/Android/{data,obb,media}/$pkg", CleanupStepStatus.PENDING),
            CleanupStepResult("verify", "Verificar ausencia en registros", "pm list packages -u | grep $pkg", CleanupStepStatus.PENDING),
        )

        val initialMode = if (shizukuReady) CleanupMode.INTENSE_SHIZUKU else CleanupMode.INTENSE_LOCAL

        _uiState.update {
            it.copy(
                selectedItem = null,
                cleanupReport = CleanupReport(
                    appLabel = displayName,
                    packageName = pkg,
                    mode = initialMode,
                    isRunning = true,
                    overallSuccess = false,
                    needsShizukuOrAdb = !shizukuReady,
                    steps = initialSteps,
                    fallbackAdbScript = fallbackScript,
                ),
            )
        }

        viewModelScope.launch {
            val steps = initialSteps.toMutableList()

            suspend fun updateStep(index: Int, status: CleanupStepStatus, detail: String = "") {
                steps[index] = steps[index].copy(status = status, outputDetail = detail)
                _uiState.update { state ->
                    state.copy(cleanupReport = state.cleanupReport?.copy(steps = steps.toList()))
                }
            }

            if (shizukuReady) {
                // Step 1: force-stop & clear data
                updateStep(0, CleanupStepStatus.RUNNING)
                val stopRes = shizukuManager.execCommand("am force-stop $pkg; pm clear --user 0 $pkg")
                val stopStatus = when {
                    stopRes.output.contains("Success", ignoreCase = true) -> CleanupStepStatus.SUCCESS
                    stopRes.output.contains("Unknown package", ignoreCase = true) ||
                        stopRes.output.contains("Failed", ignoreCase = true) -> CleanupStepStatus.ALREADY_CLEAN
                    stopRes.isSuccess -> CleanupStepStatus.SUCCESS
                    else -> CleanupStepStatus.FAILED
                }
                updateStep(0, stopStatus, stopRes.output.ifBlank { "Proceso detenido y datos limpiados." })
                delay(280)

                // Step 2: pm uninstall --user 0
                updateStep(1, CleanupStepStatus.RUNNING)
                val u0Res = shizukuManager.execCommand("pm uninstall --user 0 $pkg")
                val u0Status = when {
                    u0Res.output.contains("Success", ignoreCase = true) -> CleanupStepStatus.SUCCESS
                    u0Res.output.contains("not installed for 0", ignoreCase = true) ||
                        u0Res.output.contains("Unknown package", ignoreCase = true) -> CleanupStepStatus.ALREADY_CLEAN
                    u0Res.isSuccess -> CleanupStepStatus.SUCCESS
                    else -> CleanupStepStatus.FAILED
                }
                updateStep(1, u0Status, u0Res.output.ifBlank { "Completado." })
                delay(280)

                // Step 3: global pm uninstall
                updateStep(2, CleanupStepStatus.RUNNING)
                val globalRes = shizukuManager.execCommand("pm uninstall $pkg")
                val globalStatus = when {
                    globalRes.output.contains("Success", ignoreCase = true) -> CleanupStepStatus.SUCCESS
                    globalRes.output.contains("Unknown package", ignoreCase = true) ||
                        globalRes.output.contains("DELETE_FAILED_INTERNAL_ERROR", ignoreCase = true) -> {
                        if (u0Status == CleanupStepStatus.SUCCESS || u0Status == CleanupStepStatus.ALREADY_CLEAN) {
                            CleanupStepStatus.ALREADY_CLEAN
                        } else {
                            CleanupStepStatus.FAILED
                        }
                    }
                    globalRes.isSuccess -> CleanupStepStatus.SUCCESS
                    else -> CleanupStepStatus.FAILED
                }
                updateStep(2, globalStatus, globalRes.output.ifBlank { "Completado." })
                delay(280)

                // Step 4: remove residual external directories (strictly validated package name!)
                updateStep(3, CleanupStepStatus.RUNNING)
                val paths = listOf(
                    "/sdcard/Android/data/$pkg",
                    "/sdcard/Android/obb/$pkg",
                    "/sdcard/Android/media/$pkg",
                )
                val rmCmd = paths.joinToString("; ") { p ->
                    "if [ -e \"$p\" ]; then rm -rf \"$p\" && echo \"REMOVED:$p\"; fi"
                }
                val rmRes = shizukuManager.execCommand(rmCmd)
                val removedCount = rmRes.output.lineSequence().count { it.startsWith("REMOVED:") }
                val rmStatus = when {
                    removedCount > 0 -> CleanupStepStatus.SUCCESS
                    rmRes.isSuccess -> CleanupStepStatus.ALREADY_CLEAN
                    else -> CleanupStepStatus.FAILED
                }
                val rmDetail = when {
                    removedCount > 0 -> "$removedCount carpeta(s) residual(es) eliminada(s)."
                    rmRes.isSuccess -> "No había carpetas residuales en Android/data, obb o media."
                    else -> rmRes.output.ifBlank { "No se pudieron eliminar algunas carpetas." }
                }
                updateStep(3, rmStatus, rmDetail)
                delay(280)

                // Step 5: final verification against pm list packages -u
                updateStep(4, CleanupStepStatus.RUNNING)
                val checkRes = shizukuManager.execCommand("pm list packages -u | grep -x \"package:$pkg\"")
                val stillExists = checkRes.output.lineSequence().any { it.trim() == "package:$pkg" }
                val verifyStatus = if (!stillExists) CleanupStepStatus.SUCCESS else CleanupStepStatus.FAILED
                val verifyDetail = if (!stillExists) {
                    "Verificado: $pkg ya no aparece en el registro de Android."
                } else {
                    "Aún aparece registrado. Es posible que sea una app de sistema protegida o requiera reinicio."
                }
                updateStep(4, verifyStatus, verifyDetail)

                val allClear = !stillExists
                val remainingPackages = if (allClear) {
                    _uiState.value.packageRemnants.filterNot { it.packageName == pkg }
                } else {
                    _uiState.value.packageRemnants
                }
                _uiState.update { state ->
                    state.copy(
                        packageRemnants = remainingPackages,
                        cleanupReport = state.cleanupReport?.copy(
                            isRunning = false,
                            overallSuccess = allClear,
                            needsShizukuOrAdb = !allClear,
                            steps = steps.toList(),
                        ),
                    )
                }
            } else {
                // Shizuku not connected: run honest local diagnostic checks and provide exact ADB script
                updateStep(0, CleanupStepStatus.RUNNING)
                delay(250)
                updateStep(0, CleanupStepStatus.SKIPPED_NO_SHIZUKU, "Autoriza Shizuku para detener procesos y limpiar caché.")

                updateStep(1, CleanupStepStatus.RUNNING)
                delay(220)
                updateStep(1, CleanupStepStatus.SKIPPED_NO_SHIZUKU, "Requiere permisos Shizuku (ADB shell) o ejecución manual.")

                updateStep(2, CleanupStepStatus.RUNNING)
                delay(220)
                updateStep(2, CleanupStepStatus.SKIPPED_NO_SHIZUKU, "Android bloquea borrar registros fantasma sin Shizuku.")

                updateStep(3, CleanupStepStatus.RUNNING)
                delay(220)
                updateStep(3, CleanupStepStatus.SKIPPED_NO_SHIZUKU, "El acceso directo a Android/data y obb requiere Shizuku o SAF.")

                updateStep(4, CleanupStepStatus.RUNNING)
                val diag = scannerRepository.diagnosePackageQuery(pkg)
                val ghostFound = diag.any { it.verdict == com.example.data.ConflictVerdict.GHOST_KEPT_DATA }
                val installedFound = diag.any { it.verdict == com.example.data.ConflictVerdict.INSTALLED_INFO }
                val verifyDetail = when {
                    ghostFound -> "Sigue detectándose el registro de datos retenidos para $pkg."
                    installedFound -> "$pkg sigue apareciendo instalada actualmente en el dispositivo."
                    else -> "No aparece visible en PackageManager estándar. Usa Shizuku o el script ADB para confirmar."
                }
                updateStep(
                    4,
                    if (!ghostFound && !installedFound) CleanupStepStatus.ALREADY_CLEAN else CleanupStepStatus.FAILED,
                    verifyDetail,
                )

                _uiState.update { state ->
                    state.copy(
                        cleanupReport = state.cleanupReport?.copy(
                            isRunning = false,
                            overallSuccess = false,
                            needsShizukuOrAdb = true,
                            steps = steps.toList(),
                        ),
                    )
                }
            }
        }
    }

    fun dismissCleanupReport() {
        _uiState.update { it.copy(cleanupReport = null) }
    }

    fun dismissCleanupReportAndRescan() {
        _uiState.update { it.copy(cleanupReport = null) }
        runDeviceScan(showDelay = true)
    }

    fun scanSelectedFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFolderScanning = true) }
            val folderResult = scannerRepository.scanFolderForRemnants(treeUri)
            val msg = if (folderResult.items.isEmpty()) {
                getApplication<Application>().getString(
                    R.string.folder_scan_clean,
                    folderResult.folderName,
                )
            } else {
                getApplication<Application>().getString(
                    R.string.folder_scan_result,
                    folderResult.folderName,
                    folderResult.items.size,
                )
            }
            _uiState.update { state ->
                val existingIds = folderResult.items.map { it.id }.toSet()
                val merged = folderResult.items + state.folderRemnants.filterNot { existingIds.contains(it.id) }
                state.copy(
                    isFolderScanning = false,
                    lastFolderName = folderResult.folderName,
                    folderRemnants = merged,
                    selectedFilter = if (folderResult.items.isNotEmpty()) ScanFilter.FILES else state.selectedFilter,
                    snackbarMessage = msg,
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun diagnoseCurrentQuery() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDiagnosing = true) }
            val results = scannerRepository.diagnosePackageQuery(query)
            _uiState.update {
                it.copy(
                    isDiagnosing = false,
                    diagnosticResults = results,
                )
            }
        }
    }

    fun diagnoseQuickQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        diagnoseCurrentQuery()
    }

    fun diagnoseApk(apkUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDiagnosing = true) }
            val result = scannerRepository.diagnoseApkUri(apkUri)
            if (result != null) {
                _uiState.update {
                    it.copy(
                        isDiagnosing = false,
                        diagnosticResults = listOf(result),
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isDiagnosing = false,
                        snackbarMessage = getApplication<Application>().getString(R.string.conflict_apk_error),
                    )
                }
            }
        }
    }

    fun clearDiagnostics() {
        _uiState.update { it.copy(searchQuery = "", diagnosticResults = emptyList()) }
    }

    fun deleteResidualFile(item: RemnantItem) {
        val uriString = item.documentUriString ?: return
        viewModelScope.launch {
            val ok = scannerRepository.deleteResidualDocument(uriString)
            val app = getApplication<Application>()
            _uiState.update { state ->
                state.copy(
                    folderRemnants = if (ok) state.folderRemnants.filterNot { it.id == item.id } else state.folderRemnants,
                    selectedItem = if (state.selectedItem?.id == item.id) null else state.selectedItem,
                    snackbarMessage = app.getString(
                        if (ok) R.string.msg_file_deleted else R.string.msg_file_delete_error
                    ),
                )
            }
        }
    }

    fun toggleIgnore(item: RemnantItem) {
        viewModelScope.launch {
            val ignored = preferencesRepository.toggleIgnored(item.id)
            val app = getApplication<Application>()
            _uiState.update {
                it.copy(
                    selectedItem = null,
                    snackbarMessage = app.getString(
                        if (ignored) R.string.msg_item_ignored else R.string.msg_item_restored
                    ),
                )
            }
        }
    }

    fun resetIgnored() {
        viewModelScope.launch {
            preferencesRepository.resetIgnored()
            _uiState.update { it.copy(selectedFilter = ScanFilter.ALL) }
        }
    }

    fun setFilter(filter: ScanFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColorEnabled(enabled)
        }
    }

    fun setIncludeSystem(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIncludeSystemPackages(enabled)
        }
    }

    fun selectItem(item: RemnantItem) {
        _uiState.update { it.copy(selectedItem = item) }
    }

    fun dismissSelectedItem() {
        _uiState.update { it.copy(selectedItem = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
