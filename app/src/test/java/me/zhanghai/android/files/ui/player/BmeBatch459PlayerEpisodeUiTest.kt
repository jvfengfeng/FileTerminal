package me.zhanghai.android.files.ui.player

import me.zhanghai.android.files.library.CardInfoDedup
import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch459PlayerEpisodeUiTest {

    @Test fun resumePromptTextByTotals() {
        // total 3600000ms, pos 1800000ms = 50%, remain 1800000ms = 30min exact
        assertEquals(
            "上次播放到 30:00，是否继续上次位置？\n已播 50% · 还剩 30 分钟",
            CardInfoDedup.resumePromptText459(1800000L, 3600000L, "30:00")
        )
        // pos 50000 of 100000 = 50%, remain 50000ms under a minute shows seconds
        assertEquals(
            "上次播放到 00:50，是否继续上次位置？\n已播 50% · 还剩 50 秒",
            CardInfoDedup.resumePromptText459(50000L, 100000L, "00:50")
        )
        // remain 61000ms rounds up to 2 minutes; pct (39000*100+50000)/100000 = 39
        assertEquals(
            "上次播放到 00:39，是否继续上次位置？\n已播 39% · 还剩 2 分钟",
            CardInfoDedup.resumePromptText459(39000L, 100000L, "00:39")
        )
        // unknown total: first line only, no second line
        assertEquals(
            "上次播放到 12:34，是否继续上次位置？",
            CardInfoDedup.resumePromptText459(754000L, 0L, "12:34")
        )
        // at end: percent 100 and no remain suffix
        assertEquals(
            "上次播放到 01:40，是否继续上次位置？\n已播 100%",
            CardInfoDedup.resumePromptText459(100000L, 100000L, "01:40")
        )
        // whitespace around position text trimmed; negative position clamps to 0%
        assertEquals(
            "上次播放到 00:00，是否继续上次位置？\n已播 0% · 还剩 2 分钟",
            CardInfoDedup.resumePromptText459(-5000L, 100000L, "  00:00  ")
        )
    }

    @Test fun queueMarkerPausedWording459() {
        assertEquals("正在播放 ▶", QueueDrawerUi376.queueCurrentMarker402(true, true))
        assertEquals("已暂停 ❚❚", QueueDrawerUi376.queueCurrentMarker402(true, false))
        assertEquals("", QueueDrawerUi376.queueCurrentMarker402(false, false))
        assertEquals("已选中，已暂停", QueueDrawerUi376.queueRowStateDescription402(true, false))
    }

    @Test fun queueRowAccessibilityLabel459Rules() {
        assertEquals("第 3 集：长标题测试文件.mp4", QueueDrawerUi376.queueRowAccessibilityLabel459(2, "长标题测试文件.mp4"))
        assertEquals("第 1 集", QueueDrawerUi376.queueRowAccessibilityLabel459(0, ""))
        assertEquals("第 2 集", QueueDrawerUi376.queueRowAccessibilityLabel459(1, "   "))
        assertEquals("第 5 集：a.mp4", QueueDrawerUi376.queueRowAccessibilityLabel459(4, "  a.mp4  "))
    }
}
