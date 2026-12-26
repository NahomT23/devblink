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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, READY }
enum class GrantResult { GRANTED, DENIED, FAILED }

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
        when {
            Shizuku.isPreV11() -> GrantResult.FAILED
            !askUser() -> GrantResult.DENIED
            runHelper() -> GrantResult.GRANTED
            else -> GrantResult.FAILED
        }
    } catch (e: IllegalStateException) { // Shizuku stopped partway through.
        Log.w("DevBlink", "Shizuku is not available", e)
        GrantResult.FAILED
    } catch (e: RemoteException) {
        Log.w("DevBlink", "Shizuku call failed", e)
        GrantResult.FAILED
    }

    private suspend fun askUser(): Boolean {
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        if (Shizuku.shouldShowRequestPermissionRationale()) return false // "Don't ask again" was chosen.

        val answer = CompletableDeferred<Boolean>()
        val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
            answer.complete(result == PackageManager.PERMISSION_GRANTED)
        }
        Shizuku.addRequestPermissionResultListener(listener)
        try {
            Shizuku.requestPermission(0)
            return answer.await()
        } finally {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    private suspend fun runHelper(): Boolean {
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
            val helper = withTimeoutOrNull(15_000) { binder.await() } ?: return false
            return withContext(Dispatchers.IO) { IGrantService.Stub.asInterface(helper).grant() }
        } finally {
            // Also stops the helper process.
            if (Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true)
        }
    }
}
