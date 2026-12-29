package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class PackageScannerRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    companion object {
        private const val FLAG_INSTALLED_COMPAT = 0x00800000
        private const val MAX_FOLDER_CHILDREN = 400
        private val PACKAGE_NAME_REGEX =
            Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*){2,}$")
        private val INSTALLER_EXTENSIONS = listOf(".apk", ".apks", ".xapk", ".apkm")
    }

    suspend fun scanUninstalledWithData(includeSystem: Boolean): List<RemnantItem> =
        withContext(Dispatchers.IO) {
            val installedNow = getInstalledPackagesCompat(includeUninstalled = false)
                .map { it.packageName }
                .toSet()

            val allWithUninstalled = getInstalledPackagesCompat(includeUninstalled = true)

            allWithUninstalled.mapNotNull { pkgInfo ->
                val appInfo = pkgInfo.applicationInfo
                val isMarkedInstalled = if (appInfo != null) {
                    (appInfo.flags and FLAG_INSTALLED_COMPAT) != 0
                } else {
                    false
                }

                val isGhostPackage = !isMarkedInstalled || !installedNow.contains(pkgInfo.packageName)
                if (!isGhostPackage) return@mapNotNull null

                // Skip our own app safely
                if (pkgInfo.packageName == context.packageName) return@mapNotNull null

                val isSystem = appInfo != null &&
                    ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
                if (isSystem && !includeSystem) return@mapNotNull null

                val label = resolveLabel(appInfo, pkgInfo.packageName)
                val sigShort = extractSignatureDigestShort(pkgInfo)

                RemnantItem(
                    id = "ghost:${pkgInfo.packageName}",
                    type = RemnantType.KEPT_DATA_PACKAGE,
                    displayName = label,
                    packageName = pkgInfo.packageName,
                    versionLabel = formatVersion(pkgInfo),
                    isSystemApp = isSystem,
                    lastModifiedMs = pkgInfo.lastUpdateTime.takeIf { it > 0L },
                    signatureShort = sigShort,
                )
            }.sortedWith(
                compareBy<RemnantItem> { it.isSystemApp }
                    .thenBy { it.displayName.lowercase(Locale.getDefault()) }
            )
        }

    suspend fun scanFolderForRemnants(treeUri: Uri): FolderScanResult =
        withContext(Dispatchers.IO) {
            val folderName = queryDisplayName(treeUri) ?: treeUri.lastPathSegment ?: "Carpeta"
            val knownInstalled = getInstalledPackagesCompat(includeUninstalled = false)
                .map { it.packageName }
                .toSet()

            val treeDocId = try {
                DocumentsContract.getTreeDocumentId(treeUri)
            } catch (_: IllegalArgumentException) {
                return@withContext FolderScanResult(folderName, emptyList(), 0)
            }

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )

            val findings = mutableListOf<RemnantItem>()
            var scannedCount = 0

            try {
                context.contentResolver.query(childrenUri, projection, null, null, null)
                    ?.use { cursor ->
                        val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                        val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                        while (cursor.moveToNext() && scannedCount < MAX_FOLDER_CHILDREN) {
                            scannedCount++
                            val docId = cursor.getString(idIdx) ?: continue
                            val name = cursor.getString(nameIdx) ?: continue
                            val mime = cursor.getString(mimeIdx) ?: ""
                            val size = if (!cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else null
                            val modified = if (!cursor.isNull(modIdx)) cursor.getLong(modIdx) else null
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                            val lowerName = name.lowercase(Locale.getDefault())
                            val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                            val isInstaller = !isDir && INSTALLER_EXTENSIONS.any { lowerName.endsWith(it) }

                            if (isInstaller) {
                                findings.add(
                                    RemnantItem(
                                        id = "file:$docUri",
                                        type = RemnantType.LEFTOVER_APK,
                                        displayName = name,
                                        packageName = null,
                                        sizeBytes = size,
                                        documentUriString = docUri.toString(),
                                        lastModifiedMs = modified,
                                        detailNote = "En $folderName",
                                    )
                                )
                            } else if (isDir && PACKAGE_NAME_REGEX.matches(name) && !knownInstalled.contains(name)) {
                                findings.add(
                                    RemnantItem(
                                        id = "folder:$docUri",
                                        type = RemnantType.ORPHAN_FOLDER,
                                        displayName = name,
                                        packageName = name,
                                        documentUriString = docUri.toString(),
                                        lastModifiedMs = modified,
                                        detailNote = "Carpeta residual en $folderName",
                                    )
                                )
                            }
                        }
                    }
            } catch (_: SecurityException) {
                return@withContext FolderScanResult(folderName, emptyList(), 0)
            } catch (_: IllegalArgumentException) {
                return@withContext FolderScanResult(folderName, emptyList(), 0)
            }

            FolderScanResult(
                folderName = folderName,
                items = findings.sortedBy { it.type.ordinal },
                scannedCount = scannedCount,
            )
        }

    suspend fun deleteResidualDocument(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun diagnosePackageQuery(rawQuery: String): List<DiagnosticResult> =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.isEmpty()) return@withContext emptyList()
            val queryLower = query.lowercase(Locale.getDefault())

            val installedNow = getInstalledPackagesCompat(includeUninstalled = false)
                .map { it.packageName }
                .toSet()

            val candidates = linkedMapOf<String, PackageInfo>()

            // Direct exact lookup first
            getPackageInfoCompat(query, includeUninstalled = true)?.let {
                candidates[it.packageName] = it
            }

            // Full scan search by label or package ID substring
            getInstalledPackagesCompat(includeUninstalled = true).forEach { pkgInfo ->
                val pkgLower = pkgInfo.packageName.lowercase(Locale.getDefault())
                val label = resolveLabel(pkgInfo.applicationInfo, pkgInfo.packageName)
                val labelLower = label.lowercase(Locale.getDefault())
                if (pkgLower.contains(queryLower) || labelLower.contains(queryLower)) {
                    candidates.putIfAbsent(pkgInfo.packageName, pkgInfo)
                }
            }

            if (candidates.isEmpty()) {
                val adbCheck = if (query.contains(".")) {
                    "adb shell pm uninstall $query"
                } else {
                    "adb shell pm list packages -u | grep -i $queryLower"
                }
                return@withContext listOf(
                    DiagnosticResult(
                        id = "clean:$queryLower",
                        title = query,
                        packageName = query.takeIf { PACKAGE_NAME_REGEX.matches(it) },
                        verdict = ConflictVerdict.CLEAN,
                        headline = "Sin registros visibles en el sistema",
                        explanation = "Android no reporta una app instalada ni datos retenidos visibles para \"$query\". Si aún te da error al instalar desde Play Store, es posible que el fabricante oculte el paquete fantasma: compruébalo por ADB.",
                        adbCommand = adbCheck,
                        canOpenSystemActions = PACKAGE_NAME_REGEX.matches(query),
                    )
                )
            }

            candidates.values.take(15).map { pkgInfo ->
                val appInfo = pkgInfo.applicationInfo
                val isMarkedInstalled = appInfo != null &&
                    (appInfo.flags and FLAG_INSTALLED_COMPAT) != 0
                val isGhost = !isMarkedInstalled || !installedNow.contains(pkgInfo.packageName)
                val label = resolveLabel(appInfo, pkgInfo.packageName)
                val version = formatVersion(pkgInfo)
                val sigShort = extractSignatureDigestShort(pkgInfo)

                if (isGhost) {
                    DiagnosticResult(
                        id = "diag_ghost:${pkgInfo.packageName}",
                        title = label,
                        packageName = pkgInfo.packageName,
                        verdict = ConflictVerdict.GHOST_KEPT_DATA,
                        headline = "Conflicto crítico: datos retenidos detectados",
                        explanation = "Este paquete fue desinstalado conservando sus datos. Su registro y firma siguen en Android y bloquean la instalación de una nueva versión desde Play Store o APK.",
                        installedVersion = version,
                        installedSignatureShort = sigShort,
                        adbCommand = "adb shell pm uninstall ${pkgInfo.packageName}",
                        canOpenSystemActions = true,
                    )
                } else {
                    DiagnosticResult(
                        id = "diag_installed:${pkgInfo.packageName}",
                        title = label,
                        packageName = pkgInfo.packageName,
                        verdict = ConflictVerdict.INSTALLED_INFO,
                        headline = "Instalada actualmente",
                        explanation = "Si intentas instalar un APK de otra fuente (o una versión anterior) sobre esta app, Android bloqueará la instalación por firma digital distinta o versión inferior.",
                        installedVersion = version,
                        installedSignatureShort = sigShort,
                        adbCommand = "adb shell pm uninstall ${pkgInfo.packageName}",
                        canOpenSystemActions = true,
                    )
                }
            }.sortedBy { it.verdict.ordinal }
        }

    suspend fun diagnoseApkUri(apkUri: Uri): DiagnosticResult? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(apkUri) ?: "archivo.apk"
        val tempFile = File(context.cacheDir, "inspect_${System.currentTimeMillis()}.apk")

        try {
            val input = context.contentResolver.openInputStream(apkUri) ?: return@withContext null
            input.use { src ->
                tempFile.outputStream().use { dst ->
                    src.copyTo(dst)
                }
            }

            val apkInfo = getArchiveInfoCompat(tempFile.absolutePath) ?: return@withContext null
            val pkgName = apkInfo.packageName
            val apkVersion = formatVersion(apkInfo)
            val apkVersionCode = getVersionCodeCompat(apkInfo)
            val apkSig = extractSignatureDigestShort(apkInfo)

            val existing = getPackageInfoCompat(pkgName, includeUninstalled = true)
            if (existing == null) {
                return@withContext DiagnosticResult(
                    id = "apk_clean:$pkgName",
                    title = displayName,
                    packageName = pkgName,
                    verdict = ConflictVerdict.CLEAN,
                    headline = "Sin conflictos detectados en el dispositivo",
                    explanation = "El paquete $pkgName no tiene ninguna versión ni datos retenidos visibles registrados actualmente en el teléfono.",
                    candidateVersion = apkVersion,
                    candidateSignatureShort = apkSig,
                    adbCommand = "adb shell pm uninstall $pkgName",
                    canOpenSystemActions = false,
                )
            }

            val appInfo = existing.applicationInfo
            val isMarkedInstalled = appInfo != null && (appInfo.flags and FLAG_INSTALLED_COMPAT) != 0
            val existingVersion = formatVersion(existing)
            val existingVersionCode = getVersionCodeCompat(existing)
            val existingSig = extractSignatureDigestShort(existing)
            val label = resolveLabel(appInfo, pkgName)

            when {
                !isMarkedInstalled -> DiagnosticResult(
                    id = "apk_ghost:$pkgName",
                    title = "$label ($displayName)",
                    packageName = pkgName,
                    verdict = ConflictVerdict.GHOST_KEPT_DATA,
                    headline = "Conflicto crítico: datos retenidos detectados",
                    explanation = "Hay datos guardados de una desinstalación previa de $label. Elimina primero esos restos para poder instalar este APK sin error.",
                    installedVersion = existingVersion,
                    candidateVersion = apkVersion,
                    installedSignatureShort = existingSig,
                    candidateSignatureShort = apkSig,
                    adbCommand = "adb shell pm uninstall $pkgName",
                    canOpenSystemActions = true,
                )

                existingSig != null && apkSig != null && existingSig != apkSig -> DiagnosticResult(
                    id = "apk_sig:$pkgName",
                    title = "$label ($displayName)",
                    packageName = pkgName,
                    verdict = ConflictVerdict.SIGNATURE_MISMATCH,
                    headline = "Conflicto de firma digital",
                    explanation = "El APK seleccionado está firmado con un certificado distinto al de la versión instalada ($existingSig vs $apkSig). Debes desinstalar la versión actual antes de instalar este archivo.",
                    installedVersion = existingVersion,
                    candidateVersion = apkVersion,
                    installedSignatureShort = existingSig,
                    candidateSignatureShort = apkSig,
                    adbCommand = "adb shell pm uninstall $pkgName",
                    canOpenSystemActions = true,
                )

                apkVersionCode < existingVersionCode -> DiagnosticResult(
                    id = "apk_down:$pkgName",
                    title = "$label ($displayName)",
                    packageName = pkgName,
                    verdict = ConflictVerdict.VERSION_DOWNGRADE,
                    headline = "Conflicto de versión inferior",
                    explanation = "Este APK (código $apkVersionCode) es más antiguo que la versión instalada (código $existingVersionCode). Android impide bajar de versión sin desinstalar antes.",
                    installedVersion = existingVersion,
                    candidateVersion = apkVersion,
                    installedSignatureShort = existingSig,
                    candidateSignatureShort = apkSig,
                    adbCommand = "adb shell pm uninstall $pkgName",
                    canOpenSystemActions = true,
                )

                else -> DiagnosticResult(
                    id = "apk_ok:$pkgName",
                    title = "$label ($displayName)",
                    packageName = pkgName,
                    verdict = ConflictVerdict.INSTALLED_SAME_SIGNATURE,
                    headline = "Compatible con la firma instalada",
                    explanation = "La firma digital coincide y la versión es igual o superior. Si sigue fallando al instalar, comprueba si hay espacio disponible o si se trata de un paquete dividido (APKS/XAPK).",
                    installedVersion = existingVersion,
                    candidateVersion = apkVersion,
                    installedSignatureShort = existingSig,
                    candidateSignatureShort = apkSig,
                    adbCommand = "adb shell pm uninstall $pkgName",
                    canOpenSystemActions = true,
                )
            }
        } catch (_: Exception) {
            null
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    fun loadAppIconDrawable(packageName: String): android.graphics.drawable.Drawable? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            }
            pm.getApplicationIcon(info)
        } catch (_: Exception) {
            null
        }
    }

    fun createUninstallIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAppDetailsIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun getInstalledPackagesCompat(includeUninstalled: Boolean): List<PackageInfo> {
        val baseFlags = if (includeUninstalled) PackageManager.MATCH_UNINSTALLED_PACKAGES else 0
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val combinedFlags = baseFlags or sigFlag
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(combinedFlags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(combinedFlags)
            }
        } catch (_: Exception) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(baseFlags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledPackages(baseFlags)
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun getPackageInfoCompat(packageName: String, includeUninstalled: Boolean): PackageInfo? {
        val baseFlags = if (includeUninstalled) PackageManager.MATCH_UNINSTALLED_PACKAGES else 0
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val combinedFlags = baseFlags or sigFlag
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(combinedFlags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, combinedFlags)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getArchiveInfoCompat(path: String): PackageInfo? {
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(sigFlag.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(path, sigFlag)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveLabel(appInfo: ApplicationInfo?, fallbackPackage: String): String {
        if (appInfo == null) return fallbackPackage
        return try {
            val raw = pm.getApplicationLabel(appInfo).toString().trim()
            if (raw.isNotEmpty()) raw else fallbackPackage
        } catch (_: Exception) {
            fallbackPackage
        }
    }

    private fun formatVersion(pkgInfo: PackageInfo): String {
        val name = pkgInfo.versionName ?: "—"
        val code = getVersionCodeCompat(pkgInfo)
        return "$name ($code)"
    }

    private fun getVersionCodeCompat(pkgInfo: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
    }

    private fun extractSignatureDigestShort(pkgInfo: PackageInfo): String? {
        return try {
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo ?: return null
                val signatures = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signatures?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return null
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.take(4).joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
                ?: uri.lastPathSegment?.substringAfterLast(':')
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast(':')
        }
    }
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.getDefault(), "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.getDefault(), "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatTimestamp(timestampMs: Long?): String {
    if (timestampMs == null || timestampMs <= 0L) return "—"
    return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
        .format(Date(timestampMs))
}
