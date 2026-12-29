package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.DiagnosticResult
import com.example.data.PackageScannerRepository
import com.example.data.PreferencesRepository
import com.example.data.RemnantItem
import com.example.data.RemnantType
import com.example.data.ScanFilter
import com.example.data.UserPreferences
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
    val hasCompletedScan: Boolean = false,
    val packageRemnants: List<RemnantItem> = emptyList(),
    val folderRemnants: List<RemnantItem> = emptyList(),
    val lastFolderName: String? = null,
    val selectedFilter: ScanFilter = ScanFilter.ALL,
    val selectedItem: RemnantItem? = null,
    val searchQuery: String = "",
    val diagnosticResults: List<DiagnosticResult> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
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
    private val preferencesRepository = PreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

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
        // Perform a real initial scan right away
        runDeviceScan(showDelay = false)
    }

    fun runDeviceScan(showDelay: Boolean = true) {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val startTime = System.currentTimeMillis()
            val includeSystem = _uiState.value.preferences.includeSystemPackages
            val results = scannerRepository.scanUninstalledWithData(includeSystem)
            if (showDelay) {
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed < 650L) delay(650L - elapsed)
            }
            val now = System.currentTimeMillis()
            preferencesRepository.updateLastScanTime(now)
            _uiState.update {
                it.copy(
                    isScanning = false,
                    hasCompletedScan = true,
                    packageRemnants = results,
                )
            }
        }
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
