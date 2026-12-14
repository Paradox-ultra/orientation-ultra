package com.paradox.orientationultra.platform.notifications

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
import androidx.core.content.ContextCompat
import com.paradox.orientationultra.R
import com.paradox.orientationultra.domain.model.ControlStatus
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.service.OrientationService
import com.paradox.orientationultra.ui.MainActivity
import com.paradox.orientationultra.ui.ModeCopy

object NotificationController {
    const val CHANNEL_ID = "orientation_control"
    const val NOTIFICATION_ID = 1801

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun build(context: Context, status: ControlStatus, settings: UserSettings?): Notification {
        val title = ModeCopy.notificationTitle(status)
        val text = buildString {
            append(ModeCopy.resultShort(status.result))
            if (settings?.automationEnabled == true) append(" · Per-app rules on")
        }
        val locked = settings?.isLocked == true
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_rotate)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Flip 180°", serviceAction(context, OrientationService.ACTION_FLIP, 1))
            .addAction(0, if (locked) "Unlock" else "Lock", serviceAction(context, OrientationService.ACTION_TOGGLE_LOCK, 2))
            .addAction(0, "Stop", serviceAction(context, OrientationService.ACTION_STOP, 3))
            .build()
    }

    @SuppressLint("MissingPermission") // Checked right below.
    fun notify(context: Context, notification: Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun serviceAction(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context, requestCode,
            Intent(context, OrientationService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
