package com.example.shizuku

import android.content.Context
import android.os.Parcel
import android.os.Process
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Executed by Shizuku inside an isolated privileged process (ADB shell UID 2000 or Root UID 0).
 */
class ShizukuShellService() : IShizukuShellService.Stub() {

    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context?) : this()

    override fun runCommand(command: String?): String {
        val cmd = command?.trim().orEmpty()
        if (cmd.isEmpty()) return "EXIT=1\nOUTPUT="

        return try {
            val process = ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start()

            val outputBuilder = StringBuilder()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (outputBuilder.isNotEmpty()) outputBuilder.append('\n')
                    outputBuilder.append(line)
                }
            }
            val exitCode = process.waitFor()
            "EXIT=$exitCode\nOUTPUT=$outputBuilder"
        } catch (e: Exception) {
            "EXIT=1\nOUTPUT=${e.message ?: "Error al ejecutar comando"}"
        }
    }

    override fun getUid(): Int = Process.myUid()

    override fun destroy() {
        exitProcess(0)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        // Internal Shizuku UserService destroy transaction code
        if (code == 16777114) {
            destroy()
            return true
        }
        return super.onTransact(code, data, reply, flags)
    }
}
