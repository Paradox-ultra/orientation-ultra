package com.paradox.orientationultra.platform.usageaccess

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/**
 * Reads "activity resumed" events from UsageStatsManager (needs Usage Access).
 * Only the package name of the newest resumed activity is used, in memory, to pick a rule.
 * No history is stored or sent anywhere.
 */
class UsageForegroundSource(context: Context) {
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private var lastQueryEnd = 0L
    private var lastSeenTimestamp = 0L

    fun reset() {
        lastQueryEnd = 0L
        lastSeenTimestamp = 0L
    }

    /** Package names of activities resumed since the previous call, oldest first. */
    fun pollResumed(): List<String> {
        val manager = usm ?: return emptyList()
        val now = System.currentTimeMillis()
        val begin = if (lastQueryEnd == 0L) now - FIRST_LOOKBACK_MS else maxOf(lastQueryEnd - OVERLAP_MS, now - FIRST_LOOKBACK_MS)
        val result = mutableListOf<String>()
        try {
            val events = manager.queryEvents(begin, now) ?: return emptyList()
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                // 1 == ACTIVITY_RESUMED (API 29+) == MOVE_TO_FOREGROUND (API 21-28).
                if (event.eventType == EVENT_ACTIVITY_RESUMED && event.timeStamp > lastSeenTimestamp) {
                    result += event.packageName
                    lastSeenTimestamp = event.timeStamp
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        lastQueryEnd = now
        return result
    }

    private companion object {
        const val EVENT_ACTIVITY_RESUMED = 1
        const val FIRST_LOOKBACK_MS = 10 * 60_000L
        const val OVERLAP_MS = 5_000L
    }
}
