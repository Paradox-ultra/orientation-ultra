package com.paradox.orientationultra.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.paradox.orientationultra.appContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Process start alone re-applies the saved lock / rules (see OrientationManager.start()).
 * If the user turned "Restore after restart" off, a reboot switches the lock and rules off instead.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val container = context.appContainer
        val pending = goAsync()
        container.appScope.launch {
            try {
                val s = container.settings.settings.first()
                if (action == Intent.ACTION_BOOT_COMPLETED && !s.restoreAfterRestart) {
                    container.settings.setManual(null, false)
                    container.settings.setAutomation(false)
                    container.diagnostics.log("Reboot: restore is off, lock and rules switched off")
                } else {
                    container.diagnostics.log(if (action == Intent.ACTION_BOOT_COMPLETED) "Restored after reboot" else "Restored after update")
                }
            } finally {
                pending.finish()
            }
        }
    }
}
