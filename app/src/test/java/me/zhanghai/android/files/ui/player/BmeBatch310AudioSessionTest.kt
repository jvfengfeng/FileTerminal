package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第310批：手工复算睡眠定时跨切歌重置与倍速保持判定，切歌不改倍速的会话级口径对账
class BmeBatch310AudioSessionTest {

    @Test fun sleepResetsOnlyOnRealItemChange() {
        // 手工核算：上次键为空（首次观测）不重置；键相同不重置；键变化且分钟档启用才重置；
        // 键变化但定时关或播完本集（-1）不重置（播完本集由过渡监听单独处理）
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange(null, "a", 15))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "a", 15))
        assertTrue(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", 15))
        assertTrue(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", 30))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", 0))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", -1))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", null, 15))
    }

    @Test fun sleepResetStartsFromFullDuration() {
        // 手工核算：15 分钟档重置剩余为全额 900000；60 分钟档 3600000；关与播完本集回 -1（未启用语义不变）
        assertEquals(900000L, SleepTimer.initialRemainingMs(15))
        assertEquals(3600000L, SleepTimer.initialRemainingMs(60))
        assertEquals(-1L, SleepTimer.initialRemainingMs(0))
        // 重置在播放中立即以全额重建截止：now=1000000 时 15 分钟截止=1900000
        assertEquals(1900000L, SleepTimer.resumeDeadlineMs(900000L, 1000000L))
    }

    @Test fun speedKeptAcrossItemChangeWhilePressed() {
        // 手工核算：长按中且未释放保留有效倍速；松开或已释放均不保留（跟随菜单原速）
        assertTrue(AudioPlaybackGuard.shouldKeepSpeedAcrossItemChange(true, false))
        assertFalse(AudioPlaybackGuard.shouldKeepSpeedAcrossItemChange(false, false))
        assertFalse(AudioPlaybackGuard.shouldKeepSpeedAcrossItemChange(true, true))
        // 长按控制器既有语义对账：原速 1.0 按下有效 2.0、松开恢复 1.0；菜单改档在长按中同步原速不降回
        val c = LongPressSpeed.Controller(1.0f)
        assertEquals(2.0f, c.onPress(), 0.0001f)
        assertEquals(3.0f, c.onBaseSpeedChanged(3.0f), 0.0001f)
        assertEquals(3.0f, c.onRelease(), 0.0001f)
    }

    @Test fun focusAndNoisyUnchanged() {
        // 手工核算：第152与176批既有判定回归，焦点由 Media3 handleAudioFocus 处理，拔出且播放中才停
        assertTrue(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(true, true))
        assertFalse(AudioPlaybackGuard.shouldPauseOnBecomingNoisy(false, true))
        assertTrue(AudioPlaybackGuard.shouldReleaseWhenLocked(true, false))
        assertFalse(AudioPlaybackGuard.shouldReleaseWhenLocked(false, false))
    }
}
