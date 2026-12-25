package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class UnlockThrottleTest {
    @Test fun freeFailuresHaveNoDelay() {
        for (n in 0..UnlockThrottle.FREE_FAILURES) {
            assertEquals(0L, UnlockThrottle.delayAfterFailure(n))
        }
    }

    @Test fun exponentialBackoffAndCap() {
        assertEquals(1000L, UnlockThrottle.delayAfterFailure(UnlockThrottle.FREE_FAILURES + 1))
        assertEquals(2000L, UnlockThrottle.delayAfterFailure(UnlockThrottle.FREE_FAILURES + 2))
        assertEquals(4000L, UnlockThrottle.delayAfterFailure(UnlockThrottle.FREE_FAILURES + 3))
        assertEquals(UnlockThrottle.MAX_DELAY_MS, UnlockThrottle.delayAfterFailure(100))
    }

    @Test fun remainingMsClampsAtZero() {
        assertEquals(500L, UnlockThrottle.remainingMs(1500, 1000))
        assertEquals(0L, UnlockThrottle.remainingMs(1000, 1500))
        assertEquals(0L, UnlockThrottle.remainingMs(0, 1000))
    }
}
