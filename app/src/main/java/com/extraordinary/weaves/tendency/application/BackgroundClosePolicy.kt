package com.extraordinary.weaves.tendency.application

/** Main-thread state for one process. Even a throttled background event counts toward the limit. */
internal class BackgroundClosePolicy {
    private var backgroundCount = 0
    private var lastScheduledAt = 0L

    fun shouldSchedule(now: Long): Boolean {
        if (++backgroundCount > 50 || now - lastScheduledAt < 2_000L) return false
        lastScheduledAt = now
        return true
    }

    companion object {
        const val DELAY_MS = 300L
    }
}
