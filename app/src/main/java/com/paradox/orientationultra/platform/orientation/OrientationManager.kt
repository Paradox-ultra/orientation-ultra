package com.paradox.orientationultra.platform.orientation

import android.content.Context
import com.paradox.orientationultra.data.DiagnosticsRepository
import com.paradox.orientationultra.data.SettingsRepository
import com.paradox.orientationultra.domain.RotationMath
import com.paradox.orientationultra.domain.RuleEngine
import com.paradox.orientationultra.domain.ServicePolicy
import com.paradox.orientationultra.domain.TileAction
import com.paradox.orientationultra.domain.TileLogic
import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.ControlStatus
import com.paradox.orientationultra.domain.model.Decision
import com.paradox.orientationultra.domain.model.DecisionSource
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.PermissionState
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.platform.usageaccess.PermissionManager
import com.paradox.orientationultra.service.OrientationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Single owner of the orientation request. Everything (UI, tile, notification, rules) changes
 * settings or the foreground app; this class decides what to request, applies it once, and checks
 * the real display rotation afterwards so the UI never shows a success that didn't happen.
 * Runs on the main thread (window manager calls must).
 */
class OrientationManager(
    private val context: Context,
    private val repo: SettingsRepository,
    private val requester: OrientationRequester,
    private val display: DisplayInfo,
    private val permissions: PermissionManager,
    private val diagnostics: DiagnosticsRepository,
    private val scope: CoroutineScope,
) {
    private val _status = MutableStateFlow(ControlStatus())
    val status: StateFlow<ControlStatus> = _status.asStateFlow()

    private val foreground = MutableStateFlow<String?>(null)
    private val refresh = MutableStateFlow(0)
    private var lastApplied: OrientationMode? = null
    private var verifyJob: Job? = null
    private var expectation: Expectation? = null
    private var started = false
    private var serviceStartFailedLogged = false

    /** A rotation we expect to see after a flip / lock-current, used for exact verification. */
    private data class Expectation(val rotation: Int, val flipped: Boolean, val triedAlternative: Boolean)

    fun start() {
        if (started) return
        started = true
        scope.launch {
            combine(repo.settings, foreground, permissions.state, refresh) { s, fg, p, _ -> Triple(s, fg, p) }
                .collect { (s, fg, p) -> evaluate(s, fg, p) }
        }
    }

    private fun evaluate(settings: UserSettings, fg: String?, perms: PermissionState) {
        val previous = _status.value.decision
        val decision = RuleEngine.decide(settings, fg, previous)
        val alreadyApplied = lastApplied == decision.mode && requester.isActive == decision.mode.needsOverlay
        if (alreadyApplied && expectation == null) {
            if (decision != previous) {
                _status.update { it.copy(decision = decision, updatedAt = System.currentTimeMillis()) }
                // Same mode, different app on screen: that app may fight the request, so re-check.
                if (decision.mode.isFixed) scheduleVerify(decision)
            }
        } else {
            apply(decision)
        }
        syncService(ServicePolicy.shouldRun(settings, perms))
    }

    private fun apply(decision: Decision) {
        verifyJob?.cancel()
        when (requester.request(decision.mode)) {
            RequestOutcome.RELEASED -> {
                lastApplied = OrientationMode.SYSTEM
                expectation = null
                publish(decision, ApplyResult.INACTIVE, null)
            }
            RequestOutcome.NO_PERMISSION -> {
                lastApplied = null
                expectation = null
                publish(decision, ApplyResult.NO_PERMISSION, "“Display over other apps” is off for this app, so nothing can be applied.")
            }
            RequestOutcome.FAILED -> {
                lastApplied = null
                expectation = null
                publish(decision, ApplyResult.FAILED, requester.lastError ?: "The system rejected the request.")
                diagnostics.log("Request failed: ${requester.lastError}")
            }
            RequestOutcome.APPLIED -> {
                lastApplied = decision.mode
                val fixed = decision.mode.isFixed
                publish(decision, if (fixed) ApplyResult.CHECKING else ApplyResult.REQUESTED, null)
                diagnostics.log("Requested ${decision.mode.name} (${decision.source.name.lowercase()})")
                if (fixed) scheduleVerify(decision)
            }
        }
    }

    private fun scheduleVerify(decision: Decision) {
        verifyJob?.cancel()
        verifyJob = scope.launch {
            delay(VERIFY_DELAY_MS)
            verify(decision)
        }
    }

    private suspend fun verify(decision: Decision) {
        val naturalPortrait = display.isNaturalPortrait()
        val after = display.rotation()
        val exp = expectation
        if (exp != null && decision.source == DecisionSource.MANUAL) {
            if (RotationMath.normalize(after) == exp.rotation) {
                expectation = null
                publish(decision, ApplyResult.VERIFIED, null)
                return
            }
            if (!exp.triedAlternative && !RotationMath.isOnNaturalAxis(decision.mode, naturalPortrait)) {
                // Some devices swap the two landscape rotations. Try the other variant once.
                val alternative = RotationMath.sameAxisAlternative(decision.mode)
                expectation = exp.copy(triedAlternative = true)
                diagnostics.log("Retrying with ${alternative.name}")
                repo.setManual(alternative, exp.flipped)
                return
            }
            expectation = null
            publish(
                decision,
                ApplyResult.IGNORED,
                "Wanted ${RotationMath.degrees(exp.rotation)}°, the screen stayed at ${RotationMath.degrees(after)}°. " +
                    "This device may block that rotation, or the app on screen is overriding it.",
            )
            diagnostics.log("Not honoured: wanted ${RotationMath.degrees(exp.rotation)}°, got ${RotationMath.degrees(after)}°")
            return
        }
        val result = RotationMath.verify(decision.mode, after, naturalPortrait)
        val detail = if (result == ApplyResult.IGNORED) {
            "The screen is at ${RotationMath.degrees(after)}°. The app on screen or the system kept a different orientation."
        } else {
            null
        }
        publish(decision, result, detail)
        if (result == ApplyResult.IGNORED) diagnostics.log("Not honoured: ${decision.mode.name} (screen at ${RotationMath.degrees(after)}°)")
    }

    private fun publish(decision: Decision, result: ApplyResult, detail: String?) {
        _status.value = ControlStatus(decision, result, detail, System.currentTimeMillis())
    }

    private fun syncService(shouldRun: Boolean) {
        val running = diagnostics.serviceRunning.value
        if (shouldRun && !running) {
            val ok = OrientationService.start(context)
            if (!ok && !serviceStartFailedLogged) {
                serviceStartFailedLogged = true
                diagnostics.log("Android refused to start the background service right now; the lock still works while the app is alive.")
            }
        } else if (!shouldRun && running) {
            OrientationService.stop(context)
        }
    }

    // ---- Actions -------------------------------------------------------------------------

    fun onForeground(packageName: String?) {
        diagnostics.lastForeground.value = packageName
        foreground.value = packageName
    }

    /** Turn the screen 180° from where it is now, and lock it there. */
    fun flip180() {
        scope.launch {
            val rotation = RotationMath.normalize(display.rotation())
            val target = RotationMath.flipTarget(rotation, display.isNaturalPortrait())
            expectation = Expectation((rotation + 2) % 4, flipped = true, triedAlternative = false)
            lastApplied = null
            diagnostics.log("Flip 180° from ${RotationMath.degrees(rotation)}°")
            repo.setManual(target, flipped = true)
            refresh.update { it + 1 }
        }
    }

    /** Lock the screen in the orientation it currently has. */
    fun lockCurrent() {
        scope.launch {
            val rotation = RotationMath.normalize(display.rotation())
            val target = RotationMath.modeForRotation(rotation, display.isNaturalPortrait())
            expectation = Expectation(rotation, flipped = false, triedAlternative = false)
            lastApplied = null
            diagnostics.log("Lock at ${RotationMath.degrees(rotation)}°")
            repo.setManual(target, flipped = false)
            refresh.update { it + 1 }
        }
    }

    fun lockTo(mode: OrientationMode) {
        scope.launch {
            expectation = null
            repo.setManual(mode.takeIf { it != OrientationMode.SYSTEM }, flipped = false)
        }
    }

    fun unlock() {
        scope.launch {
            expectation = null
            repo.setManual(null, flipped = false)
            diagnostics.log("Unlocked")
        }
    }

    fun toggleLock() {
        scope.launch {
            if (repo.settings.first().isLocked) unlock() else lockCurrent()
        }
    }

    fun onTileClick() {
        scope.launch {
            val s = repo.settings.first()
            when (TileLogic.next(s.tileBehavior, s.manualMode, s.manualFlipped)) {
                TileAction.FLIP_AND_LOCK -> flip180()
                TileAction.LOCK_CURRENT -> lockCurrent()
                TileAction.UNLOCK -> unlock()
            }
        }
    }

    fun stopAll() {
        scope.launch {
            expectation = null
            repo.stopAll()
            diagnostics.log("Stopped from notification")
        }
    }

    suspend fun resetAll() {
        expectation = null
        repo.clearAll()
        diagnostics.clear()
    }

    private companion object {
        const val VERIFY_DELAY_MS = 1_200L
    }
}
