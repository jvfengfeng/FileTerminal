package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第205批：视频续播片尾钳制与回上一集结尾落点纯逻辑单测（断言手工复算）。
class BmeBatch205ResumeBoundaryTest {

    @Test fun resumePositionClampsBeforeEndMargin() {
        // 手工复算：END_MARGIN_MS=1000；总长 600000 -> 上上限 599000；中段原样；贴近/超过结尾钳上限；短片回 0
        assertEquals(60_000L, ResumePrompt.resumePosition(60_000L, 600_000L))
        assertEquals(599_000L, ResumePrompt.resumePosition(700_000L, 600_000L))
        assertEquals(599_000L, ResumePrompt.resumePosition(600_000L, 600_000L))
        assertEquals(599_000L, ResumePrompt.resumePosition(599_500L, 600_000L))
        assertEquals(598_999L, ResumePrompt.resumePosition(598_999L, 600_000L))
        assertEquals(0L, ResumePrompt.resumePosition(-100L, 600_000L))
        assertEquals(60_000L, ResumePrompt.resumePosition(60_000L, 0L))
        assertEquals(60_000L, ResumePrompt.resumePosition(60_000L, -5L))
        // 总长恰边距/小于边距回 0（短片从头）；总长 2000、保存 1200 -> 钳 1000
        assertEquals(0L, ResumePrompt.resumePosition(500L, 1_000L))
        assertEquals(0L, ResumePrompt.resumePosition(500L, 800L))
        assertEquals(1_000L, ResumePrompt.resumePosition(1_200L, 2_000L))
        assertEquals(500L, ResumePrompt.resumePosition(500L, 600_000L))
        // 提示口径回归（既有锁定不变）：距结尾不足 1 秒不提示、恰 1 秒不提示、更远才提示
        assertFalse(ResumePrompt.shouldPrompt(599_000L, 600_000L))
        assertTrue(ResumePrompt.shouldPrompt(598_999L, 600_000L))
        assertFalse(ResumePrompt.shouldPrompt(1_000L, 600_000L))
        assertTrue(ResumePrompt.shouldPrompt(1_001L, 600_000L))
    }

    @Test fun previousEpisodeEndSeekUsesPreviousWindowDuration() {
        // 手工复算：非流媒体上单常量由调用方先经 takeIf(正且非 TIME_UNSET) 转 0，这里只断言落点口径
        assertEquals(1_800_000L, ResumePrompt.previousEpisodeEndSeekMs(1_800_000L))
        assertEquals(0L, ResumePrompt.previousEpisodeEndSeekMs(0L))
        assertEquals(0L, ResumePrompt.previousEpisodeEndSeekMs(-1L))
        // 回归锁：OutroSkip 片尾触发与 SleepTimer 冻结口径不变（既有 127 批，手算对账）
        assertTrue(OutroSkip.shouldAdvance(1, 585_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertFalse(OutroSkip.shouldAdvance(1, 584_000L, 600_000L, 0, 3, VideoPlayMode.AUTO_NEXT))
        assertFalse(OutroSkip.shouldAdvance(1, 585_000L, 600_000L, 2, 3, VideoPlayMode.AUTO_NEXT))
        assertEquals(300_000L, SleepTimer.freezeRemainingMs(900_000L, 600_000L))
    }
}
