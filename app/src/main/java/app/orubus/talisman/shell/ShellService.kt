package app.orubus.talisman.shell

import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Runs inside the Shizuku server process (shell UID). One command at a time,
 * output returned as text.
 */
class ShellService : IShellService.Stub() {

    override fun exec(command: String): String = try {
        val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
        val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
        process.waitFor()
        (out + err).trim().ifEmpty { "ok" }
    } catch (e: Exception) {
        "error: ${e.message}"
    }

    override fun exit() {
        System.exit(0)
    }
}
