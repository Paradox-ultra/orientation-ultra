package com.paradox.orientationultra.service

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.paradox.orientationultra.appContainer
import com.paradox.orientationultra.domain.ForegroundTracker
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.platform.notifications.NotificationController
import com.paradox.orientationultra.platform.usageaccess.UsageForegroundSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service (type specialUse) that keeps the process alive while the user has a lock,
 * a fixed default or per-app rules switched on. It owns the status notification and, only when
 * rules are on and the screen is on, polls UsageStatsManager once per second for app switches.
 */
class OrientationService : LifecycleService() {
    private val container by lazy { applicationContext.appContainer }
    private val source by lazy { UsageForegroundSource(this) }
    private val tracker = ForegroundTracker(ignored = setOf("com.android.systemui"))
    private val screenOn = MutableStateFlow(true)
    private var latestSettings: UserSettings? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> screenOn.value = true
                Intent.ACTION_SCREEN_OFF -> screenOn.value = false
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!goForeground(currentNotification())) return
        running = true
        container.diagnostics.serviceRunning.value = true
        container.diagnostics.log("Background control started")
        screenOn.value = getSystemService(PowerManager::class.java)?.isInteractive != false
        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        lifecycleScope.launch {
            combine(container.orientationManager.status, container.settings.settings) { st, s -> st to s }
                .collect { (status, s) ->
                    latestSettings = s
                    NotificationController.notify(this@OrientationService, NotificationController.build(this@OrientationService, status, s))
                }
        }

        lifecycleScope.launch {
            combine(container.settings.settings, screenOn, container.permissions.state) { s, on, p ->
                s.automationEnabled && s.enabledRuleCount > 0 && on && p.usageAccess
            }
                .distinctUntilChanged()
                .collectLatest { active -> if (active) pollLoop() }
        }
    }

    private suspend fun pollLoop() {
        source.reset()
        tracker.reset()
        var ticks = 0
        while (currentCoroutineContext().isActive) {
            val resumed = withContext(Dispatchers.IO) { source.pollResumed() }
            tracker.onResumed(resumed)?.let { container.orientationManager.onForeground(it) }
            // Notice a revoked permission within ~20 s without hammering system services.
            if (++ticks % 20 == 0) container.permissions.refresh()
            delay(POLL_INTERVAL_MS)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!goForeground(currentNotification())) return START_NOT_STICKY
        val manager = container.orientationManager
        when (intent?.action) {
            ACTION_FLIP -> manager.flip180()
            ACTION_TOGGLE_LOCK -> manager.toggleLock()
            ACTION_STOP -> manager.stopAll()
        }
        return START_STICKY
    }

    private fun currentNotification(): Notification =
        NotificationController.build(this, container.orientationManager.status.value, latestSettings)

    private fun goForeground(notification: Notification): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(this, NotificationController.NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NotificationController.NOTIFICATION_ID, notification)
        }
        true
    } catch (e: Exception) {
        container.diagnostics.log("Foreground service refused: ${e.javaClass.simpleName}")
        stopSelf()
        false
    }

    override fun onDestroy() {
        if (running) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: IllegalArgumentException) {
                // Not registered.
            }
        }
        running = false
        container.diagnostics.serviceRunning.value = false
        container.diagnostics.log("Background control stopped")
        super.onDestroy()
    }

    companion object {
        const val ACTION_FLIP = "com.paradox.orientationultra.action.FLIP"
        const val ACTION_TOGGLE_LOCK = "com.paradox.orientationultra.action.TOGGLE_LOCK"
        const val ACTION_STOP = "com.paradox.orientationultra.action.STOP"
        private const val POLL_INTERVAL_MS = 1_000L

        @Volatile
        private var running = false

        /** @return false if Android refused the start (background start restrictions). */
        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(context, Intent(context, OrientationService::class.java))
            true
        } catch (e: Exception) {
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OrientationService::class.java))
        }
    }
}
