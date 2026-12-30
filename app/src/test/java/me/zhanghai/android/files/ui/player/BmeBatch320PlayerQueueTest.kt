package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch320PlayerQueueTest {

    @Test fun nextIndexDeltaZeroIsNoOp() {
        assertEquals(-1, VideoQueue.nextIndex(1, 3, 0))
        assertEquals(0, VideoQueue.prevIndex(1, 3))
        assertEquals(2, VideoQueue.nextIndex(1, 3, 1))
        assertEquals(1, VideoQueue.nextIndex(0, 3, 99))
        assertEquals(1, VideoQueue.nextIndex(2, 3, -99))
    }

    @Test fun introSkipOnlyFirstItem() {
        assertTrue(IntroSkip.shouldSkipForItem(1, 0L, true))
        assertTrue(IntroSkip.shouldSkipForItem(1, 1000L, true))
        assertFalse(IntroSkip.shouldSkipForItem(1, 0L, false))
        assertFalse(IntroSkip.shouldSkipForItem(1, 1001L, true))
        assertFalse(IntroSkip.shouldSkipForItem(0, 0L, true))
        assertTrue(IntroSkip.shouldSkip(1, 0L))
    }

    @Test fun sleepResetUnobservedArmedOnly() {
        assertTrue(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(null, "b", 15, true))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(null, "b", 15, false))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(null, "b", 0, true))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(null, "b", -1, true))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved("a", "b", 15, true))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChangeUnobserved(null, null, 15, true))
        assertTrue(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", 15))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange(null, "b", 15))
    }

    @Test fun outroAndAutoNextRegression() {
        assertEquals(true, OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertFalse(OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 2, 3, VideoPlayMode.AUTO_NEXT))
        assertFalse(OutroSkip.shouldAdvance(2, 590_000L, 600_000L, 0, 3, VideoPlayMode.OFF))
        assertTrue(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 0, 3))
        assertFalse(VideoAutoNext.shouldAdvanceOnEnded(VideoPlayMode.AUTO_NEXT, 2, 3))
        assertEquals(900000L, SleepTimer.initialRemainingMs(15))
        assertEquals(1900000L, SleepTimer.resumeDeadlineMs(900000L, 1000000L))
    }
}
