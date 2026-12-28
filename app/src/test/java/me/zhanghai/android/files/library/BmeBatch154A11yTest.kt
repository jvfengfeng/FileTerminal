package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch154A11yTest {

    @Test fun readerThemeLabel() {
        assertEquals("夜间（当前底色）", A11yLabels.readerThemeLabel("夜间", true))
        assertEquals("纸白", A11yLabels.readerThemeLabel("纸白", false))
        assertEquals("纯黑（当前底色）", A11yLabels.readerThemeLabel("纯黑", true))
    }

    @Test fun playbackProgressLabel() {
        // 手工复算：毫秒转秒截断后分秒相除（65s=1分5秒、600s=10分0秒、3600s=60分0秒）
        assertEquals("已播 1分5秒，共 10分0秒", A11yLabels.playbackProgressLabel(65000L, 600000L))
        assertEquals("已播 0分0秒，共 0分1秒", A11yLabels.playbackProgressLabel(0L, 1000L))
        assertEquals("已播 60分0秒，时长未知", A11yLabels.playbackProgressLabel(3600000L, 0L))
        assertEquals("已播 0分0秒，时长未知", A11yLabels.playbackProgressLabel(-500L, -1L))
        // 999ms 截断为 0 秒（整数除法，与既有 formatPlayTime 同口径）
        assertEquals("已播 0分0秒，共 0分59秒", A11yLabels.playbackProgressLabel(999L, 59999L))
    }

    @Test fun touchTargetOk() {
        assertTrue(A11yLabels.touchTargetOk(48, 0))
        assertTrue(A11yLabels.touchTargetOk(30, 8))
        assertTrue(A11yLabels.touchTargetOk(30, 10))
        assertFalse(A11yLabels.touchTargetOk(30, 0))
        assertFalse(A11yLabels.touchTargetOk(47, 4))
        assertTrue(A11yLabels.touchTargetOk(64, 4))
    }
}
