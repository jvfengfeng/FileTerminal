package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch351A11yTargetTest {
    @Test fun itemMoreTitleShortUnchanged() {
        assertEquals(28, A11yLabels.MAX_ITEM_MORE_TITLE_CHARS)
        assertEquals("", A11yLabels.itemMoreTitle351(null))
        assertEquals("", A11yLabels.itemMoreTitle351("  "))
        assertEquals("short", A11yLabels.itemMoreTitle351("  short  "))
        assertEquals("x".repeat(28), A11yLabels.itemMoreTitle351("x".repeat(28)))
    }
    @Test fun itemMoreTitleClampsLong() {
        // 第351批：超 28 字首 13 加省略号加尾 14 共 28 字，恰 29 字同口径
        val long = "a".repeat(40) + ".zip"
        val clamped = A11yLabels.itemMoreTitle351(long)
        assertEquals(28, clamped.length)
        assertTrue(clamped.endsWith(".zip"))
        assertEquals("x".repeat(13) + "…" + "x".repeat(14), A11yLabels.itemMoreTitle351("x".repeat(29)))
        // 描述整串：前缀 5 字加钳制标题共 33 字
        assertEquals(33, A11yLabels.itemMoreLabel(long).length)
    }
    @Test fun pageSliderLabelRules() {
        assertEquals("第1页，共10页", A11yLabels.pageSliderLabel351(0, 10))
        assertEquals("第10页，共10页", A11yLabels.pageSliderLabel351(9, 10))
        assertEquals("第3页，共3页", A11yLabels.pageSliderLabel351(5, 3))
        assertEquals("第1页", A11yLabels.pageSliderLabel351(0, 0))
        assertEquals("第1页", A11yLabels.pageSliderLabel351(-1, -2))
    }
}
