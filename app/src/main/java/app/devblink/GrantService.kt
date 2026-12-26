package app.devblink

import android.Manifest
import android.util.Log
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's process with adb's privileges, not in DevBlink's.
 * It can do one thing: give DevBlink the permission it needs.
 */
class GrantService : IGrantService.Stub() {
    override fun grant(): Boolean = try {
        val process = ProcessBuilder(
            "pm", "grant", BuildConfig.APPLICATION_ID, Manifest.permission.WRITE_SECURE_SETTINGS,
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        val succeeded = process.waitFor() == 0
        if (!succeeded) Log.w("DevBlink", "pm grant failed: $output")
        succeeded
    } catch (e: java.io.IOException) {
        Log.w("DevBlink", "Can't run pm grant", e)
        false
    }

    override fun destroy() = exitProcess(0)
}
