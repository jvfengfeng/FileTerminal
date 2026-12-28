package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第186批：大屏与窗口尺寸边界纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。
class BmeBatch186WindowSizeTest {

    @Test fun effectiveWidthAndCenteringRules() {
        // 上限 840：窄屏 411 原样；临界 840 原样；大屏 1280 钳 840；未测量 0 回退上限本身
        assertEquals(840, ResponsiveLayout.MAX_GRID_CONTENT_WIDTH_DP)
        assertEquals(411, ResponsiveLayout.effectiveWidthDp(411))
        assertEquals(840, ResponsiveLayout.effectiveWidthDp(840))
        assertEquals(840, ResponsiveLayout.effectiveWidthDp(1280))
        assertEquals(840, ResponsiveLayout.effectiveWidthDp(0))
        assertEquals(840, ResponsiveLayout.effectiveWidthDp(-10))
        assertFalse(ResponsiveLayout.needsCentering(800))
        assertFalse(ResponsiveLayout.needsCentering(840))
        assertTrue(ResponsiveLayout.needsCentering(841))
        assertTrue(ResponsiveLayout.needsCentering(1280))
    }

    @Test fun largeScreenColumnsNotInflated() {
        // 大屏有效宽 840、期望 4 列、间距 10、内边距 24：可用 816，四列需 480+30=510 达标仍 4 列（用户偏好列数不变，仅收窄居中）
        assertEquals(4, ResponsiveLayout.columnsForWidth(ResponsiveLayout.effectiveWidthDp(1280), 4, 10, 24))
        // 大屏有效宽 840、期望 2 列保持 2 列（不因屏宽自动增列）
        assertEquals(2, ResponsiveLayout.columnsForWidth(ResponsiveLayout.effectiveWidthDp(1280), 2, 10, 24))
        // 窄窗 300、期望 3 列、间距 8、内边距 24：内容 276，三列需 360+16=376 不达标，二列需 240+8=248 达标 -> 2（窄降列口径不变）
        assertEquals(2, ResponsiveLayout.columnsForWidth(ResponsiveLayout.effectiveWidthDp(300), 3, 8, 24))
    }

    @Test fun dialogListHeightAndReadingWidthRules() {
        // 弹窗列表：期望 460、矮高横屏 360 取 56% 为 201 钳下限 240；高屏 1200 取小 460
        assertEquals(240, ResponsiveLayout.dialogListMaxHeightDp(460, 360))
        assertEquals(460, ResponsiveLayout.dialogListMaxHeightDp(460, 1200))
        assertEquals(460, ResponsiveLayout.dialogListMaxHeightDp(460, 0))
        // 阅读行宽：大屏 1280 钳 720；窄屏 411 原样；未测量回退上限 720（或给定上限）；上限 <=0 按 720
        assertEquals(720, ResponsiveLayout.readingTextWidthDp(1280, 720))
        assertEquals(411, ResponsiveLayout.readingTextWidthDp(411, 720))
        assertEquals(720, ResponsiveLayout.readingTextWidthDp(0, 720))
        assertEquals(720, ResponsiveLayout.readingTextWidthDp(1280, 0))
        assertEquals(600, ResponsiveLayout.readingTextWidthDp(1280, 600))
    }
}
