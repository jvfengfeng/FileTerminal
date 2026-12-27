package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch82PlayerLayoutTest {

    @Test fun subtitlePadding() {
        assertEquals(96, PlayerControlLayout.subtitleBottomPaddingDp(true, false))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(false, false))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(true, true))
        assertEquals(0, PlayerControlLayout.subtitleBottomPaddingDp(false, true))
    }

    @Test fun residentAndOverflow() {
        assertEquals(
            listOf("上一个", "下一个", "小窗", "倍速", "睡眠定时", "画面比例", "设A", "设B", "字幕开关", "搜索字幕", "字幕延迟", "轨道"),
            PlayerControlLayout.residentBottomKeys(true, true)
        )
        assertEquals(
            listOf("倍速", "睡眠定时", "画面比例", "设A", "设B", "字幕开关", "搜索字幕", "字幕延迟", "轨道"),
            PlayerControlLayout.residentBottomKeys(false, false)
        )
        assertEquals(
            listOf("循环", "片段标签", "字幕字号", "片尾跳过", "片头跳过", "设置行高", "连播"),
            PlayerControlLayout.overflowBottomKeys()
        )
        assertEquals(listOf("书签列表", "加入分组"), PlayerControlLayout.topOverflowKeys())
        assertTrue(PlayerControlLayout.residentBottomKeys(true, false).contains("上一个"))
        assertTrue(PlayerControlLayout.overflowBottomKeys().contains("连播"))
    }

    @Test fun previewLineDedup() {
        // 控制栏可见：底栏已显示完整时间行，中央只显示目标位置（65000ms -> 01:05）
        assertEquals("01:05", PlayerControlLayout.previewLine(65000L, 3725000L, 1.0f, true))
        assertEquals("00:00", PlayerControlLayout.previewLine(-500L, 3725000L, 1.0f, true))
        // 控制栏隐藏：中央显示完整行 3725000ms=1:02:05；位置 65000=01:05；剩余 3660000ms=1:01:00
        assertEquals("01:05 / 1:02:05 · 剩余 -1:01:00", PlayerControlLayout.previewLine(65000L, 3725000L, 1.0f, false))
        // 无总时长 + 隐藏：只「已播 / 00:00」两段
        assertEquals("01:05 / 00:00", PlayerControlLayout.previewLine(65000L, 0L, 1.0f, false))
    }
}