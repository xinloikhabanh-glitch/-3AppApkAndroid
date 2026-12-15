package com.touchopt.app

import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Runs in the process Shizuku starts with adb-shell-level privilege.
 * Everything here executes AS that shell user, not as our app's own
 * sandboxed UID — that's the whole point of going through Shizuku
 * instead of Runtime.exec() in MainActivity (which would only have
 * our app's own, much more restricted permissions).
 *
 * Shizuku instantiates this class by reflection (no-arg constructor
 * required) once the user approves the permission dialog.
 */
class UserService : IUserService.Stub() {

    override fun execCommand(command: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()

            val output = BufferedReader(InputStreamReader(process.inputStream))
                .readLines()
                .joinToString("\n")

            val exitCode = process.waitFor()
            if (exitCode == 0) output.ifBlank { "OK" } else "ERR($exitCode): $output"
        } catch (e: Exception) {
            "EXCEPTION: ${e.message}"
        }
    }

    override fun destroy() {
        // Shizuku calls this when the service should shut itself down.
        android.os.Process.killProcess(android.os.Process.myPid())
    }
}
