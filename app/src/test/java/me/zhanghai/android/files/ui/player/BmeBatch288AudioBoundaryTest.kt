package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch288AudioBoundaryTest {

    @Test fun clampResumeSeekMsBounds() {
        // 手工核算：总长未知仅钳非负；总长小于等于 1000 归零；已知总长钳到总长减 1000
        assertEquals(5000L, AudioPlaybackGuard.clampResumeSeekMs(5000L, 0L))
        assertEquals(0L, AudioPlaybackGuard.clampResumeSeekMs(-100L, 0L))
        assertEquals(0L, AudioPlaybackGuard.clampResumeSeekMs(500L, 1000L))
        assertEquals(0L, AudioPlaybackGuard.clampResumeSeekMs(500L, 500L))
        assertEquals(5000L, AudioPlaybackGuard.clampResumeSeekMs(5000L, 60000L))
        assertEquals(59000L, AudioPlaybackGuard.clampResumeSeekMs(60000L, 60000L))
        assertEquals(59000L, AudioPlaybackGuard.clampResumeSeekMs(999999L, 60000L))
        assertEquals(0L, AudioPlaybackGuard.clampResumeSeekMs(-5L, 60000L))
    }

    @Test fun savedPositionIsCompletedEdges() {
        // 手工核算：总长未知或保存非正恒 false；保存到总长减 1000 及以上为已播完残留
        assertFalse(AudioPlaybackGuard.savedPositionIsCompleted(59000L, 0L))
        assertFalse(AudioPlaybackGuard.savedPositionIsCompleted(0L, 60000L))
        assertFalse(AudioPlaybackGuard.savedPositionIsCompleted(-1L, 60000L))
        assertFalse(AudioPlaybackGuard.savedPositionIsCompleted(58999L, 60000L))
        assertTrue(AudioPlaybackGuard.savedPositionIsCompleted(59000L, 60000L))
        assertTrue(AudioPlaybackGuard.savedPositionIsCompleted(60000L, 60000L))
        assertTrue(AudioPlaybackGuard.savedPositionIsCompleted(120000L, 60000L))
    }

    @Test fun resumePositionKeepsExistingPromptRules() {
        // 既有续播口径回归（第205批）：距结尾不足 1 秒不提示、钳到总长减 1000、短片归零
        assertFalse(ResumePrompt.shouldPrompt(60000L, 60000L))
        assertEquals(59000L, ResumePrompt.resumePosition(60000L, 60000L))
        assertEquals(0L, ResumePrompt.resumePosition(500L, 800L))
        // 既有进度完成与锁定时判定回归（第224与176批）
        assertTrue(AudioPlaybackGuard.isCompletedForProgress(60000L, 60000L, false))
        assertTrue(AudioPlaybackGuard.shouldReleaseWhenLocked(true, false))
    }
}
