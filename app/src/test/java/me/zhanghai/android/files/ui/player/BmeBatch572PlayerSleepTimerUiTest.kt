
package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第572批：音频/视频播放器定时关闭（睡眠定时）界面 UI 复查纯逻辑（手工核算）。
// 1) SleepTimer.sleepArmedHint572：选档回执分在播已计时与暂停待计时（127 冻结口径）。
// 2) SleepTimer.sleepButtonDescription572：钮讲解名真实剩余分钟尾缀（394 实算入参、566 静态名为底）。
// 既有口径回归：55/394 label/buttonText/剩余来源、127 冻结与到时、310 跨切歌重置、562 开关态、566 静态讲解名。
class BmeBatch572PlayerSleepTimerUiTest {

    @Test fun armedHint572() {
        // 分钟档在播：动作生效句（label+已开始计时，到时关闭播放）
        assertEquals("定时15分钟，已开始计时，到时关闭播放", SleepTimer.sleepArmedHint572(SleepTimer.MIN_15, true))
        assertEquals("定时60分钟，已开始计时，到时关闭播放", SleepTimer.sleepArmedHint572(SleepTimer.MIN_60, true))
        // 分钟档暂停：不流逝待恢复句（不误报已开始计时，与 127 冻结口径同源）
        assertEquals("定时30分钟，暂停中，恢复播放后开始计时", SleepTimer.sleepArmedHint572(SleepTimer.MIN_30, false))
        // 关闭/播完本集/未知值：回 label 本体原样（两态一致）
        assertEquals("定时关", SleepTimer.sleepArmedHint572(SleepTimer.OFF, true))
        assertEquals("定时关", SleepTimer.sleepArmedHint572(SleepTimer.OFF, false))
        assertEquals("播完本集", SleepTimer.sleepArmedHint572(SleepTimer.END_OF_EPISODE, true))
        assertEquals("播完本集", SleepTimer.sleepArmedHint572(SleepTimer.END_OF_EPISODE, false))
        assertEquals("定时关", SleepTimer.sleepArmedHint572(99, true))
    }

    @Test fun buttonDesc572() {
        // 分钟档真实剩余尾缀：向上取整同 buttonText（余 14:00 整回 14、余 1 秒回 1 分钟、余 0 不加）
        assertEquals("睡眠定时，定时15分钟，还剩 14 分钟", SleepTimer.sleepButtonDescription572(SleepTimer.MIN_15, 14 * 60_000L))
        assertEquals("睡眠定时，定时15分钟，还剩 15 分钟", SleepTimer.sleepButtonDescription572(SleepTimer.MIN_15, 15 * 60_000L - 1L))
        assertEquals("睡眠定时，定时60分钟，还剩 1 分钟", SleepTimer.sleepButtonDescription572(SleepTimer.MIN_60, 1_000L))
        assertEquals("睡眠定时，定时60分钟", SleepTimer.sleepButtonDescription572(SleepTimer.MIN_60, 0L))
        // 无剩余（-1）与非分钟档回 566 原讲解不加尾缀
        assertEquals("睡眠定时，定时30分钟", SleepTimer.sleepButtonDescription572(SleepTimer.MIN_30, -1L))
        assertEquals("睡眠定时，定时", SleepTimer.sleepButtonDescription572(SleepTimer.OFF, 600_000L))
        assertEquals("睡眠定时，播完本集", SleepTimer.sleepButtonDescription572(SleepTimer.END_OF_EPISODE, 600_000L))
        assertEquals("睡眠定时，定时关", SleepTimer.sleepButtonDescription572(99, 600_000L))
    }

    @Test fun regression55_127_310_394_562_566() {
        // 55/394：label/buttonText 本体不变（572 只给回执与讲解名加分档/尾缀）
        assertEquals("定时关", SleepTimer.label(SleepTimer.OFF))
        assertEquals("定时15分钟", SleepTimer.label(SleepTimer.MIN_15))
        assertEquals("播完本集", SleepTimer.label(SleepTimer.END_OF_EPISODE))
        assertEquals("定时", SleepTimer.buttonText(SleepTimer.OFF, -1L))
        assertEquals("定时14分钟", SleepTimer.buttonText(SleepTimer.MIN_15, 13 * 60_000L + 1L))
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
        // 127：暂停冻结/恢复重建/到时本体不变
        assertEquals(900_000L, SleepTimer.initialRemainingMs(SleepTimer.MIN_15))
        assertEquals(-1L, SleepTimer.initialRemainingMs(SleepTimer.OFF))
        assertEquals(-1L, SleepTimer.freezeRemainingMs(0L, 5_000L))
        assertEquals(0L, SleepTimer.resumeDeadlineMs(-1L, 5_000L))
        assertTrue(SleepTimer.shouldFireOnPoll(5_000L, 5_000L, true))
        assertFalse(SleepTimer.shouldFireOnPoll(5_000L, 5_000L, false))
        // 310：跨切歌重置门本体不变
        assertTrue(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", SleepTimer.MIN_15))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "a", SleepTimer.MIN_15))
        assertFalse(AudioPlaybackGuard.shouldResetSleepOnItemChange("a", "b", SleepTimer.OFF))
        // 394：剩余来源播放读墙钟、暂停读冻结不变
        assertEquals(10_000L, SleepTimer.displayRemainingMs394(20_000L, 99_000L, true, 10_000L))
        assertEquals(99_000L, SleepTimer.displayRemainingMs394(20_000L, 99_000L, false, 10_000L))
        // 562/566：钮开关态与静态讲解名本体不变（572 剩余尾缀为其叠加不替代）
        assertEquals("已选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.MIN_30))
        assertEquals("未选中", AudioPlaybackGuard.sleepButtonStateDescription562(SleepTimer.OFF))
        assertEquals("睡眠定时，定时15分钟", VideoSegmentLoop.sleepButtonDescription566(SleepTimer.MIN_15))
        assertEquals("睡眠定时，定时", VideoSegmentLoop.sleepButtonDescription566(SleepTimer.OFF))
    }
}
