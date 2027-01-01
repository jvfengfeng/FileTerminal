package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch394PlayerMenuUiTest {

    @Test fun displayRemainingPausedFrozen() {
        // 暂停读冻结：截止在过去也只显冻结剩余，不显定时0分钟（向上取整 1500000 毫秒为 25 分钟）
        assertEquals(1500000L, SleepTimer.displayRemainingMs394(1800000L, 1500000L, false, 2100000L))
        assertEquals("定时25分钟", SleepTimer.buttonText(SleepTimer.MIN_30, SleepTimer.displayRemainingMs394(1800000L, 1500000L, false, 2100000L)))
        // 暂停中设档尚未计时：冻结未启用回 -1 走标签口径
        assertEquals(-1L, SleepTimer.displayRemainingMs394(0L, -1L, false, 1000L))
        assertEquals("定时15分钟", SleepTimer.buttonText(SleepTimer.MIN_15, SleepTimer.displayRemainingMs394(0L, -1L, false, 1000L)))
        // 播放读墙钟剩余：截止 1500 现在 1000 剩 500 毫秒（按钮向上取整 1 分钟）
        assertEquals(500L, SleepTimer.displayRemainingMs394(1500L, -1L, true, 1000L))
        assertEquals("定时1分钟", SleepTimer.buttonText(SleepTimer.MIN_15, SleepTimer.displayRemainingMs394(1500L, -1L, true, 1000L)))
        // 播放过截止：钳 0（按钮定时0分钟沿用既有口径）
        assertEquals(0L, SleepTimer.displayRemainingMs394(1000L, 900000L, true, 1500L))
        // 关闭与播完本集回归不受播放态影响
        assertEquals("定时", SleepTimer.buttonText(SleepTimer.OFF, SleepTimer.displayRemainingMs394(0L, -1L, false, 0L)))
        assertEquals("播完本集", SleepTimer.buttonText(SleepTimer.END_OF_EPISODE, SleepTimer.displayRemainingMs394(0L, -1L, false, 0L)))
    }

    @Test fun menuStateDescription() {
        assertEquals("已选中", SleepTimer.menuStateDescription394(true))
        assertEquals(3, SleepTimer.menuStateDescription394(true).length)
        assertEquals("未选中", SleepTimer.menuStateDescription394(false))
        assertEquals(3, SleepTimer.menuStateDescription394(false).length)
        assertEquals("已选中", MediaTracks.trackMenuStateDescription385(true))
    }

    @Test fun speedSleepMenuTextRegression() {
        assertEquals("1.0x（正常）  ✓", PlaybackSpeed.menuItemText340(1.0f, true))
        assertEquals(11, PlaybackSpeed.menuItemText340(1.0f, true).length)
        assertEquals("0.5x", PlaybackSpeed.menuItemText340(0.5f, false))
        assertEquals("定时15分钟  ✓", SleepTimer.label(SleepTimer.MIN_15) + "  ✓")
        assertEquals(9, (SleepTimer.label(SleepTimer.MIN_15) + "  ✓").length)
        assertEquals("定时关", SleepTimer.label(SleepTimer.OFF))
        assertEquals("播完本集", SleepTimer.label(SleepTimer.END_OF_EPISODE))
    }
}
