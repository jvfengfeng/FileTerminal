package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch242PlayerDedupTest {

    @Test fun topBarQueueDedup() {
        // 多集：按钮只显「队列」，总数仅计数文本出现（界面同屏总数只出现一次）
        assertEquals("队列", VideoQueue.topBarQueueButtonText(5))
        assertEquals("队列", VideoQueue.topBarQueueButtonText(2))
        assertEquals("1/5", VideoQueue.topBarCounterText(0, 5))
        assertEquals("5/5", VideoQueue.topBarCounterText(4, 5))
        assertEquals("2/5", VideoQueue.topBarCounterText(1, 5))
        // 下标越界钳制：负数按首集、超界按末集
        assertEquals("1/3", VideoQueue.topBarCounterText(-1, 3))
        assertEquals("3/3", VideoQueue.topBarCounterText(99, 3))
        assertEquals("1/2", VideoQueue.topBarCounterText(0, 2))
        // 单集与空：计数空串不渲染，按钮沿用旧口径
        assertEquals("", VideoQueue.topBarCounterText(0, 1))
        assertEquals("", VideoQueue.topBarCounterText(0, 0))
        assertEquals("", VideoQueue.topBarCounterText(3, -2))
        assertEquals("队列（单集）", VideoQueue.topBarQueueButtonText(1))
        assertEquals("队列（空）", VideoQueue.topBarQueueButtonText(0))
        assertEquals("队列（空）", VideoQueue.topBarQueueButtonText(-3))
        // 既有口径复核：buttonText 与 clampIndex 不变
        assertEquals("队列（5）", VideoQueue.buttonText(5))
        assertEquals("队列（单集）", VideoQueue.buttonText(1))
        assertEquals(-1, VideoQueue.clampIndex(2, 0))
        assertEquals(2, VideoQueue.clampIndex(2, 5))
    }

    @Test fun speedButtonAndLabelDedup() {
        // 格式化：整数保留一位小数，非整数两位去尾零（与既有 speedLabel 同口径）
        assertEquals("1.0", PlaybackSpeed.formatSpeedLabel(1.0f))
        assertEquals("2.0", PlaybackSpeed.formatSpeedLabel(2.0f))
        assertEquals("0.5", PlaybackSpeed.formatSpeedLabel(0.5f))
        assertEquals("0.75", PlaybackSpeed.formatSpeedLabel(0.75f))
        assertEquals("1.25", PlaybackSpeed.formatSpeedLabel(1.25f))
        assertEquals("1.5", PlaybackSpeed.formatSpeedLabel(1.5f))
        // 底栏按钮：1.0 显「倍速」，其余显档位；加速期间只显原倍速不重复有效倍速
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, true))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, false))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
        assertEquals("2.0x", PlaybackSpeed.buttonText(2.0f, true))
        assertEquals("0.5x", PlaybackSpeed.buttonText(0.5f, false))
        // 非有限回退 1.0 -> 「倍速」
        assertEquals("倍速", PlaybackSpeed.buttonText(Float.NaN, false))
        assertEquals("倍速", PlaybackSpeed.buttonText(Float.POSITIVE_INFINITY, true))
        // 加速判定复核（既有口径）：原速低于 2.0 才算提速
        assertTrue(LongPressSpeed.isBoosting(1.0f))
        assertTrue(LongPressSpeed.isBoosting(1.5f))
        assertFalse(LongPressSpeed.isBoosting(2.0f))
        assertFalse(LongPressSpeed.isBoosting(3.0f))
        // 控制器：按住取 max(原速,2.0)，松开恢复原速
        val c = LongPressSpeed.Controller(1.0f)
        assertEquals(1.0f, c.effectiveSpeed)
        c.onPress()
        assertEquals(2.0f, c.effectiveSpeed)
        c.onRelease()
        assertEquals(1.0f, c.effectiveSpeed)
    }

    @Test fun loopHintUnifiedWithAutoNext() {
        // 三态有效模式与文案同口径：循环优先于连播
        assertEquals(VideoPlayMode.LOOP_ONE, VideoAutoNext.effectiveMode(true, true))
        assertEquals(VideoPlayMode.AUTO_NEXT, VideoAutoNext.effectiveMode(true, false))
        assertEquals(VideoPlayMode.OFF, VideoAutoNext.effectiveMode(false, false))
        assertEquals("单曲循环", VideoAutoNext.effectiveLabel(true, true))
        assertEquals("单曲循环", VideoAutoNext.effectiveLabel(false, true))
        assertEquals("自动连播", VideoAutoNext.effectiveLabel(true, false))
        assertEquals("播完结束", VideoAutoNext.effectiveLabel(false, false))
        // 与既有 modeLabel 同源
        assertEquals(VideoAutoNext.modeLabel(VideoPlayMode.LOOP_ONE), VideoAutoNext.effectiveLabel(true, true))
        assertEquals(VideoAutoNext.modeLabel(VideoPlayMode.AUTO_NEXT), VideoAutoNext.effectiveLabel(true, false))
        assertEquals(VideoAutoNext.modeLabel(VideoPlayMode.OFF), VideoAutoNext.effectiveLabel(false, false))
        // 互斥转换复核：开循环自动关连播、开连播自动关循环
        assertFalse(VideoAutoNext.autoNextAfterEnablingLoop())
        assertFalse(VideoAutoNext.loopAfterEnablingAutoNext())
        assertEquals("循环关", VideoLoop.label(false))
        assertEquals("单曲循环", VideoLoop.label(true))
    }
}
