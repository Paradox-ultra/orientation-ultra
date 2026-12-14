package com.paradox.orientationultra.domain

import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.Decision
import com.paradox.orientationultra.domain.model.DecisionSource
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.OrientationMode.Kind
import com.paradox.orientationultra.domain.model.PermissionState
import com.paradox.orientationultra.domain.model.RestoreBehavior
import com.paradox.orientationultra.domain.model.TileBehavior
import com.paradox.orientationultra.domain.model.UserSettings

/** Resolves which orientation should be requested right now. Precedence: manual lock > app rule > default. */
object RuleEngine {
    fun decide(settings: UserSettings, foreground: String?, previous: Decision?): Decision {
        settings.manualMode?.let { return Decision(it, DecisionSource.MANUAL) }
        if (settings.automationEnabled) {
            val rule = foreground?.let { settings.rules[it] }?.takeIf { it.enabled }
            if (rule != null) return Decision(rule.mode, DecisionSource.RULE, rule.packageName)
            if (previous != null && (previous.source == DecisionSource.RULE || previous.source == DecisionSource.KEPT_RULE)) {
                val previousRule = previous.packageName?.let { settings.rules[it] }
                if (previousRule != null && previousRule.enabled && previousRule.restore == RestoreBehavior.KEEP_UNTIL_NEXT_RULE) {
                    return Decision(previousRule.mode, DecisionSource.KEPT_RULE, previousRule.packageName)
                }
            }
        }
        return Decision(settings.defaultMode, DecisionSource.DEFAULT)
    }
}

/**
 * Display rotation helpers. Rotations are `Surface.ROTATION_*` values (0..3 = 0°, 90°, 180°, 270°).
 * Mapping follows AOSP DisplayRotation defaults; devices with swapped landscape rotations are
 * handled by verifying the result and retrying the other landscape variant once.
 */
object RotationMath {
    private val fixedModes = listOf(
        OrientationMode.PORTRAIT, OrientationMode.REVERSE_PORTRAIT,
        OrientationMode.LANDSCAPE, OrientationMode.REVERSE_LANDSCAPE,
    )

    fun normalize(rotation: Int): Int = ((rotation % 4) + 4) % 4

    fun degrees(rotation: Int): Int = normalize(rotation) * 90

    fun isNaturalPortrait(rotation: Int, width: Int, height: Int): Boolean =
        if (normalize(rotation) % 2 == 0) width <= height else width >= height

    fun isPortraitNow(rotation: Int, naturalPortrait: Boolean): Boolean =
        if (naturalPortrait) normalize(rotation) % 2 == 0 else normalize(rotation) % 2 == 1

    fun expectedRotation(mode: OrientationMode, naturalPortrait: Boolean): Int? = when (mode.kind) {
        Kind.PORTRAIT -> if (naturalPortrait) 0 else 3
        Kind.REVERSE_PORTRAIT -> if (naturalPortrait) 2 else 1
        Kind.LANDSCAPE -> if (naturalPortrait) 1 else 0
        Kind.REVERSE_LANDSCAPE -> if (naturalPortrait) 3 else 2
        else -> null
    }

    fun modeForRotation(rotation: Int, naturalPortrait: Boolean): OrientationMode {
        val r = normalize(rotation)
        return fixedModes.first { expectedRotation(it, naturalPortrait) == r }
    }

    fun flipTarget(rotation: Int, naturalPortrait: Boolean): OrientationMode =
        modeForRotation(rotation + 2, naturalPortrait)

    fun sameAxisAlternative(mode: OrientationMode): OrientationMode = when (mode) {
        OrientationMode.PORTRAIT -> OrientationMode.REVERSE_PORTRAIT
        OrientationMode.REVERSE_PORTRAIT -> OrientationMode.PORTRAIT
        OrientationMode.LANDSCAPE -> OrientationMode.REVERSE_LANDSCAPE
        OrientationMode.REVERSE_LANDSCAPE -> OrientationMode.LANDSCAPE
        else -> mode
    }

    /** The natural axis has an unambiguous rotation; the cross axis can be swapped by OEM config. */
    fun isOnNaturalAxis(mode: OrientationMode, naturalPortrait: Boolean): Boolean =
        if (naturalPortrait) mode.isPortraitAxis else mode.isLandscapeAxis

    fun verify(mode: OrientationMode, rotationAfter: Int, naturalPortrait: Boolean): ApplyResult {
        if (mode == OrientationMode.SYSTEM) return ApplyResult.INACTIVE
        if (!mode.isFixed) return ApplyResult.REQUESTED
        if (isPortraitNow(rotationAfter, naturalPortrait) != mode.isPortraitAxis) return ApplyResult.IGNORED
        if (!isOnNaturalAxis(mode, naturalPortrait)) return ApplyResult.VERIFIED
        return if (expectedRotation(mode, naturalPortrait) == normalize(rotationAfter)) ApplyResult.VERIFIED else ApplyResult.IGNORED
    }
}

enum class TileAction { FLIP_AND_LOCK, LOCK_CURRENT, UNLOCK }

object TileLogic {
    fun next(behavior: TileBehavior, manualMode: OrientationMode?, flipped: Boolean): TileAction = when (behavior) {
        TileBehavior.FLIP_TOGGLE -> if (manualMode == null) TileAction.FLIP_AND_LOCK else TileAction.UNLOCK
        TileBehavior.CYCLE -> when {
            manualMode == null -> TileAction.LOCK_CURRENT
            !flipped -> TileAction.FLIP_AND_LOCK
            else -> TileAction.UNLOCK
        }
    }
}

/** Collapses a stream of "activity resumed" package names into foreground-app changes. */
class ForegroundTracker(private val ignored: Set<String>) {
    var current: String? = null
        private set

    /** @return the new foreground package, or null if nothing changed. */
    fun onResumed(packages: List<String>): String? {
        val latest = packages.lastOrNull { it !in ignored } ?: return null
        if (latest == current) return null
        current = latest
        return latest
    }

    fun reset() {
        current = null
    }
}

enum class RulesBlock { NO_OVERLAY, NO_USAGE_ACCESS, NO_RULES }

object ServicePolicy {
    /** The background service only runs while it has real work to do. */
    fun shouldRun(settings: UserSettings, permissions: PermissionState): Boolean {
        if (!permissions.overlay) return false
        if (settings.manualMode != null) return true
        if (settings.defaultMode != OrientationMode.SYSTEM) return true
        return settings.automationEnabled && permissions.usageAccess && settings.enabledRuleCount > 0
    }

    fun rulesBlock(settings: UserSettings, permissions: PermissionState): RulesBlock? = when {
        !settings.automationEnabled -> null
        !permissions.overlay -> RulesBlock.NO_OVERLAY
        !permissions.usageAccess -> RulesBlock.NO_USAGE_ACCESS
        settings.enabledRuleCount == 0 -> RulesBlock.NO_RULES
        else -> null
    }
}
