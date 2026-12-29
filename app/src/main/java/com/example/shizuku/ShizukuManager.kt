package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    CONNECTED,
}

data class ShellCommandResult(
    val exitCode: Int,
    val output: String,
) {
    val isSuccess: Boolean get() = exitCode == 0
}

class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 7021
        private const val SERVICE_TAG = "iappcleans_shell_v1"
        private val SAFE_PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

        fun isValidPackageName(pkg: String): Boolean = SAFE_PACKAGE_REGEX.matches(pkg.trim())
    }

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _privilegedUidLabel = MutableStateFlow<String?>(null)
    val privilegedUidLabel: StateFlow<String?> = _privilegedUidLabel.asStateFlow()

    private var boundService: IShizukuShellService? = null
    private var activeConnection: ServiceConnection? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ShizukuShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shizuku_shell")
            .debuggable(false)
            .tag(SERVICE_TAG)
            .version(1)
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        boundService = null
        activeConnection = null
        _privilegedUidLabel.value = null
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    refreshStatus()
                } else {
                    _status.value = ShizukuStatus.PERMISSION_REQUIRED
                }
            }
        }

    init {
        registerListeners()
        refreshStatus()
    }

    private fun registerListeners() {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        } catch (_: Throwable) {
            // Safe when running outside real Shizuku environment (e.g., emulator or preview)
        }
    }

    fun release() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (_: Throwable) {
        }
        try {
            activeConnection?.let { conn ->
                Shizuku.unbindUserService(userServiceArgs, conn, true)
            }
        } catch (_: Throwable) {
        }
        activeConnection = null
        boundService = null
    }

    fun isShizukuAppInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun refreshStatus(): ShizukuStatus {
        val current = try {
            val binderAlive = Shizuku.pingBinder()
            when {
                !binderAlive -> {
                    if (isShizukuAppInstalled()) ShizukuStatus.NOT_RUNNING
                    else ShizukuStatus.NOT_INSTALLED
                }
                Shizuku.isPreV11() -> ShizukuStatus.NOT_RUNNING
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> {
                    val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
                    _privilegedUidLabel.value = when (uid) {
                        0 -> "Root"
                        2000 -> "ADB Shell"
                        else -> if (uid >= 0) "UID $uid" else "Activo"
                    }
                    ShizukuStatus.CONNECTED
                }
                else -> ShizukuStatus.PERMISSION_REQUIRED
            }
        } catch (_: Throwable) {
            if (isShizukuAppInstalled()) ShizukuStatus.NOT_RUNNING
            else ShizukuStatus.NOT_INSTALLED
        }
        _status.value = current
        return current
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } else {
                refreshStatus()
            }
        } catch (_: Throwable) {
            refreshStatus()
        }
    }

    fun createOpenShizukuIntent(): Intent? {
        return context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private suspend fun ensureServiceBound(): IShizukuShellService? {
        boundService?.takeIf { it.asBinder().isBinderAlive }?.let { return it }
        if (refreshStatus() != ShizukuStatus.CONNECTED) return null

        return withTimeoutOrNull(7_000L) {
            suspendCancellableCoroutine { continuation ->
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                        val stub = service?.takeIf { it.isBinderAlive }?.let {
                            IShizukuShellService.Stub.asInterface(it)
                        }
                        boundService = stub
                        activeConnection = this
                        runCatching {
                            val uid = stub?.uid ?: -1
                            if (uid == 0) _privilegedUidLabel.value = "Root"
                            else if (uid == 2000) _privilegedUidLabel.value = "ADB Shell"
                        }
                        if (continuation.isActive) {
                            continuation.resume(stub)
                        }
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        boundService = null
                        activeConnection = null
                        if (continuation.isActive) {
                            continuation.resume(null)
                        }
                    }
                }
                try {
                    Shizuku.bindUserService(userServiceArgs, connection)
                } catch (_: Throwable) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
    }

    suspend fun execCommand(command: String): ShellCommandResult = withContext(Dispatchers.IO) {
        val service = ensureServiceBound()
            ?: return@withContext ShellCommandResult(
                exitCode = -1,
                output = "No se pudo conectar al servicio de Shizuku.",
            )
        try {
            val raw = service.runCommand(command) ?: ""
            val exitLine = raw.lineSequence().firstOrNull { it.startsWith("EXIT=") }
            val exitCode = exitLine?.removePrefix("EXIT=")?.toIntOrNull() ?: 1
            val outputMarker = "\nOUTPUT="
            val markerIdx = raw.indexOf(outputMarker)
            val output = if (markerIdx >= 0) raw.substring(markerIdx + outputMarker.length) else raw
            ShellCommandResult(exitCode = exitCode, output = output.trim())
        } catch (e: Exception) {
            ShellCommandResult(
                exitCode = -1,
                output = e.message ?: "Error de comunicación con Shizuku",
            )
        }
    }

    /**
     * Returns package names found via `pm list packages -u` that are NOT in `pm list packages`.
     * Works even when OEMs hide kept-data packages from standard PackageManager queries.
     */
    suspend fun listGhostPackageNamesViaShizuku(): Set<String> = withContext(Dispatchers.IO) {
        if (refreshStatus() != ShizukuStatus.CONNECTED) return@withContext emptySet()
        val installedRes = execCommand("pm list packages")
        val allRes = execCommand("pm list packages -u")
        if (!allRes.isSuccess) return@withContext emptySet()

        val installed = installedRes.output.lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val all = allRes.output.lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        all - installed
    }

    /**
     * Safe Shizuku uninstall for a strictly validated package ID.
     */
    suspend fun uninstallPackageViaShizuku(packageName: String): ShellCommandResult {
        val clean = packageName.trim()
        if (!isValidPackageName(clean)) {
            return ShellCommandResult(exitCode = 1, output = "Nombre de paquete inválido.")
        }
        return execCommand("pm uninstall $clean")
    }
}
