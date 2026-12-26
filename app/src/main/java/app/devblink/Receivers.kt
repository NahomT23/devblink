package app.devblink

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** "Restore now" in the notification, and the backup alarm. */
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.devBlink.restore()
    }
}

/** A restart or app update ends the timer, so restore straight away. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            context.devBlink.restore()
        }
    }
}
