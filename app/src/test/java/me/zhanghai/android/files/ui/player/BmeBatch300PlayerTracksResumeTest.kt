package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch300PlayerTracksResumeTest {

    @Test fun residualResumeSeekWhenKnownTotalCompleted() {
        // 手工核算：总长 60000，尾距 1000，保存 59000 及以上视为已播完回零；保存 58999 钳后仍 58999；总长未知原值钳非负；保存非正回零
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(59000L, 60000L))
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(60000L, 60000L))
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(120000L, 60000L))
        assertEquals(58999L, AudioPlaybackGuard.residualResumeSeekMs(58999L, 60000L))
        assertEquals(5000L, AudioPlaybackGuard.residualResumeSeekMs(5000L, 0L))
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(-100L, 0L))
        assertEquals(0L, AudioPlaybackGuard.residualResumeSeekMs(0L, 60000L))
    }

    @Test fun subtitleToggleEffectiveGating() {
        assertTrue(SubtitleToggle.isEffective(true))
        assertFalse(SubtitleToggle.isEffective(false))
        assertFalse(SubtitleToggle.shouldShow(false, true))
        assertTrue(SubtitleToggle.shouldShow(true, true))
        assertFalse(SubtitleToggle.shouldShow(true, false))
    }

    @Test fun trackClearOnTransitionAlwaysRequested() {
        assertTrue(SubtitleSourceMode.shouldClearOverridesOnTransition(true, false))
        assertTrue(SubtitleSourceMode.shouldClearOverridesOnTransition(true, true))
        assertTrue(SubtitleSourceMode.shouldClearOverridesOnTransition(false, false))
    }
}
