package com.paradox.orientationultra

import android.app.Application
import android.content.Context
import com.paradox.orientationultra.data.DiagnosticsRepository
import com.paradox.orientationultra.data.SettingsRepository
import com.paradox.orientationultra.platform.apps.InstalledAppsRepository
import com.paradox.orientationultra.platform.notifications.NotificationController
import com.paradox.orientationultra.platform.orientation.AndroidDisplayInfo
import com.paradox.orientationultra.platform.orientation.OrientationManager
import com.paradox.orientationultra.platform.orientation.OverlayOrientationRequester
import com.paradox.orientationultra.platform.usageaccess.PermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class OrientationUltraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationController.createChannel(this)
        container.orientationManager.start()
    }
}

/** Manual dependency container: small app, no DI framework needed. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsRepository(app)
    val permissions = PermissionManager(app)
    val diagnostics = DiagnosticsRepository()
    val installedApps = InstalledAppsRepository(app)
    val orientationManager = OrientationManager(
        context = app,
        repo = settings,
        requester = OverlayOrientationRequester(app),
        display = AndroidDisplayInfo(app),
        permissions = permissions,
        diagnostics = diagnostics,
        scope = appScope,
    )
}

val Context.appContainer: AppContainer
    get() = (applicationContext as OrientationUltraApp).container
