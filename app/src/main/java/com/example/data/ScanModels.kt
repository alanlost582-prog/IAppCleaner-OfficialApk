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
    val detectedViaShizuku: Boolean = false,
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
    val dynamicColorEnabled: Boolean = false,
    val includeSystemPackages: Boolean = false,
    val ignoredIds: Set<String> = emptySet(),
    val lastScanTimeMs: Long = 0L,
)

enum class CleanupStepStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    ALREADY_CLEAN,
    SKIPPED_NO_SHIZUKU,
    FAILED,
}

@Immutable
data class CleanupStepResult(
    val id: String,
    val title: String,
    val commandOrAction: String,
    val status: CleanupStepStatus,
    val outputDetail: String = "",
)

enum class CleanupMode {
    STANDARD_CONFIRMED,
    SHIZUKU_STANDARD,
    INTENSE_SHIZUKU,
    INTENSE_LOCAL,
}

@Immutable
data class CleanupReport(
    val appLabel: String,
    val packageName: String,
    val mode: CleanupMode,
    val isRunning: Boolean,
    val overallSuccess: Boolean,
    val needsShizukuOrAdb: Boolean,
    val steps: List<CleanupStepResult>,
    val fallbackAdbScript: String? = null,
) {
    val completedCount: Int
        get() = steps.count { it.status == CleanupStepStatus.SUCCESS }

    val cleanAlreadyCount: Int
        get() = steps.count { it.status == CleanupStepStatus.ALREADY_CLEAN }

    val pendingOrFailedCount: Int
        get() = steps.count {
            it.status == CleanupStepStatus.FAILED || it.status == CleanupStepStatus.SKIPPED_NO_SHIZUKU
        }

    val progressFraction: Float
        get() {
            if (steps.isEmpty()) return 0f
            val finished = steps.count {
                it.status != CleanupStepStatus.PENDING && it.status != CleanupStepStatus.RUNNING
            }
            return finished.toFloat() / steps.size.toFloat()
        }
}

@Immutable
data class VerificationPrompt(
    val appLabel: String,
    val packageName: String,
    val usedShizuku: Boolean,
    val lastCommandOutput: String? = null,
)
