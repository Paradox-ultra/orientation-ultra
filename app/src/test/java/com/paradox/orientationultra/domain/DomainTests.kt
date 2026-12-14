package com.paradox.orientationultra.domain

import android.content.pm.ActivityInfo
import com.paradox.orientationultra.domain.model.AppOrientationRule
import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.Decision
import com.paradox.orientationultra.domain.model.DecisionSource
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.PermissionState
import com.paradox.orientationultra.domain.model.RestoreBehavior
import com.paradox.orientationultra.domain.model.TileBehavior
import com.paradox.orientationultra.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationModeTest {
    @Test
    fun requestValuesMatchActivityInfoConstants() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, OrientationMode.SYSTEM.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, OrientationMode.PORTRAIT.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, OrientationMode.REVERSE_PORTRAIT.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, OrientationMode.LANDSCAPE.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE, OrientationMode.REVERSE_LANDSCAPE.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR, OrientationMode.SENSOR.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT, OrientationMode.SENSOR_PORTRAIT.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, OrientationMode.SENSOR_LANDSCAPE.requestValue)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, OrientationMode.FULL_SENSOR.requestValue)
    }

    @Test
    fun systemNeedsNoOverlayAndOthersDo() {
        assertFalse(OrientationMode.SYSTEM.needsOverlay)
        OrientationMode.entries.filter { it != OrientationMode.SYSTEM }.forEach { assertTrue(it.needsOverlay) }
    }

    @Test
    fun unknownNameIsNull() {
        assertNull(OrientationMode.fromName("SIDEWAYS"))
        assertNull(OrientationMode.fromName(null))
    }
}

class RuleCodecTest {
    @Test
    fun roundTrip() {
        val rule = AppOrientationRule("com.example.video", OrientationMode.SENSOR_LANDSCAPE, false, RestoreBehavior.KEEP_UNTIL_NEXT_RULE)
        assertEquals(rule, AppOrientationRule.decode(rule.encode()))
    }

    @Test
    fun malformedIsRejected() {
        assertNull(AppOrientationRule.decode("garbage"))
        assertNull(AppOrientationRule.decode("com.x|NOT_A_MODE|1|RESTORE_DEFAULT"))
        assertNull(AppOrientationRule.decode("|PORTRAIT|1|RESTORE_DEFAULT"))
    }

    @Test
    fun unknownRestoreFallsBackToDefault() {
        assertEquals(RestoreBehavior.RESTORE_DEFAULT, AppOrientationRule.decode("com.x|PORTRAIT|1|WHATEVER")?.restore)
    }
}

class RuleEngineTest {
    private val video = AppOrientationRule("com.video", OrientationMode.LANDSCAPE)
    private val reader = AppOrientationRule("com.reader", OrientationMode.REVERSE_PORTRAIT, restore = RestoreBehavior.KEEP_UNTIL_NEXT_RULE)
    private val base = UserSettings(automationEnabled = true, rules = mapOf(video.packageName to video, reader.packageName to reader))

    @Test
    fun manualLockBeatsRules() {
        val d = RuleEngine.decide(base.copy(manualMode = OrientationMode.PORTRAIT), "com.video", null)
        assertEquals(Decision(OrientationMode.PORTRAIT, DecisionSource.MANUAL), d)
    }

    @Test
    fun ruleAppliesForForegroundApp() {
        assertEquals(Decision(OrientationMode.LANDSCAPE, DecisionSource.RULE, "com.video"), RuleEngine.decide(base, "com.video", null))
    }

    @Test
    fun leavingAppRestoresDefault() {
        val inVideo = RuleEngine.decide(base, "com.video", null)
        val out = RuleEngine.decide(base.copy(defaultMode = OrientationMode.SENSOR), "com.launcher", inVideo)
        assertEquals(Decision(OrientationMode.SENSOR, DecisionSource.DEFAULT), out)
    }

    @Test
    fun keepRuleSurvivesUntilAnotherRule() {
        val inReader = RuleEngine.decide(base, "com.reader", null)
        val kept = RuleEngine.decide(base, "com.launcher", inReader)
        assertEquals(Decision(OrientationMode.REVERSE_PORTRAIT, DecisionSource.KEPT_RULE, "com.reader"), kept)
        val stillKept = RuleEngine.decide(base, "com.other", kept)
        assertEquals(DecisionSource.KEPT_RULE, stillKept.source)
        val replaced = RuleEngine.decide(base, "com.video", stillKept)
        assertEquals(Decision(OrientationMode.LANDSCAPE, DecisionSource.RULE, "com.video"), replaced)
    }

    @Test
    fun disabledRuleIsIgnored() {
        val s = base.copy(rules = base.rules + ("com.video" to video.copy(enabled = false)))
        assertEquals(DecisionSource.DEFAULT, RuleEngine.decide(s, "com.video", null).source)
    }

    @Test
    fun automationOffIgnoresRules() {
        assertEquals(DecisionSource.DEFAULT, RuleEngine.decide(base.copy(automationEnabled = false), "com.video", null).source)
    }

    @Test
    fun unlockingReturnsToRuleOfCurrentApp() {
        val locked = RuleEngine.decide(base.copy(manualMode = OrientationMode.PORTRAIT), "com.video", null)
        assertEquals(DecisionSource.RULE, RuleEngine.decide(base, "com.video", locked).source)
    }
}

class RotationMathTest {
    @Test
    fun naturalOrientationDetection() {
        assertTrue(RotationMath.isNaturalPortrait(0, 1080, 2400))
        assertTrue(RotationMath.isNaturalPortrait(1, 2400, 1080))
        assertFalse(RotationMath.isNaturalPortrait(0, 2560, 1600))
        assertFalse(RotationMath.isNaturalPortrait(3, 1600, 2560))
    }

    @Test
    fun flipOnPhone() {
        assertEquals(OrientationMode.REVERSE_PORTRAIT, RotationMath.flipTarget(0, true))
        assertEquals(OrientationMode.PORTRAIT, RotationMath.flipTarget(2, true))
        assertEquals(OrientationMode.REVERSE_LANDSCAPE, RotationMath.flipTarget(1, true))
        assertEquals(OrientationMode.LANDSCAPE, RotationMath.flipTarget(3, true))
    }

    @Test
    fun flipOnTablet() {
        assertEquals(OrientationMode.REVERSE_LANDSCAPE, RotationMath.flipTarget(0, false))
        assertEquals(OrientationMode.LANDSCAPE, RotationMath.flipTarget(2, false))
    }

    @Test
    fun lockCurrentMapsBack() {
        for (r in 0..3) {
            for (natural in listOf(true, false)) {
                val mode = RotationMath.modeForRotation(r, natural)
                assertEquals(r, RotationMath.expectedRotation(mode, natural))
            }
        }
    }

    @Test
    fun verifyExactOnNaturalAxis() {
        assertEquals(ApplyResult.VERIFIED, RotationMath.verify(OrientationMode.REVERSE_PORTRAIT, 2, true))
        // Phone refused 180°: still portrait but at 0° — must not be reported as success.
        assertEquals(ApplyResult.IGNORED, RotationMath.verify(OrientationMode.REVERSE_PORTRAIT, 0, true))
    }

    @Test
    fun verifyAxisOnlyOnCrossAxis() {
        assertEquals(ApplyResult.VERIFIED, RotationMath.verify(OrientationMode.LANDSCAPE, 3, true))
        assertEquals(ApplyResult.IGNORED, RotationMath.verify(OrientationMode.LANDSCAPE, 0, true))
    }

    @Test
    fun unsupportedVerificationIsHonest() {
        assertEquals(ApplyResult.REQUESTED, RotationMath.verify(OrientationMode.FULL_SENSOR, 0, true))
        assertEquals(ApplyResult.INACTIVE, RotationMath.verify(OrientationMode.SYSTEM, 0, true))
    }

    @Test
    fun alternatives() {
        assertEquals(OrientationMode.REVERSE_LANDSCAPE, RotationMath.sameAxisAlternative(OrientationMode.LANDSCAPE))
        assertEquals(OrientationMode.SENSOR, RotationMath.sameAxisAlternative(OrientationMode.SENSOR))
    }
}

class TileLogicTest {
    @Test
    fun flipToggle() {
        assertEquals(TileAction.FLIP_AND_LOCK, TileLogic.next(TileBehavior.FLIP_TOGGLE, null, false))
        assertEquals(TileAction.UNLOCK, TileLogic.next(TileBehavior.FLIP_TOGGLE, OrientationMode.REVERSE_PORTRAIT, true))
        assertEquals(TileAction.UNLOCK, TileLogic.next(TileBehavior.FLIP_TOGGLE, OrientationMode.PORTRAIT, false))
    }

    @Test
    fun cycle() {
        assertEquals(TileAction.LOCK_CURRENT, TileLogic.next(TileBehavior.CYCLE, null, false))
        assertEquals(TileAction.FLIP_AND_LOCK, TileLogic.next(TileBehavior.CYCLE, OrientationMode.PORTRAIT, false))
        assertEquals(TileAction.UNLOCK, TileLogic.next(TileBehavior.CYCLE, OrientationMode.REVERSE_PORTRAIT, true))
    }
}

class ForegroundTrackerTest {
    @Test
    fun duplicatesAreSuppressed() {
        val t = ForegroundTracker(emptySet())
        assertEquals("a", t.onResumed(listOf("a")))
        assertNull(t.onResumed(listOf("a")))
        assertNull(t.onResumed(emptyList()))
    }

    @Test
    fun rapidSwitchingLastWins() {
        val t = ForegroundTracker(emptySet())
        assertEquals("c", t.onResumed(listOf("a", "b", "c")))
    }

    @Test
    fun ignoredPackagesDoNotCountAsSwitches() {
        val t = ForegroundTracker(setOf("com.android.systemui"))
        assertEquals("a", t.onResumed(listOf("a")))
        assertNull(t.onResumed(listOf("com.android.systemui")))
        assertEquals("b", t.onResumed(listOf("b", "com.android.systemui")))
    }

    @Test
    fun resetForgetsCurrent() {
        val t = ForegroundTracker(emptySet())
        t.onResumed(listOf("a"))
        t.reset()
        assertEquals("a", t.onResumed(listOf("a")))
    }
}

class ServicePolicyTest {
    private val allPerms = PermissionState(overlay = true, usageAccess = true, notifications = true)
    private val rule = AppOrientationRule("com.x", OrientationMode.LANDSCAPE)

    @Test
    fun idleWhenNothingIsOn() {
        assertFalse(ServicePolicy.shouldRun(UserSettings(), allPerms))
    }

    @Test
    fun runsForLockOrFixedDefault() {
        assertTrue(ServicePolicy.shouldRun(UserSettings(manualMode = OrientationMode.PORTRAIT), allPerms))
        assertTrue(ServicePolicy.shouldRun(UserSettings(defaultMode = OrientationMode.SENSOR), allPerms))
    }

    @Test
    fun neverRunsWithoutOverlay() {
        assertFalse(ServicePolicy.shouldRun(UserSettings(manualMode = OrientationMode.PORTRAIT), allPerms.copy(overlay = false)))
    }

    @Test
    fun rulesNeedUsageAccessAndRules() {
        val s = UserSettings(automationEnabled = true, rules = mapOf(rule.packageName to rule))
        assertTrue(ServicePolicy.shouldRun(s, allPerms))
        assertFalse(ServicePolicy.shouldRun(s, allPerms.copy(usageAccess = false)))
        assertEquals(RulesBlock.NO_USAGE_ACCESS, ServicePolicy.rulesBlock(s, allPerms.copy(usageAccess = false)))
        assertEquals(RulesBlock.NO_RULES, ServicePolicy.rulesBlock(s.copy(rules = emptyMap()), allPerms))
        assertNull(ServicePolicy.rulesBlock(s, allPerms))
    }

    @Test
    fun permissionRevokedThenRegranted() {
        val s = UserSettings(automationEnabled = true, rules = mapOf(rule.packageName to rule))
        assertTrue(ServicePolicy.shouldRun(s, allPerms))
        assertFalse(ServicePolicy.shouldRun(s, allPerms.copy(usageAccess = false)))
        assertTrue(ServicePolicy.shouldRun(s, allPerms))
    }
}
