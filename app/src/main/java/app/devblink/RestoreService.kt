package app.devblink

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/** Keeps DevBlink alive, with a countdown notification, until it's time to restore. */
class RestoreService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = devBlink.controller
        val session = controller.session
        val remaining = session?.let(controller::remaining) ?: 0

        // Android requires this call even if the session has already ended.
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification(remaining), type)
        running = this

        handler.removeCallbacksAndMessages(null)
        if (session == null) stopSelf() else handler.postDelayed({ devBlink.restore() }, remaining)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        running = null
        super.onDestroy()
    }

    private fun notification(remaining: Long): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("timer", "Restore timer", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, "timer")
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("Developer mode is hidden")
            .setContentText("It comes back when the timer ends")
            .setWhen(System.currentTimeMillis() + remaining)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Restore now", devBlink.restoreIntent())
            .build()
    }

    companion object {
        private var running: RestoreService? = null

        // A service that was requested but hasn't started yet stops itself in onStartCommand.
        // Calling stopService in that gap would crash the app.
        fun stopIfRunning() {
            running?.stopSelf()
        }
    }
}
