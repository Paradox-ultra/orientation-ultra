package com.paradox.orientationultra.platform.quicksettings

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.paradox.orientationultra.R
import com.paradox.orientationultra.appContainer
import com.paradox.orientationultra.domain.TileAction
import com.paradox.orientationultra.domain.TileLogic
import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.ControlStatus
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.ui.MainActivity
import com.paradox.orientationultra.ui.ModeCopy
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * "Rotate 180°" Quick Settings tile — one button for flip + lock/unlock.
 * Default: unlocked → flip 180° and lock; locked → unlock. (Optional cycle mode in Settings.)
 * The tile shows real state: active only while a lock is held, with a subtitle saying what's going on.
 */
class FlipLockTileService : TileService() {
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        val c = applicationContext.appContainer
        c.permissions.refresh()
        listenJob?.cancel()
        listenJob = c.appScope.launch {
            combine(c.orientationManager.status, c.settings.settings, c.permissions.state) { st, s, p -> Triple(st, s, p.overlay) }
                .collect { (status, settings, overlay) -> render(status, settings, overlay) }
        }
    }

    override fun onStopListening() {
        listenJob?.cancel()
        listenJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val c = applicationContext.appContainer
        if (!c.permissions.canDrawOverlays()) {
            openApp()
            return
        }
        c.orientationManager.onTileClick()
    }

    private fun render(status: ControlStatus, settings: UserSettings, overlay: Boolean) {
        val tile = qsTile ?: return
        val locked = settings.isLocked
        tile.state = if (locked && overlay) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        val subtitle = when {
            !overlay -> "Tap to set up"
            !locked -> when (TileLogic.next(settings.tileBehavior, null, false)) {
                TileAction.LOCK_CURRENT -> "Unlocked · tap to lock"
                else -> "Unlocked"
            }
            status.result == ApplyResult.IGNORED -> "Blocked by system"
            settings.manualFlipped -> "Flipped · locked"
            else -> "Locked · ${ModeCopy.label(settings.manualMode ?: status.decision.mode)}"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = subtitle
        tile.contentDescription = "${getString(R.string.tile_label)}, $subtitle"
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_FROM_TILE, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 10, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** Ask System UI to add the tile (Android 13+). Older versions: user edits Quick Settings. */
        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        fun requestAdd(context: Context, onResult: (String) -> Unit) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm == null) {
                onResult("Edit Quick Settings and drag in “Rotate 180°”.")
                return
            }
            sbm.requestAddTileService(
                ComponentName(context, FlipLockTileService::class.java),
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_tile_rotate),
                context.mainExecutor,
            ) { code ->
                onResult(
                    when (code) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Tile added to Quick Settings."
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "The tile is already in Quick Settings."
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "Tile not added."
                        else -> "Couldn't add it automatically. Edit Quick Settings and drag in “Rotate 180°”."
                    },
                )
            }
        }
    }
}
