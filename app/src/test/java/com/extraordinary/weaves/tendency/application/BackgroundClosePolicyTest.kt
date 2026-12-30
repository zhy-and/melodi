package com.extraordinary.weaves.tendency.application

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundClosePolicyTest {
    @Test fun firstEventSchedulesAfter300ms() {
        assertTrue(BackgroundClosePolicy().shouldSchedule(10_000L))
        assertEquals(300L, BackgroundClosePolicy.DELAY_MS)
    }

    @Test fun skippedEventDoesNotResetCooldown() {
        val policy = BackgroundClosePolicy()
        assertTrue(policy.shouldSchedule(10_000L))
        assertFalse(policy.shouldSchedule(11_999L))
        assertTrue(policy.shouldSchedule(12_000L))
    }

    @Test fun onlyFirstFiftyEventsCanScheduleEvenIfSomeAreSkipped() {
        val policy = BackgroundClosePolicy()
        assertTrue(policy.shouldSchedule(10_000L))
        repeat(48) { assertFalse(policy.shouldSchedule(10_001L)) }
        assertTrue(policy.shouldSchedule(12_000L))
        assertFalse(policy.shouldSchedule(14_000L))
        assertTrue(BackgroundClosePolicy().shouldSchedule(14_000L))
    }
}
