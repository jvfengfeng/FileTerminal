package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第340批 音频播放与歌词封面界面 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch340PlayerUiTest {

    @Test fun speedMenuItemText() {
        // 倍速菜单项：选中加对勾、1.0 保留正常注记、其余档位与既有 formatSpeedLabel 同口径
        assertEquals("0.5x", PlaybackSpeed.menuItemText340(0.5f, false))
        assertEquals("0.75x  ✓", PlaybackSpeed.menuItemText340(0.75f, true))
        assertEquals("1.0x（正常）", PlaybackSpeed.menuItemText340(1.0f, false))
        assertEquals("1.0x（正常）  ✓", PlaybackSpeed.menuItemText340(1.0f, true))
        assertEquals("1.25x", PlaybackSpeed.menuItemText340(1.25f, false))
        assertEquals("2.0x  ✓", PlaybackSpeed.menuItemText340(2.0f, true))
        // 底栏按钮口径回归不变（第242批）：1.0 显倍速二字、加速期不双报有效倍速
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, false))
        assertEquals("倍速", PlaybackSpeed.buttonText(1.0f, true))
        assertEquals("1.5x", PlaybackSpeed.buttonText(1.5f, true))
    }

    @Test fun queueMetaAndMarker() {
        // 队列时长副行：未知与空白不拼段、已知原样修剪；当前标记只在当前行出现
        assertEquals("", VideoQueue.queueRowMetaText340(null))
        assertEquals("", VideoQueue.queueRowMetaText340(""))
        assertEquals("", VideoQueue.queueRowMetaText340("  "))
        assertEquals("03:45", VideoQueue.queueRowMetaText340(" 03:45 "))
        assertEquals("正在播放 ▶", VideoQueue.queueCurrentMarker340(true))
        assertEquals("", VideoQueue.queueCurrentMarker340(false))
        // 顶栏计数与队列按钮口径回归（第242批）
        assertEquals("队列", VideoQueue.topBarQueueButtonText(5))
        assertEquals("1/5", VideoQueue.topBarCounterText(0, 5))
    }

    @Test fun baseLineRegression() {
        // 回归：睡眠定时按钮与菜单选中、黑栏对比度口径不变
        assertEquals("定时", SleepTimer.buttonText(SleepTimer.OFF, -1L))
        assertEquals("定时30分钟", SleepTimer.label(SleepTimer.MIN_30))
        val eff = ContrastFix153.effectiveBarOverWhite(0.6)
        assertEquals(0xFF666666L, eff)
        assertTrue(ContrastFix153.meetsWhiteTextOnPlayerBar(0.6))
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff) >= 3.0)
        assertFalse(ContrastGuard.meets(ContrastFix153.PLAYER_DISABLED_GRAY, eff))
    }
}