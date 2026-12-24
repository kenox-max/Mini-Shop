package com.example.core.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R

/**
 * Posts a single deduplicated Android system notification when a newer Fen Shop
 * release is published (so users are notified even when the app is closed).
 */
object AppUpdateNotifier {
    private const val CHANNEL_ID = "fenshop_updates"
    private const val NOTIFICATION_ID = 4102
    private const val PREFS_NAME = "fenshop_app_updates"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version_code"
    private const val KEY_NOTIFICATION_PROMPTED = "notification_permission_prompted"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun shouldRequestPermissionOnce(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (hasNotificationPermission(context)) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_NOTIFICATION_PROMPTED, false)
    }

    fun markPermissionPrompted(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIFICATION_PROMPTED, true)
            .apply()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.app_update_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.app_update_notification_channel_desc)
        }
        nm.createNotificationChannel(channel)
    }

    fun notifyIfNewer(context: Context, release: AvailableAppRelease) {
        val appContext = context.applicationContext
        if (!AppUpdatePolicy.isNewerRelease(BuildConfig.VERSION_CODE, release.versionCode)) return
        if (!hasNotificationPermission(appContext)) return

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastNotified = prefs.getLong(KEY_LAST_NOTIFIED_VERSION, 0L)
        if (lastNotified >= release.versionCode) return

        ensureChannel(appContext)
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_FROM_UPDATE_NOTIFICATION, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = release.releaseNotes.lineSequence().firstOrNull { it.isNotBlank() }?.take(140)
            ?: appContext.getString(R.string.app_update_notification_body)

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(appContext.getString(R.string.app_update_notification_title, release.displayVersion))
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
            prefs.edit().putLong(KEY_LAST_NOTIFIED_VERSION, release.versionCode).apply()
        }
    }

    const val EXTRA_FROM_UPDATE_NOTIFICATION = "extra_from_update_notification"
}
