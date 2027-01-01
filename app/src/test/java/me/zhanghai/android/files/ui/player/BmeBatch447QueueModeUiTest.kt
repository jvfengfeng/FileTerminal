package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch447QueueModeUiTest {
    @Test fun durationSuffix() {
        assertEquals("03:45", QueueDrawerUi376.queueDurationText447(225000L, true))
        assertEquals("01:05", QueueDrawerUi376.queueDurationText447(65000L, true))
        assertEquals("1:02:03", QueueDrawerUi376.queueDurationText447(3723000L, true))
        assertEquals("", QueueDrawerUi376.queueDurationText447(0L, true))
        assertEquals("", QueueDrawerUi376.queueDurationText447(-5L, true))
        assertEquals("", QueueDrawerUi376.queueDurationText447(225000L, false))
    }
    @Test fun modeMenuStateAndText() {
        assertEquals("已选中", QueueDrawerUi376.modeMenuState447(true))
        assertEquals("未选中", QueueDrawerUi376.modeMenuState447(false))
        assertEquals("单曲循环  \u2713", QueueDrawerUi376.modeMenuText447("单曲循环", true))
        assertEquals("循环关", QueueDrawerUi376.modeMenuText447("循环关", false))
        assertEquals("自动连播  \u2713", QueueDrawerUi376.modeMenuText447("自动连播", true))
    }
    @Test fun regressions() {
        assertEquals("03:45", VideoQueue.queueRowMetaText340(" 03:45 "))
        assertEquals("正在播放 \u25b6", QueueDrawerUi376.queueCurrentMarker402(true, true))
        assertEquals("未选中", SleepTimer.menuStateDescription394(false))
    }
}
