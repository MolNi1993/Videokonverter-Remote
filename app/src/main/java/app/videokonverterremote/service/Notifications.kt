package app.videokonverterremote.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.videokonverterremote.MainActivity
import app.videokonverterremote.R

@SuppressLint("MissingPermission") // geprüft in allowed()
object Notifications {
    const val PROGRESS = 1
    private const val DONE = 2
    private const val CH_PROGRESS = "progress"
    private const val CH_DONE = "done"

    fun createChannels(c: Context) {
        c.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            NotificationChannel(CH_PROGRESS, c.getString(R.string.channel_progress), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_DONE, c.getString(R.string.channel_done), NotificationManager.IMPORTANCE_DEFAULT),
        ))
    }

    private fun open(c: Context, tab: String): PendingIntent = PendingIntent.getActivity(
        c, tab.hashCode(), Intent(c, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** [progress] 0…1, negativ = unbestimmt */
    fun progress(c: Context, title: String, text: String, progress: Float): Notification =
        NotificationCompat.Builder(c, CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_status)
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(1000, (progress * 1000).toInt().coerceIn(0, 1000), progress < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open(c, "queue"))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun update(c: Context, n: Notification) { if (allowed(c)) NotificationManagerCompat.from(c).notify(PROGRESS, n) }

    fun finished(c: Context, title: String, text: String, tab: String) {
        if (!allowed(c)) return
        NotificationManagerCompat.from(c).notify(DONE, NotificationCompat.Builder(c, CH_DONE)
            .setSmallIcon(R.drawable.ic_status)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open(c, tab))
            .build())
    }

    fun clearFinished(c: Context) = NotificationManagerCompat.from(c).cancel(DONE)

    fun allowed(c: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}
