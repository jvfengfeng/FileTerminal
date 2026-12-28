package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch152AudioGuardTest {

    @Test fun seekTargetClamp() {
        // 时长已知：目标钳到 0..total（60000）
        assertEquals(30000L, AudioPlaybackGuard.seekTargetMs(30000L, 60000L, 10000L))
        assertEquals(60000L, AudioPlaybackGuard.seekTargetMs(90000L, 60000L, 10000L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(-5000L, 60000L, 10000L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(0L, 60000L, 10000L))
        assertEquals(60000L, AudioPlaybackGuard.seekTargetMs(60000L, 60000L, 10000L))
        // 时长恰为 1ms：仅 0..1 两值
        assertEquals(1L, AudioPlaybackGuard.seekTargetMs(999L, 1L, 0L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(-1L, 1L, 0L))
        // 时长未知（0 或负）：恒返回当前播放位置且钳非负（调用方据 isSeekEnabled 不 seek）
        assertEquals(42000L, AudioPlaybackGuard.seekTargetMs(999999L, 0L, 42000L))
        assertEquals(42000L, AudioPlaybackGuard.seekTargetMs(-999L, 0L, 42000L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(5000L, -1L, -300L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(5000L, 0L, -1L))
        // 大数值无溢出（Long）：total 为 Long 上限附近不回绕
        val big = 9000000000000L
        assertEquals(big, AudioPlaybackGuard.seekTargetMs(big + 5L, big, 0L))
        assertEquals(0L, AudioPlaybackGuard.seekTargetMs(Long.MIN_VALUE, big, 0L))
        assertEquals(big, AudioPlaybackGuard.seekTargetMs(Long.MAX_VALUE, big, 0L))
    }

    @Test fun seekEnabledAndLockedPause() {
        assertTrue(AudioPlaybackGuard.isSeekEnabled(1L))
        assertTrue(AudioPlaybackGuard.isSeekEnabled(60000L))
        assertFalse(AudioPlaybackGuard.isSeekEnabled(0L))
        assertFalse(AudioPlaybackGuard.isSeekEnabled(-100L))
        // 锁定时暂停：仅保险箱且未解锁为 true
        assertTrue(AudioPlaybackGuard.shouldPauseWhenLocked(true, false))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(true, true))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(false, false))
        assertFalse(AudioPlaybackGuard.shouldPauseWhenLocked(false, true))
    }
}
