package com.paradox.orientationultra.domain.model

/**
 * Orientation modes. [requestValue] is the matching `ActivityInfo.SCREEN_ORIENTATION_*` constant
 * (kept as raw ints so the domain layer has no Android dependency; verified by unit tests).
 */
enum class OrientationMode(val requestValue: Int, val kind: Kind) {
    SYSTEM(-1, Kind.NONE),
    PORTRAIT(1, Kind.PORTRAIT),
    REVERSE_PORTRAIT(9, Kind.REVERSE_PORTRAIT),
    LANDSCAPE(0, Kind.LANDSCAPE),
    REVERSE_LANDSCAPE(8, Kind.REVERSE_LANDSCAPE),
    SENSOR(4, Kind.SENSOR),
    SENSOR_PORTRAIT(7, Kind.SENSOR),
    SENSOR_LANDSCAPE(6, Kind.SENSOR),
    FULL_SENSOR(10, Kind.SENSOR);

    enum class Kind { NONE, PORTRAIT, REVERSE_PORTRAIT, LANDSCAPE, REVERSE_LANDSCAPE, SENSOR }

    val needsOverlay: Boolean get() = this != SYSTEM
    val isFixed: Boolean get() = kind != Kind.NONE && kind != Kind.SENSOR
    val isPortraitAxis: Boolean get() = kind == Kind.PORTRAIT || kind == Kind.REVERSE_PORTRAIT
    val isLandscapeAxis: Boolean get() = kind == Kind.LANDSCAPE || kind == Kind.REVERSE_LANDSCAPE

    companion object {
        fun fromName(name: String?): OrientationMode? = entries.firstOrNull { it.name == name }
    }
}

enum class RestoreBehavior { RESTORE_DEFAULT, KEEP_UNTIL_NEXT_RULE }

data class AppOrientationRule(
    val packageName: String,
    val mode: OrientationMode,
    val enabled: Boolean = true,
    val restore: RestoreBehavior = RestoreBehavior.RESTORE_DEFAULT,
) {
    fun encode(): String = listOf(packageName, mode.name, if (enabled) "1" else "0", restore.name).joinToString("|")

    companion object {
        fun decode(raw: String): AppOrientationRule? {
            val parts = raw.split("|")
            if (parts.size < 4 || parts[0].isBlank()) return null
            val mode = OrientationMode.fromName(parts[1]) ?: return null
            val restore = RestoreBehavior.entries.firstOrNull { it.name == parts[3] } ?: RestoreBehavior.RESTORE_DEFAULT
            return AppOrientationRule(parts[0], mode, parts[2] == "1", restore)
        }
    }
}

/** What a tap on the "Rotate 180°" Quick Settings tile does. */
enum class TileBehavior {
    /** Unlocked → flip 180° and lock. Locked → unlock. */
    FLIP_TOGGLE,

    /** Unlocked → lock as-is. Locked → flip 180°. Flipped → unlock. */
    CYCLE,
}

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class UserSettings(
    val manualMode: OrientationMode? = null,
    val manualFlipped: Boolean = false,
    val automationEnabled: Boolean = false,
    val defaultMode: OrientationMode = OrientationMode.SYSTEM,
    val tileBehavior: TileBehavior = TileBehavior.FLIP_TOGGLE,
    val restoreAfterRestart: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val onboardingDone: Boolean = false,
    val showForegroundInDiagnostics: Boolean = false,
    val rules: Map<String, AppOrientationRule> = emptyMap(),
) {
    val isLocked: Boolean get() = manualMode != null
    val enabledRuleCount: Int get() = rules.values.count { it.enabled }
}

data class PermissionState(
    val overlay: Boolean = false,
    val usageAccess: Boolean = false,
    val notifications: Boolean = false,
    val batteryUnrestricted: Boolean = false,
)

enum class DecisionSource { MANUAL, RULE, KEPT_RULE, DEFAULT }

data class Decision(
    val mode: OrientationMode,
    val source: DecisionSource,
    val packageName: String? = null,
)

enum class ApplyResult {
    /** No request is active; Android and the apps decide. */
    INACTIVE,

    /** A fixed orientation was requested and is being checked against the real display. */
    CHECKING,

    /** The display rotation matches the request. */
    VERIFIED,

    /** A sensor-based mode was requested; there is no single rotation to verify. */
    REQUESTED,

    /** The display did not end up where requested. */
    IGNORED,
    NO_PERMISSION,
    FAILED,
}

data class ControlStatus(
    val decision: Decision = Decision(OrientationMode.SYSTEM, DecisionSource.DEFAULT),
    val result: ApplyResult = ApplyResult.INACTIVE,
    val detail: String? = null,
    val updatedAt: Long = 0L,
)
