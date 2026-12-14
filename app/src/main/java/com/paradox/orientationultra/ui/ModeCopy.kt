package com.paradox.orientationultra.ui

import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.ControlStatus
import com.paradox.orientationultra.domain.model.DecisionSource
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.RestoreBehavior
import com.paradox.orientationultra.domain.model.ThemeMode
import com.paradox.orientationultra.domain.model.TileBehavior

/** Plain-language copy shared by the UI, notification and tile. */
object ModeCopy {
    fun label(mode: OrientationMode): String = when (mode) {
        OrientationMode.SYSTEM -> "System default"
        OrientationMode.PORTRAIT -> "Portrait"
        OrientationMode.REVERSE_PORTRAIT -> "Reverse portrait"
        OrientationMode.LANDSCAPE -> "Landscape"
        OrientationMode.REVERSE_LANDSCAPE -> "Reverse landscape"
        OrientationMode.SENSOR -> "Sensor"
        OrientationMode.SENSOR_PORTRAIT -> "Sensor portrait"
        OrientationMode.SENSOR_LANDSCAPE -> "Sensor landscape"
        OrientationMode.FULL_SENSOR -> "Full sensor"
    }

    fun description(mode: OrientationMode): String = when (mode) {
        OrientationMode.SYSTEM -> "No request. Android's auto-rotate setting and each app decide."
        OrientationMode.PORTRAIT -> "Upright, the way you normally hold a phone."
        OrientationMode.REVERSE_PORTRAIT -> "Upside down (180°). Some phones block this."
        OrientationMode.LANDSCAPE -> "Sideways, top of the phone to the left."
        OrientationMode.REVERSE_LANDSCAPE -> "Sideways, top of the phone to the right."
        OrientationMode.SENSOR -> "Follows how you hold it. Usually skips upside down."
        OrientationMode.SENSOR_PORTRAIT -> "Portrait or upside down, whichever way you hold it."
        OrientationMode.SENSOR_LANDSCAPE -> "Either landscape side, whichever way you hold it."
        OrientationMode.FULL_SENSOR -> "All four directions, even if auto-rotate is off. Upside down depends on the device."
    }

    fun shortDescription(mode: OrientationMode): String = when (mode) {
        OrientationMode.SYSTEM -> "Unlocked"
        OrientationMode.PORTRAIT -> "0°"
        OrientationMode.REVERSE_PORTRAIT -> "180°"
        OrientationMode.LANDSCAPE -> "90° left"
        OrientationMode.REVERSE_LANDSCAPE -> "90° right"
        OrientationMode.SENSOR -> "3 ways"
        OrientationMode.SENSOR_PORTRAIT -> "Portrait ×2"
        OrientationMode.SENSOR_LANDSCAPE -> "Landscape ×2"
        OrientationMode.FULL_SENSOR -> "4 ways"
    }

    fun resultShort(result: ApplyResult): String = when (result) {
        ApplyResult.INACTIVE -> "Not controlling rotation"
        ApplyResult.CHECKING -> "Checking…"
        ApplyResult.VERIFIED -> "Applied and confirmed"
        ApplyResult.REQUESTED -> "Requested (sensor-based)"
        ApplyResult.IGNORED -> "Ignored by the system or app"
        ApplyResult.NO_PERMISSION -> "Needs permission"
        ApplyResult.FAILED -> "Failed"
    }

    fun sourceLine(status: ControlStatus, appLabel: String?): String {
        val d = status.decision
        return when (d.source) {
            DecisionSource.MANUAL -> "Locked by you"
            DecisionSource.RULE -> "Rule for ${appLabel ?: "the app on screen"}"
            DecisionSource.KEPT_RULE -> "Kept from ${appLabel ?: "the last app"}'s rule"
            DecisionSource.DEFAULT -> if (d.mode == OrientationMode.SYSTEM) "Following the system" else "Your default orientation"
        }
    }

    fun notificationTitle(status: ControlStatus): String {
        val d = status.decision
        return when (d.source) {
            DecisionSource.MANUAL -> "Locked: ${label(d.mode)}"
            DecisionSource.RULE, DecisionSource.KEPT_RULE -> "App rule: ${label(d.mode)}"
            DecisionSource.DEFAULT -> if (d.mode == OrientationMode.SYSTEM) "Following system rotation" else "Default: ${label(d.mode)}"
        }
    }

    fun restore(behavior: RestoreBehavior): String = when (behavior) {
        RestoreBehavior.RESTORE_DEFAULT -> "Go back to my default when I leave the app"
        RestoreBehavior.KEEP_UNTIL_NEXT_RULE -> "Keep this orientation until another rule applies"
    }

    fun tileBehavior(behavior: TileBehavior): String = when (behavior) {
        TileBehavior.FLIP_TOGGLE -> "Flip 180° + lock, tap again to unlock"
        TileBehavior.CYCLE -> "Lock as-is → flip 180° → unlock"
    }

    fun theme(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "Follow system"
        ThemeMode.DARK -> "Dark"
        ThemeMode.LIGHT -> "Light"
    }
}
