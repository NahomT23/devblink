package app.devblink

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, READY }
enum class GrantResult { GRANTED, DENIED, NO_ANSWER, FAILED }

private const val ASK_TIMEOUT_MS = 60_000L
private const val HELPER_TIMEOUT_MS = 15_000L

/** Gets WRITE_SECURE_SETTINGS through the Shizuku app, so no computer is needed. */
class ShizukuSetup(private val context: Context) {

    fun state(): ShizukuState = when {
        Shizuku.pingBinder() -> ShizukuState.READY
        launchIntent() != null -> ShizukuState.NOT_RUNNING
        else -> ShizukuState.NOT_INSTALLED
    }

    /** Opens Shizuku, or its download page if it isn't installed. */
    fun openIntent(): Intent =
        launchIntent() ?: Intent(Intent.ACTION_VIEW, "https://shizuku.rikka.app/download/".toUri())

    private fun launchIntent() = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")

    suspend fun grant(): GrantResult = try {
        if (Shizuku.isPreV11()) {
            GrantResult.FAILED
        } else {
            when (askUser()) {
                true -> runHelper()
                false -> GrantResult.DENIED
                null -> GrantResult.NO_ANSWER
            }
        }
    } catch (e: IllegalStateException) { // Shizuku stopped partway through.
        Log.w("DevBlink", "Shizuku is not available", e)
        GrantResult.FAILED
    } catch (e: RemoteException) {
        Log.w("DevBlink", "Shizuku call failed", e)
        GrantResult.FAILED
    }

    /** Null means Shizuku didn't answer in time. */
    private suspend fun askUser(): Boolean? {
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        if (Shizuku.shouldShowRequestPermissionRationale()) return false // "Don't ask again" was chosen.

        val answer = CompletableDeferred<Boolean>()
        val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
            answer.complete(result == PackageManager.PERMISSION_GRANTED)
        }
        Shizuku.addRequestPermissionResultListener(listener)
        try {
            Shizuku.requestPermission(0)
            return withTimeoutOrNull(ASK_TIMEOUT_MS) { answer.await() }
        } finally {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    private suspend fun runHelper(): GrantResult {
        val args = Shizuku.UserServiceArgs(ComponentName(context, GrantService::class.java))
            .daemon(false)
            .processNameSuffix("grant")
            .tag("grant")
            .version(BuildConfig.VERSION_CODE)
        val binder = CompletableDeferred<IBinder>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                binder.complete(service)
            }
            override fun onServiceDisconnected(name: ComponentName) = Unit
        }
        Shizuku.bindUserService(args, connection)
        try {
            val helper = withTimeoutOrNull(HELPER_TIMEOUT_MS) { binder.await() } ?: return GrantResult.NO_ANSWER
            // This call can't be interrupted, so it gets its own scope that we can stop waiting for.
            val granted = CoroutineScope(Dispatchers.IO).async { IGrantService.Stub.asInterface(helper).grant() }
            return when (withTimeoutOrNull(HELPER_TIMEOUT_MS) { granted.await() }) {
                true -> GrantResult.GRANTED
                false -> GrantResult.FAILED
                null -> GrantResult.NO_ANSWER
            }
        } finally {
            // Also stops the helper process.
            if (Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true)
        }
    }
}
