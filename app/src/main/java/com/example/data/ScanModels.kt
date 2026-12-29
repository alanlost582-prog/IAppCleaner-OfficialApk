package com.example.data

import androidx.compose.runtime.Immutable

enum class RemnantType {
    KEPT_DATA_PACKAGE,
    LEFTOVER_APK,
    ORPHAN_FOLDER,
}

enum class ScanFilter {
    ALL,
    KEPT_DATA,
    FILES,
    IGNORED,
}

@Immutable
data class RemnantItem(
    val id: String,
    val type: RemnantType,
    val displayName: String,
    val packageName: String?,
    val versionLabel: String? = null,
    val isSystemApp: Boolean = false,
    val sizeBytes: Long? = null,
    val documentUriString: String? = null,
    val lastModifiedMs: Long? = null,
    val signatureShort: String? = null,
    val detailNote: String? = null,
) {
    val adbUninstallCommand: String?
        get() = packageName?.takeIf { it.isNotBlank() }?.let { "adb shell pm uninstall $it" }

    val adbUserUninstallCommand: String?
        get() = packageName?.takeIf { it.isNotBlank() }?.let { "adb shell pm uninstall --user 0 $it" }
}

data class FolderScanResult(
    val folderName: String,
    val items: List<RemnantItem>,
    val scannedCount: Int,
)

enum class ConflictVerdict {
    GHOST_KEPT_DATA,
    SIGNATURE_MISMATCH,
    VERSION_DOWNGRADE,
    INSTALLED_SAME_SIGNATURE,
    INSTALLED_INFO,
    CLEAN,
}

@Immutable
data class DiagnosticResult(
    val id: String,
    val title: String,
    val packageName: String?,
    val verdict: ConflictVerdict,
    val headline: String,
    val explanation: String,
    val installedVersion: String? = null,
    val candidateVersion: String? = null,
    val installedSignatureShort: String? = null,
    val candidateSignatureShort: String? = null,
    val adbCommand: String? = null,
    val canOpenSystemActions: Boolean = false,
)

@Immutable
data class UserPreferences(
    val dynamicColorEnabled: Boolean = true,
    val includeSystemPackages: Boolean = false,
    val ignoredIds: Set<String> = emptySet(),
    val lastScanTimeMs: Long = 0L,
)
